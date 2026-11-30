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

### C. Hybrid — native core + on-demand in-app WebView (strategic direction)
A (core) plus a **single, explicitly-launched** in-app WebView (Android WebView/Chromium)
for the game screens where actions happen, with a **scoped userscript runtime** so the
community's Tampermonkey scripts (FFScouter V2, etc.) work inside it.

- It is a *door*, not a *room*: on-demand, single instance, never in the startup path,
  destroyed when hidden (full design below).
- Torn deliberately keeps the API **read-centric** (anti-automation stance), so *actions*
  effectively live in the web layer — this is what makes C necessary, not just a fallback.

## Recommendation

**A is v0, C is v1.** v0 is the native read-only core (P0 + ratified P1) — the part where
"fluid and light" is judged. v1 adds the on-demand in-app browser with the scoped
userscript runtime, which unlocks actions and the community-script ecosystem (FFScouter,
and anything else the owner installs).

## Decisions (ratified by the owner, 2026-11-30)

| Decision | Choice |
|---|---|
| v0 feature scope | All **P0**; from P1 only **chaining targets** + **hospital/jail quick view** |
| v0 actions | **Read-only.** Research API-possible actions for a later version |
| UI toolkit | **Jetpack Compose** |
| Architecture | **Hybrid (C)**: native core (v0) + on-demand in-app browser (v1) |
| Userscripts | In scope (v1): scoped runtime for community `.user.js` scripts (reference case: FFScouter V2) |
| Merging | **No PR is merged without the owner's consent/review** (AGENTS.md §6) |

## Delivery plan

- **v0 — native read-only core:** P0 (status, events, travel tracker, notifications,
  session) + P1 chaining targets + hospital/jail. Offline-first, Compose, zero WebView.
- **v1 — hybrid browser + userscripts:** on-demand in-app WebView (design below) +
  scoped userscript runtime; "open in system browser" fallback button everywhere.
- **v2+ — actions & remaining P1/P2:** research which actions Torn's API actually
  allows; then the rest of the `possible-use-cases.md` menu, one at a time.

## Suggested stack (to be ratified when implementation starts)

| Concern | Choice | Why |
|---|---|---|
| Language | Kotlin (already fixed in `AGENTS.md` §4) | — |
| Async | Coroutines + `Flow` | structured concurrency, cancellation, easy coalescing |
| HTTP | Ktor (client) or OkHttp | both fine; pick one, no Retrofit needed for a small endpoint set |
| JSON | `kotlinx.serialization` | hand-picked endpoint models (pitfall #6), no mega-swagger |
| Local store | Room (single store) | offline-first cache + `last_updated` timestamps (pitfall #5: no triple store) |
| UI | **Jetpack Compose** (ratified) | Fast iteration, small screen set, per-slot invalidation keeps it light |
| In-app browser (v1) | Android WebView (Chromium) + CDP injection + JS→native HTTP bridge | On-demand single instance; see "In-app web browser (v1) — design" below |
| Background refresh | `WorkManager` (enqueued work, not timers) + adaptive intervals | respects doze, no 1-second loops (pitfall #2) |
| Notifications | system `NotificationManager`, computed locally from cached state | zero API cost (pitfall #2) |
| Secrets | API key in `EncryptedSharedPreferences` (Android Keystore-backed) | never in plain prefs, never in code |
| Analytics/crash | none in v0 (pitfall #5) | revisit only if needed |

## In-app web browser (v1) — design

Goal: the **most efficient** way to include an on-demand in-app browser (Torn actions +
community userscripts) without paying Torn PDA's always-on webview bill (pitfall #3).

### Core mechanism

- **One** Android WebView (Chromium, via `androidx.webkit` where helpful), created
  on demand in a full-screen Compose `AndroidView`. Never in the startup path.
- **Single instance, destroyed when hidden** (or at most paused) — a live WebView costs
  ~50–150 MB; the native core must never coexist-expensively with a warm one. Keep-alive
  is an optional setting, **off by default**.
- Session: `CookieManager` cookies persist per origin → user logs in to Torn once inside
  the in-app browser; "sign out" clears only `torn.com` cookies.
- `WebSettings`: JS on, DOM storage on (scripts use `localStorage`), default HTTP cache,
  `setAllowFileAccess(false)`, geolocation off, no automatic window-open, navigation
  confined to an allowlist (other URLs → system browser).
- **Fallback always available:** "open in system browser" (Custom Tabs) — zero cost, and
  the user's own Tampermonkey setup keeps working there.

### Userscript runtime (scoped, not a script-manager clone)

Reference case analyzed: **FFScouter V2 3.5** (`FFScouterV2-3.5.user.js`, GPLv3 — we do
**not** bundle it; users import it). Its real requirements, read from the code:

| Requirement | From the script | Our support |
|---|---|---|
| Grants | `GM_xmlhttpRequest`, `unsafeWindow` only | bridge + alias below |
| Cross-origin API calls | `@connect ffscouter.com`, 1 call site (`ontimeout: 30s`) | native HTTP bridge (CORS-bypass) |
| External dependency | `@require` react-dom UMD from torn.com CDN | fetch + store at import, inject before script |
| Timing | `@run-at document-start` | CDP injection (below) |
| Host detection | `isInPDA()` → uses **`window.PDA_httpGet(url, headers)` / `window.PDA_httpPost(url, headers, data)`** | **implement exactly these two globals** — the de-facto ecosystem bridge — and FFScouter will use them automatically |
| Storage | `localStorage` (13 uses) | native DOM storage, per-origin |

**Bridge (JS → native):** a single `OkHttp` client (its own, **no shared cookie jar** —
scripts never see the Torn session; CORS-bypassed by design) exposed as
`window.PDA_httpGet` / `window.PDA_httpPost` + a generic `GM_xmlhttpRequest` shim
(`onload`/`onerror`/`ontimeout`, `status`/`headers`/`responseText`) for the wider
Tampermonkey ecosystem. Domain allowlist = per-script `@connect` (e.g. `ffscouter.com`).

**Injection (in order of preference, all verified as viable on Android WebView):**
1. **CDP `Page.addScriptToEvaluateOnNewDocument`** — the only real `document-start`
   on Android (native `evaluateJavascript` cannot run before page scripts; confirmed in
   the WebView-CG usage-and-challenges analysis). Requires
   `WebView.setWebContentsDebuggingEnabled(true)` and connecting to the **local** Unix
   socket `webview_devtools_remote_<pid>` (no network exposure). Attach **before**
   navigating; re-register after each navigation; use `waitForDebuggerOnStart: false`
   (known WebView hang with `true`).
2. **`evaluateJavascript` at `onPageStarted`** + DOM-ready fallback — earliest native
   hook; fine for scripts that tolerate late injection.
3. **HTML-wrap via `shouldInterceptRequest`** — inject a `<script>` at the top of the
   served HTML (main frame only; watch CSP). Last resort.

**Per-script management:** import (paste/file) → parse `==UserScript==` header
(`@name`, `@version`, `@match`, `@require`, `@grant`, `@connect`, `@run-at`) → store in
Room → enable/disable toggle. No marketplace, no auto-update fetching beyond re-import.

**Security posture:** scripts are untrusted, run in the page main world (isolated worlds
are not available on Android WebView); the only native power they get is the
allowlist-restricted HTTP bridge; no `file://` access; no arbitrary intents.

### What we explicitly do NOT build (keeps this "efficient")

- No tab stack / PiP browser / stacked webviews (PDA's `webview_stackview`, `memory_widget_browser`).
- No general-purpose userscript manager (no `GM_getValue` storage engine, no menu commands,
  no isolated worlds, no background script host) — add a shim only when a *specific*
  owner-chosen script needs it.
- No always-on webview; no webview in the app's startup path.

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
   endpoints/limits/actions apply *today*; Torn's anti-automation stance means most
   *actions* are likely web-only (hence the v1 browser). The wiki was not reachable during
   this research; verify from the wiki + live API before committing feature scope.
2. **Auth**: API key from account settings is the standard path; confirm 2FA interplay and
   whether key validation needs a live call (if yes: cache the last valid check).
3. **ToS**: the API is official and community apps are endorsed (Torn PDA is officially
   endorsed); still, keep volume conservative — our governor rule is also a courtesy.
4. **Data changes**: Torn changes game state silently; models must tolerate missing fields
   (decode leniently, keep `last_updated`, never crash on unknown fields).
5. **WebView identity**: Torn (or its CDN) may fingerprint/block the Android WebView
   user-agent. Test early; if blocked, set a standard mobile-browser UA for the in-app
   browser only.
6. **CDP availability**: `Page.addScriptToEvaluateOnNewDocument` behavior can vary by
   Android/WebView version — verify on the target device(s) in v1 dev; fall back to
   tier 2/3 injection (design above) if needed.
7. **Script licenses**: users import their own scripts (FFScouter V2 is GPLv3). We do not
   bundle or redistribute script code; we provide the runtime + bridge only.
8. **Actions research (v2)**: enumerate which actions Torn's API *does* expose (some do,
   e.g. certain requests) vs web-only; prefer API actions where they exist (cheaper than
   driving the page).

## Testing approach (cheap, no emulator needed in CI)

- API client + governor + repositories: unit-tested against a **mock HTTP layer** (fake
  Torn server) — deterministic rate-limit tests included.
- Userscript bridge (v1): the JS bridge + `GM_xmlhttpRequest` shim + header parser are
  plain code — unit-test the OkHttp bridge (mock ffscouter endpoint) and the
  `==UserScript==` parser; verify injection on 2–3 real scripts manually (FFScouter V2
  first, as the reference case).
- UI: manual + screenshot-level tests; no emulator in CI (keeps CI fast).
- A `fakeTorn` fixture set (fixed JSON per endpoint) doubles as the offline cache seed for
  development.
