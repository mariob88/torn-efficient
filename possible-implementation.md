# Possible implementation — how to build an app for a browser game

Torn is a **web browser game**: the game lives on `torn.com`, and the only supported
programmatic interface is its **official public API** (`api.torn.com`, docs at
`wiki.torn.com/wiki/API`). That fact decides most of the architecture. Constraints:
`application.md` (fluid + light), `docs/performance-pitfalls.md` (hard rules),
`possible-use-cases.md` (feature menu).

## The three viable approaches

### A. Native API client (recommended)
A native Android app (Kotlin) that talks **only to the Torn API**, renders results natively,
and keeps everything else offline-first.

- **Pros:** smallest possible footprint for the feature set; instant UI from cache;
  full control of the API budget (rate limit is a first-class concern); no renderer
  processes, no page loads; testable (API client is pure code).
- **Cons:** the API is **read-centric** — some in-game *actions* may not have API
  endpoints (must verify per action against the wiki; Torn PDA falls back to a WebView
  for some actions, e.g. certain contributions). Each new feature = API work.
- **Fit:** matches "fluid and light" directly.

### B. WebView wrapper (rejected as core)
Embed Torn's web app in a `WebView`, add a native shell (badges, notifications).

- **Pros:** fastest to "full functionality"; actions all work (it's the real site).
- **Cons:** every screen is a page load (the #1 cause of Torn PDA's slowness), heavy
  memory (separate renderer process), battery drain, poor offline behavior, hard to
  control the API budget. It is the anti-pattern for this project's stated goals
  (pitfall #3).
- **Fit:** rejected for the core.

### C. Hybrid — native core + on-demand WebView (escape hatch, not plan)
A (core) plus a **single, explicitly-launched** full-screen WebView for the few screens the
API cannot cover (if any are found missing), using the user's existing browser session
where needed.

- Keep it a *door*, not a *room*: no WebView in the startup path, no background WebViews,
  no userscripts. Decide per feature, only when A demonstrably can't deliver it.

## Recommendation

**A now, C reserved.** Start with the P0 core loop (status, events, travel, notifications).
Every time a desired feature hits "no API endpoint", that is the trigger to evaluate C for
*that feature only*.

## Suggested stack (to be ratified when implementation starts)

| Concern | Choice | Why |
|---|---|---|
| Language | Kotlin (already fixed in `AGENTS.md` §4) | — |
| Async | Coroutines + `Flow` | structured concurrency, cancellation, easy coalescing |
| HTTP | Ktor (client) or OkHttp | both fine; pick one, no Retrofit needed for a small endpoint set |
| JSON | `kotlinx.serialization` | hand-picked endpoint models (pitfall #6), no mega-swagger |
| Local store | Room (single store) | offline-first cache + `last_updated` timestamps (pitfall #5: no triple store) |
| UI | **Jetpack Compose** (recommended) or minimal Views | Compose: fast iteration, small screen set, per-slot invalidation keeps it light. Views: a few % lighter startup but more boilerplate. **Owner decision when we start.** |
| Background refresh | `WorkManager` (enqueued work, not timers) + adaptive intervals | respects doze, no 1-second loops (pitfall #2) |
| Notifications | system `NotificationManager`, computed locally from cached state | zero API cost (pitfall #2) |
| Secrets | API key in `EncryptedSharedPreferences` (Android Keystore-backed) | never in plain prefs, never in code |
| Analytics/crash | none in v0 (pitfall #5) | revisit only if needed |

## API design rules for the client (from the pitfalls)

1. **Rate-limit governor**: single client-side token bucket (~15 calls/min, configurable;
   verify the current documented limit at implementation time). All calls go through it.
   On rate-limit error: exponential backoff, never a retry storm.
2. **Priority + coalescing**: user-initiated requests jump the queue; identical in-flight
   requests share one call (single `CompletableDeferred`/`Flow` per key).
3. **Batching**: where the API accepts multiple `selected_api` values per request, fetch
   them together (e.g. status + events + travel in one call on screen open).
4. **Cursors, not polls**: use `from`/timestamp parameters (API `events` supports `from`)
   to fetch only deltas instead of re-reading full state.
5. **Cache is the source of truth for UI**: write-through to Room on every successful
   fetch; screens render from Room immediately and subscribe to a refresh `Flow`.
6. **Adaptive refresh cadence** (example to tune per feature): countdown active →
   check every N seconds *only that state*; otherwise → on screen open + slow
   WorkManager refresh (minutes, not seconds).

## Suggested project structure (single module first, split if it grows)

```
app/
  src/main/kotlin/com/torn/efficient/
    App.kt                    // DI wiring (keep manual/KMP-less DI, no Hilt in v0)
    core/
      api/                    // TornApiClient, RateGovernor, ApiModels (per-endpoint)
      data/                   // Room: StatusDao, EventDao, ... repositories
      notif/                  // local notification builders
    feature/
      status/                 // quick status screen
      events/                 // recent events
      travel/                 // travel tracker
      ...                     // one package per P0/P1 feature, added when ratified
    ui/                       // shared theme, components
```

## Performance budgets (to hold, to verify)

| Metric | Budget |
|---|---|
| Cold start → interactive status screen | < 2 s on a mid-range 2023 phone (status must appear from cache; network optional) |
| RAM (app, steady state) | < 150 MB |
| APK size | < 20 MB (no WebViews, no Firebase) |
| API calls / minute (typical idle app) | 0 (event-driven; see cadence rule) |
| Scroll (events list) | 60 fps, no jank on re-render |

## Risks & unknowns to resolve at implementation start

1. **API surface**: v1 (`selected_api` list) vs v2 (OpenAPI at `api.torn.com/v2`) — which
   endpoints/limits/actions apply *today*; some actions may be web-only → triggers option C.
   The wiki was not reachable during this research; verify from the wiki + live API before
   committing feature scope.
2. **Auth**: API key from account settings is the standard path; confirm 2FA interplay and
   whether key validation needs a live call (if yes: cache the last valid check).
3. **ToS**: the API is official and community apps are endorsed (Torn PDA is officially
   endorsed); still, keep volume conservative — our governor rule is also a courtesy.
4. **Data changes**: Torn changes game state silently; models must tolerate missing fields
   (decode leniently, keep `last_updated`, never crash on unknown fields).

## Testing approach (cheap, no emulator needed in CI)

- API client + governor + repositories: unit-tested against a **mock HTTP layer** (fake
  Torn server) — deterministic rate-limit tests included.
- UI: manual + screenshot-level tests; no emulator in CI in v0 (keeps CI fast).
- A `fakeTorn` fixture set (fixed JSON per endpoint) doubles as the offline cache seed for
  development.
