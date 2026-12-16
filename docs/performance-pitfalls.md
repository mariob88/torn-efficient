# Performance pitfalls (learned from Torn PDA)

**Read this before implementing any feature.** Torn PDA (github.com/Manuito83/torn-pda) is
the reference open-source client for Torn: 50k+ users, endorsed by Torn's developers — and
per the project owner (see the "v0 scope & Jetpack Compose" ADR on the docs site), it feels **slow**. We studied its codebase
(662 Dart files, ~90 pub dependencies, Flutter + Firebase backend) to extract *why*, so we
don't repeat the mistakes.

## Root causes (with evidence in the Torn PDA codebase)

### 1. One global API queue shared by every feature
All Torn API traffic (profile, war, faction, stocks, chat, loot…) funnels through a single
`ApiCallerController` (`lib/providers/api/api_caller.dart`): a FIFO queue dispatched by a
1-second `Timer.periodic`, with a global 95-calls/min cap and a `delayCalls` throttle mode.

**Why it's slow:** head-of-line blocking. A stock-market sync or a chat poll can delay the
status refresh the user is actually waiting for. There is no priority, no deduplication of
in-flight identical requests, no batching.

**Rule for us:** one well-designed client with (a) priority classes (user-initiated >
cooldown-critical > background), (b) in-flight request coalescing (same pending request =
shared future), (c) batching where the API allows it (multiple `selected_api` in one call).
Never a naive shared FIFO for everything.

### 2. Constant 1-second polling loops, everywhere
`lib/providers/profile_api_calls_controller.dart` ticks a `Timer.periodic(1s)` and runs
"fast" + "misc" API cycles; `war_controller.dart` backs off 1200 ms when rate-limited and
still keeps polling; chat, PIP widgets, countdowns, the drawer's live widgets all run their
own timers.

**Why it's slow:** the app is never idle. CPU, battery and API budget are consumed
continuously, and every tick can queue more work (see #1). The Torn API is rate-limited
(Torn's official limit is 100 requests/min per user, rolling across all keys, plus per-endpoint "daily read limits" — the PDA's code
handles both: `'daily read limit reached'` in `api_utils.dart`, rate-limit backoff in
`war_controller.dart`), so constant polling is *wasteful by design*.

**Rule for us:** no fixed-interval background loops. Refresh is **event-driven** (user
pulls, screen opens, countdown expires). Timers exist only for known game-state deadlines
(travel, energy/nerve regen, hospital, jail), and polling intervals must be **adaptive**
(tight while a countdown is live, wide when idle).

Double-tap phone timers (energy/nerve fill, landing, cooldown end) are **deadline-driven and
one-shot**: the app asks the system clock app for a real timer (`AlarmClock.ACTION_SET_TIMER`),
and falls back to a one-shot exact `AlarmManager.setAlarmClock` alarm whose `TimerReceiver`
posts a notification when the device has no clock app. No polling, no WorkManager, no
background loop: the app spends zero battery between the tap and the fire (see `core/timer/`).

### 3. WebView-centric execution
~15 webview widgets (`lib/widgets/webviews/`), including an in-app browser with tabs/stacks,
a `memory_widget_browser` that keeps a WebView alive, and a userscript system that injects
JS into Torn pages. Several "actions" are performed by loading full Torn web pages
(e.g. `webview_full_awh.dart`, travel handlers in `webview/handlers/`).

**Why it's slow:** every WebView is its own renderer process (heavy memory), full page loads
are far slower than rendering a small JSON payload natively, and keeping WebViews alive
steals RAM from the native UI.

**Rule for us:** the core loop is **100 % native rendering of API data**. The PDA pattern
(always-on browsers, tab stacks, kept-alive webviews, userscript sprawl) is forbidden.
**Owner decision 2026-11-30:** because Torn keeps the API read-centric (anti-automation),
v1 adds a *strictly scoped* on-demand in-app browser with a scoped userscript runtime —
the design and its hard limits ship together with the actions feature. The browser is a
*door*, never a *room*.

### 4. Monolithic files and generated mega-models
`lib/models/api_v2/torn_v2.swagger.dart` is **1.6 MB** of generated code;
`lib/pages/profile_page.dart` is a **334 KB** single file; `webview_full.dart` is 308 KB.

**Why it's slow:** big widget trees and controllers make rebuilds and startup heavier; the
generated model bloats the binary and the compile step; giant files concentrate state so one
change can trigger wide invalidation.

**Rule for us:** model only the endpoints we actually use (hand-written or selectively
generated); keep screens small; split state per feature.

### 5. Dependency and runtime bloat
~90 pub dependencies in `pubspec.yaml`: the full Firebase suite (auth, firestore, database,
messaging, app-check, crashlytics, analytics, remote-config…), three local stores
(sqflite + sembast + Firestore), GetX + Rx streams, in-app webview, audio, charts, and more.
Plus a **server backend the user depends on** (~20 TypeScript cloud functions: stock sync,
alerts, loot, FFScooter, trade sync…).

**Why it's slow:** every plugin has startup cost and native libraries; Firebase alone adds
significant init time and memory; backend-dependent features add an extra network hop (and a
third-party point of failure) between the user and Torn. The more features, the more of all
this runs at once.

**Rule for us:** **no server backend of our own** — the app talks only to Torn (and at most
well-known public game-data APIs). Keep the dependency list short and justify every addition
in the PR (this is already in AGENTS.md §4). Offline-first with a single local store
(Room) instead of three.

### 6. Unbounded image downloads
Torn serves profile pictures from a CDN with **no thumbnail endpoint** (all `_100`, `.webp`,
`?w=` variants 404), and source pictures can be several megabytes. Downloading originals into a
list or keeping decoded bitmaps around is a direct path to jank, memory pressure and bandwidth
waste.

**Rule for us:** images are requested **only for a rendered, visible avatar**, sized to the
composable (`size()`-targeted downsampling), with WebP content negotiation (122 KB → 20 KB
measured), a bounded disk cache (50 MB) and a memory cache at 10 % of available RAM. No
prefetch, no background image sync, no animated decoders in lists. See
[ADR-008](https://mariob88.github.io/torn-efficient/project/decisions/adr-008-torn-image-cdn/).

### 7. Feature sprawl as background cost
The PDA ships: profile, chaining, war, travel, foreign stocks, chat, crimes, friends,
awards, trades, city, vault, loot, NPC alerts, FFScooter flights, stakeouts, spies,
userscripts, home-screen widgets, PiP, dark mode… Each feature adds timers, providers,
storage and API spend that run even when the user only wants "how much energy do I have?".

**Rule for us:** the feature set is **closed by default**. New features are added only via
owner decision (see the "Roadmap & scope" page on the docs site, mariob88.github.io/torn-efficient). Budget for each: how many API
calls/min it adds, how much UI surface, how much it adds to startup.

## Non-negotiable rules distilled from the above

| # | Rule |
|---|------|
| 1 | UI must render **instantly from local cache**; network refreshes it in the background (stale-while-revalidate). |
| 2 | One API client: priority queue + in-flight coalescing + batching. No shared FIFO for everything. |
| 3 | No fixed 1-second polling loops. Event-driven refresh + adaptive intervals for known countdowns only. |
| 4 | Respect the Torn rate limit (100/min per user): client-side governor (~30 calls/min — 30 % of the budget, configurable), exponential backoff on error, never retry-loop. |
| 5 | No WebView in the core loop; native rendering for the core. The v1 on-demand browser is a *door*, never a *room*: one main WebView, opened only by a user tap, warm only while the app is in the foreground, destroyed on `onStop` / idle / memory pressure, never read back, never scripted. A single short-lived popup WebView may exist only for a Torn Google/Apple login (`window.open`), and is destroyed when it closes. The userscript runtime is a separate, unapproved design. See [`actions-implementation.md`](actions-implementation.md). |
| 6 | Model only the endpoints we use. No mega-generated models. |
| 7 | Short dependency list; every new dependency needs a written justification. |
| 8 | No backend of our own; the app is a thin, fast client for Torn. |
| 9 | Closed feature set; the "Roadmap & scope" page on the docs site (mariob88.github.io/torn-efficient) is the menu, the owner picks. |
| 10 | Measure: app startup, memory footprint, scroll fluidity. If a feature regresses these, it must justify itself. |
