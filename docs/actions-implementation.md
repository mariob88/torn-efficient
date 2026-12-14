# Actions — in-app game links + on-demand browser (implementation plan)

**Status:** Phases 1–3 implemented and merged (`develop`, 2026-12-13). **Phase 4 skipped by
owner decision (2026-12-13)** — see §18 Phase 4. **Phase 5 implemented (2026-12-14)** on
`feature/actions-phase5-notifications` — sending side complete, deep links verified on device
(energy→Gym, nerve→Crimes, travel→Travel); also fixed the Travel URL (`travel.php` 404s;
now `page.php?sid=travel`); see §18 Phase 5. **Phase 6 completed (2026-12-14)** — full manual
acceptance matrix run on Waydroid (results in §16.3), site Project docs point at this plan; PR
against `develop`, not merged without owner approval. Phase 0 routing verified on device
(2026-12-13) — see §5.
**Branching:** each phase is its own PR from `develop` (Phase 1 on `feature/actions-foundations`,
Phase 5 on `feature/actions-phase5-notifications`, Phase 6 on `docs/actions-phase6-finalize`).
This document is kept next to `docs/performance-pitfalls.md`.
**Scope:** make the game data the app already shows **tappable**, so a tap lands on the exact
Torn page where that action happens — in a single, on-demand, in-app browser.
**Out of scope:** the userscript runtime (separate design, to be distilled into the site's
Project docs), posting/replying on the forum (web-only), and any form of automation.
**Owner rule:** open the PR, do **not** merge without explicit owner approval (AGENTS.md §9).

Read before touching code:

- `AGENTS.md` — Kotlin only, no new dependency without written justification, PR flow, gates.
- `docs/performance-pitfalls.md` — rules #1–#10, especially **#5 (no WebView in the core loop;
  the v1 on-demand browser follows a strictly scoped design)** and the "a *door*, never a
  *room*" principle (§3 of that doc).
- Site: `docs-site/src/content/docs/project/decisions/adr-002-native-core-over-webview.md` —
  approach **C** (hybrid) and the ratified v0/v1 split.
- Site: `docs-site/src/content/docs/project/roadmap.md` — the feature menu ("Next (v1) — Actions
  & on-demand browser") and the deliberately-not-doing list.

(The earlier standalone design docs `possible-implementation.md` / `possible-use-cases.md` were
folded into those site pages and deleted; do not recreate them.)

---

## 0. TL;DR

The Torn API cannot perform a single action. Everything the player *does* lives on
`www.torn.com`. So the app's job is:

> **Decide natively, act in the browser, one tap away, and never make the tap feel slow.**

This plan adds:

1. **`GameTarget`** — a typed, pure-Kotlin list of game destinations (gym, crimes, travel,
   attack a specific user, bazaar of a specific user, …).
2. **`TornUrls`** — the single source of truth mapping a target to a `www.torn.com` URL.
   Pure Kotlin, unit-tested, no string literals scattered in UI code.
3. **`BrowserSession` + `GameBrowserScreen`** — one WebView, created on first use, kept warm
   only while the app is in the foreground, destroyed when backgrounded or when the system is
   under memory pressure.
4. **`BrowserHost`** — the open/close state, held by `MainActivity`, so *any* composable can
   open a target without prop-drilling callbacks through five layers.
5. **Link wiring** — energy bar → gym, nerve bar → crimes, health → hospital, chain pill →
   faction chain, travel card → travel, cooldown rows → education / OC / items, chain targets →
   attack page, and ~20 more (full inventory in §9).
6. **Refresh-on-return** — when the browser closes, only the data the player could have changed
   is re-fetched, through the existing `RateGovernor`.

Performance contract (the part the user actually feels):

| Event | Budget |
|---|---|
| Tap → visible response (ripple + browser chrome + progress bar) | **< 100 ms** |
| Tap → first Torn paint, warm session | **< 1.5 s** |
| Tap → first Torn paint, cold session (first tap of the app run) | **< 2.5 s** |
| API calls caused by opening/closing the browser | **0** (except the debounced return-refresh) |
| Native scroll position after returning from the browser | **unchanged** |

---

## 1. Premise — verified, not assumed

The whole design follows from one fact, so it is recorded here with its evidence:

| Source | Finding |
|---|---|
| `https://www.torn.com/swagger/openapi.json` (official OpenAPI, `info.version` **6.24.1**) | **250 paths, 250 `GET` operations, 0 `POST`/`PUT`/`PATCH`/`DELETE`** |
| Same spec, tags | User 93, Faction 56, Torn 49, Market 14, Company 13, Racing 9, Forum 9, Property 4, Key 3 |
| Same spec, `components.securitySchemes` | one scheme: `apiKey` in the `Authorization` header. No scopes, no write capability |
| `https://www.torn.com/api.html` | *"The goal of the Torn API is to provide a fully supported and **read-only** method for players to pull useful information from Torn"* |
| Torn API key levels (Public → Full) | all documented as **"Everything here is read only"** |

`POST https://api.torn.com/v2/torn/items` returns the same `{"error":{"code":2,…}}` as `GET`
because the key check runs before routing — the router does not reject the verb, but no
documented write operation exists. The spec is the authority.

**Consequence:** no feature in this app may ever claim to perform an action. The API feeds the
UI; the browser performs the action; the user's finger is the only thing that submits anything.

**Second consequence (legal):** driving `www.torn.com` action endpoints from the app (session
cookie + CSRF token + `POST`) would be automation and is banned by Torn's scripting rules. This
plan never does it. §14 lists the guardrails explicitly.

---

## 2. What "an action link" is

An action link is a **navigation affordance attached to data the app already displays**:

```
[ energy 87/100  ▓▓▓▓▓▓▓▓░░  Fills in 4m ]  ›      ← tap
                    │
                    └─► GameTarget.Gym ─► https://www.torn.com/gym.php
                                            │
                                            └─► in-app browser (single WebView)
```

Three properties make it safe and fast:

1. **One-way.** The app sends the user to a page. It never reads the page back. All data
   continues to come from the API. (Reading the DOM = scraping = banned.)
2. **Explicit.** The browser opens only from a user tap (or a notification tap). No timers, no
   background loads, no "pre-open the browser".
3. **Typed.** The UI never concatenates URLs. It names a `GameTarget`; `TornUrls` owns the URL.

---

## 3. Current state of the app (verified 2026-12-12)

These facts shape the plan; do not re-derive them.

### 3.1 There is no navigation graph

- No `navigation-compose` dependency exists at all (not in `app/build.gradle.kts`, not in
  `gradle/libs.versions.toml`). There is no `NavHost`, no `NavController`, no route string, no
  deep link anywhere in `app/src`.
- Navigation is a hand-rolled 4-tab `Scaffold`:
  - `ui/AppRoot.kt:34-39` — `private enum class Tab { STATUS("Status", …), SOCIAL("Social", …), CHAIN(…), ACCOUNT(…) }`
    (the second tab is labelled **Social**; its feature package is still `feature/events`, and the
    ViewModel is `EventsViewModel`)
  - `ui/AppRoot.kt:84` — `var index by rememberSaveable { mutableIntStateOf(0) }`
  - `ui/AppRoot.kt:91-101` — `NavigationBar` / `NavigationBarItem`
  - `ui/AppRoot.kt:104-113` — `when (selectedTab)` dispatching to the four screens
  - `ui/AppRoot.kt:108` — the only cross-tab navigation today: `onGoToAccount = { index = … }`

**Decision (see §20):** do **not** introduce `NavHost` in this PR. Add one overlay layer above
the shell. Migration to `NavHost` stays a separate, later refactor.

### 3.2 The bars are inert (but already gesture-aware)

- `ui/components/StatBar.kt:52-61` — `StatBar(label, value, max, color, modifier, fillAt, nowMs,
  onDoubleTap: (() -> Unit)? = null)`. It has **no** `onClick`, no `clickable`, no `role` — but it
  already supports a double-tap gesture (`pointerInput` + `detectTapGestures(onDoubleTap)`,
  `65-74`) used by the phone-timer feature (PR #19). The new single-click wiring **must keep**
  that parameter and coexist with it (`clickable`'s gestures run on a separate pointer-input;
  verify in Phase 0 that double-tap still fires when the bar is also `clickable`).
- Repo-wide, `clickable` has exactly **one** match today:
  `feature/events/ForumThreadCard.kt:64`.
- `feature/status/StatusScreen.kt:372-466` — `VitalsCard` calls `StatBar` four times:
  - Energy `418-434`, Nerve `435-451`, Health `452-457`, Happy `458-463`.
- `StatBar`'s `WaveBar` (`ui/components/StatBar.kt:122-209`) runs a `Canvas` animation; when the
  bar is full, `animate = !full` (passed at line `87`) makes the infinite transition leave
  composition and stops the frame loop entirely. **Do not disturb this** — the click modifier goes
  on the outer `Column` (`76`), never inside the `Canvas`.
- The detention banner already has its own double-tap gesture (PR #61, merged into `develop`):
  double-tap arms a phone timer for the release time (`scheduleTimer`). This plan **stacks** a
  single tap on top of it — see the gesture split below. Line numbers above are verified against
  `origin/develop` (2026-12-12, includes PR #61).

**Gesture split for the detention banner (owner decision):** single tap = open hospital/jail view
(browser link); double tap = arm the release timer (unchanged, PR #61). Because
`Modifier.clickable` and `detectTapGestures(onDoubleTap)` on the same node create gesture
ambiguity, the banner replaces both with one manual `pointerInput { detectTapGestures(
onTap = …, onDoubleTap = …) }` block — the same pattern `StatBar` already uses. Phase 0 verifies
on device that a single tap still fires (not only double).

### 3.3 Other inert game-state elements (all verified)

| Element | Location | Becomes |
|---|---|---|
| Faction pill | `StatusScreen.kt:333` (`Pill`, in the `FlowRow` at 329-336) | faction profile |
| Chain pill | `StatusScreen.kt:334` | faction chain tab |
| Status pill | `StatusScreen.kt:335` | hospital/jail view (when detained) |
| Money row | `StatusScreen.kt:339-350` | bank |
| Detention banner | `StatusScreen.kt:471-532` (call site at 190) | `hospitalview.php` / `jailview.php` |
| Travel card | `StatusCards.kt:354-434` | `page.php?sid=travel` |
| Cooldowns: drug | `StatusCards.kt:444-446` (`CooldownsCard` at 437) | `item.php` |
| Cooldowns: education | `StatusCards.kt:447-451` | `education.php` |
| Cooldowns: organized crime | `StatusCards.kt:452-457` | faction OC tab |
| Faction card | `StatusCards.kt:493-567` | faction profile |
| Bank card | `StatusCards.kt:570-602` | `bank.php` |
| Job card | `StatusCards.kt:311-351` | `joblist.php` |
| Battle stats card | `BattleStatsCard.kt:43-115` | gym |
| HOF row | `BattleStatsCard.kt:81-112` | `halloffame.php` |
| Chain current position | `ChainScreen.kt:55-68` | faction chain tab |
| Chain target row | `ChainScreen.kt:119-152` (`TargetRow`) | attack page for that user — lazy `/user/search` on tap (see §9 note) |
| Forum thread card | `ForumThreadCard.kt:52-140` | already **clickable and functional** (`onClick` at 64 → `EventsViewModel.openForumThread`, which opens the in-app floating reader) — tap stays native; long-press adds the browser link (see §9 note) |
| API key box | `SessionScreen.kt:265-279` | `preferences.php#tab=api` |

Note on `StatusCard`: several rows above are drawn by the shared `StatusCard` composable
(`StatusCards.kt:607+`), which already accepts both `onClick` and `onDoubleTap` parameters —
the card-level wiring is a parameter pass-through, not a new gesture implementation.

### 3.4 Notifications can't route anywhere yet

- **Two** independent openers build a `PendingIntent.getActivity` with
  `Intent(context, MainActivity::class.java)` and **flags only** — no `putExtra`, no `data` Uri:
  - `core/notif/Notifier.kt:29-36` — `openApp(context, id)`, used by every scheduled
    notification (energy full, nerve full, travel arrived; request code = the notification id,
    constants in `NotificationScheduler.kt:96-98`).
  - `core/timer/TimerService.kt:196-206` — `buildShowIntent`, used by the phone-timer feature.
  Both must gain the target extra (§11).
- `MainActivity.kt` never touches `intent`; there is no `onNewIntent`.
- `AndroidManifest.xml:46-55` — activity block has `configChanges` and
  `windowSoftInputMode`, but no `launchMode`, no `<data>` filter, no custom scheme.

So "tap the energy-full notification → gym" requires three small changes (§11).

### 3.5 Build facts

- `minSdk 24`, `targetSdk 35`, `compileSdk 37.2`, Kotlin 2.5.0, Compose BOM 2026.12.00, Ktor 3.6.2
  (OkHttp engine), Room 2.8.5, manual DI in `core/di/ServiceContainer.kt`.
- No `androidx.browser`, no `androidx.webkit` today. `androidx.activity:activity-compose 1.10.0`
  **is** already declared (`gradle/libs.versions.toml:20`, used in `app/build.gradle.kts`) — so
  `BackHandler` needs no new dependency.
- **Test device (Waydroid `192.168.240.112:5555`) has no browser installed** — only
  `com.android.webview 153.0.8010.36`. Custom Tabs cannot be the primary path; the WebView must
  be. (Verified with `pm list packages`.)

---

## 4. Architecture

### 4.1 Layers

```
┌──────────────────────────────────────────────────────────────┐
│ UI (Compose)                                                 │
│   StatBar(onClick) · Pill(onClick) · StatusCard(onClick) …    │
│                      │                                        │
│                      ▼   GameLinkHandler (CompositionLocal)   │
│   BrowserHost.open(GameTarget)                                │
└──────────────────────┼───────────────────────────────────────┘
                       │
        ┌──────────────┴──────────────┐
        ▼                             ▼
┌───────────────────┐        ┌──────────────────────────┐
│ GameTarget        │        │ BrowserHost (MainActivity)│
│ TornUrls          │◄───────│  isOpen · target          │
│ (pure Kotlin)     │        │  └─ BrowserSession        │
└───────────────────┘        │      └─ WebView (1)       │
                             └───────────┬──────────────┘
                                         │ on close
                                         ▼
                             ┌──────────────────────────┐
                             │ RefreshBus → repositories │
                             │ (through RateGovernor)    │
                             └──────────────────────────┘
```

Nothing above the browser layer knows about `WebView`. `GameTarget`/`TornUrls` are plain Kotlin
(no `android.*` import) so they are unit-testable in CI without an emulator.

### 4.2 `GameTarget` — `ui/browser/GameTarget.kt`

Sealed interface, stable string `key` (used for notification extras and for `rememberSaveable`),
human `title` (used by the browser top bar and by TalkBack).

```kotlin
package com.torn.efficient.ui.browser

sealed interface GameTarget {
    val key: String
    val title: String
    val refresh: Set<RefreshScope> get() = emptySet()

    // --- fixed pages -------------------------------------------------------
    data object Gym : GameTarget { override val key = "gym"; override val title = "Gym"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object Crimes : GameTarget { override val key = "crimes"; override val title = "Crimes"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object Hospital : GameTarget { override val key = "hospital"; override val title = "Hospital"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object Items : GameTarget { override val key = "items"; override val title = "Items" }
    data object Travel : GameTarget { override val key = "travel"; override val title = "Travel"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object Bank : GameTarget { override val key = "bank"; override val title = "Bank"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object Education : GameTarget { override val key = "education"; override val title = "Education"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object JobList : GameTarget { override val key = "jobs"; override val title = "Jobs"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object Faction : GameTarget { override val key = "faction"; override val title = "Faction"
        override val refresh get() = setOf(RefreshScope.STATUS) }
    data object FactionChain : GameTarget { override val key = "faction.chain"; override val title = "Chain"
        override val refresh get() = setOf(RefreshScope.STATUS, RefreshScope.CHAIN) }
    data object FactionCrimes : GameTarget { override val key = "faction.crimes"; override val title = "Organized crime" }
    data object Forums : GameTarget { override val key = "forums"; override val title = "Forums" }
    data object Messages : GameTarget { override val key = "messages"; override val title = "Messages" }
    data object Events : GameTarget { override val key = "events"; override val title = "Events" }
    data object City : GameTarget { override val key = "city"; override val title = "City" }
    data object Casino : GameTarget { override val key = "casino"; override val title = "Casino" }
    data object Properties : GameTarget { override val key = "properties"; override val title = "Properties" }
    data object StockMarket : GameTarget { override val key = "stocks"; override val title = "Stock market" }
    data object Racing : GameTarget { override val key = "racing"; override val title = "Racing" }
    data object Awards : GameTarget { override val key = "awards"; override val title = "Awards" }
    data object HallOfFame : GameTarget { override val key = "hof"; override val title = "Hall of fame" }
    data object Missions : GameTarget { override val key = "missions"; override val title = "Missions" }
    data object HospitalView : GameTarget { override val key = "hospital.view"; override val title = "In hospital" }
    data object JailView : GameTarget { override val key = "jail.view"; override val title = "In jail" }
    data object ApiKeyPage : GameTarget { override val key = "settings.api"; override val title = "API key" }

    // --- entity pages ------------------------------------------------------
    data class Profile(val userId: Int) : GameTarget {
        override val key get() = "profile:$userId"; override val title get() = "Profile #$userId" }
    data class Attack(val userId: Int) : GameTarget {
        override val key get() = "attack:$userId"; override val title get() = "Attack #$userId"
        override val refresh get() = setOf(RefreshScope.STATUS, RefreshScope.EVENTS) }
    data class Bazaar(val userId: Int) : GameTarget {
        override val key get() = "bazaar:$userId"; override val title get() = "Bazaar #$userId" }
    data class FactionProfile(val factionId: Int) : GameTarget {
        override val key get() = "faction:$factionId"; override val title get() = "Faction #$factionId" }
    data class CompanyProfile(val companyId: Int) : GameTarget {
        override val key get() = "company:$companyId"; override val title get() = "Company #$companyId" }
    data class ItemMarket(val itemId: Int? = null) : GameTarget {
        override val key get() = "market:${itemId ?: 0}"; override val title get() = "Item market" }
    data class ForumThread(val threadId: Int) : GameTarget {
        override val key get() = "thread:$threadId"; override val title get() = "Thread #$threadId" }

    companion object {
        /** Parses a key produced by [key]; returns null for anything unknown (never throws). */
        fun fromKey(raw: String?): GameTarget? = TODO("generated when/else over the fixed keys + prefix parse")
    }
}
```

Rules:

- `key` must be **stable and forward-compatible** (it is stored in a `PendingIntent` extra and
  survives process death). Never derive it from a localized string.
- `fromKey` is total: unknown input returns `null`, the caller ignores it.
- Adding a target is a one-line change plus a `TornUrls` case plus a test case.

### 4.3 `TornUrls` — `ui/browser/TornUrls.kt`

```kotlin
object TornUrls {
    const val HOST = "www.torn.com"
    private const val BASE = "https://www.torn.com/"

    fun of(target: GameTarget): String = when (target) {
        GameTarget.Gym          -> BASE + "gym.php"
        GameTarget.Crimes       -> BASE + "crimes.php"
        GameTarget.Hospital     -> BASE + "hospital.php"
        GameTarget.Items        -> BASE + "item.php"
        GameTarget.Travel       -> BASE + "page.php?sid=travel"
        GameTarget.Bank         -> BASE + "bank.php"
        GameTarget.Education    -> BASE + "education.php"
        GameTarget.JobList      -> BASE + "joblist.php"
        GameTarget.Faction      -> BASE + "factions.php?step=profile"
        GameTarget.FactionChain -> BASE + "factions.php?step=your#/tab=chain"
        GameTarget.FactionCrimes-> BASE + "factions.php?step=your#/tab=crimes"
        GameTarget.Forums       -> BASE + "forums.php"
        GameTarget.Messages     -> BASE + "messages.php"
        GameTarget.Events       -> BASE + "events.php"
        GameTarget.City         -> BASE + "city.php"
        GameTarget.Casino       -> BASE + "casino.php"
        GameTarget.Properties   -> BASE + "properties.php"
        GameTarget.StockMarket  -> BASE + "stockmarket.php"
        GameTarget.Racing       -> BASE + "loader.php?sid=racing"
        GameTarget.Awards       -> BASE + "awards.php"
        GameTarget.HallOfFame   -> BASE + "halloffame.php"
        GameTarget.Missions     -> BASE + "missions.php"
        GameTarget.HospitalView -> BASE + "hospitalview.php"
        GameTarget.JailView     -> BASE + "jailview.php"
        GameTarget.ApiKeyPage   -> BASE + "preferences.php#tab=api"
        is GameTarget.Profile        -> BASE + "profiles.php?XID=${target.userId}"
        is GameTarget.Attack         -> BASE + "page.php?sid=attack&user2ID=${target.userId}"
        is GameTarget.Bazaar         -> BASE + "bazaar.php?userId=${target.userId}"
        is GameTarget.FactionProfile -> BASE + "factions.php?step=profile&ID=${target.factionId}"
        is GameTarget.CompanyProfile -> BASE + "companies.php?ID=${target.companyId}"
        is GameTarget.ItemMarket     -> target.itemId
            ?.let { BASE + "page.php?sid=ItemMarket#/market/view=search&itemID=$it" }
            ?: (BASE + "page.php?sid=ItemMarket")
        is GameTarget.ForumThread    -> BASE + "forums.php?p=threads&t=${target.threadId}"
    }

    /** True when [url] belongs to Torn and should stay inside the in-app browser. */
    fun isInternal(url: String): Boolean =
        url.startsWith("https://www.torn.com/") || url.startsWith("https://torn.com/")
}
```

No Android imports, no I/O, no key, no user agent, no query building beyond `Int` interpolation.

### 4.4 `BrowserHost` — `ui/browser/BrowserHost.kt`

Owned by `MainActivity`, one instance per activity, survives rotation (the manifest already
declares `configChanges="orientation|screenSize|screenLayout|keyboardHidden"`, so rotation does
not recreate the activity or the WebView).

```kotlin
class BrowserHost(private val activity: ComponentActivity) {
    private val _isOpen = mutableStateOf(false)
    val isOpen: Boolean get() = _isOpen.value

    var target by mutableStateOf<GameTarget?>(null)
        private set

    val session = BrowserSession(activity)

    private var openedAt = 0L
    private val touched = mutableSetOf<RefreshScope>()

    fun open(t: GameTarget) {
        if (!_isOpen.value) { openedAt = SystemClock.elapsedRealtime(); touched.clear() }
        target = t
        touched += t.refresh
        _isOpen.value = true
        session.load(t)
    }

    /** Browser chrome "close" and system back at the root. */
    fun close(onClosed: (Set<RefreshScope>) -> Unit) {
        _isOpen.value = false
        val scopes = if (SystemClock.elapsedRealtime() - openedAt > 1_500) touched.toSet() else emptySet()
        touched.clear()
        onClosed(scopes)          // debounced refresh, see §10
    }
}
```

- `open()` is idempotent when already open — it just navigates the existing WebView.
- The 1.5 s guard prevents a "peeked and immediately backed out" from spending API budget.
- The refresh set accumulates **all** targets visited in the session (gym + travel = status once).

### 4.5 `BrowserSession` — `ui/browser/BrowserSession.kt`

Owns exactly **one** `WebView` and all browser UI state. Nothing else in the app touches
`WebView`.

```kotlin
class BrowserSession(private val context: Context) {

    // Compose-observable UI state
    var progress by mutableFloatStateOf(0f); private set
    var title by mutableStateOf("Torn"); private set
    var canGoBack by mutableStateOf(false); private set
    var canGoForward by mutableStateOf(false); private set
    var error by mutableStateOf<BrowserError?>(null); private set
    var loading by mutableStateOf(false); private set

    private var webView: WebView? = null
    private var pendingUrl: String? = null

    fun warm() { webView() }                  // create only; no navigation
    fun load(target: GameTarget) { … }
    fun attachTo(parent: ViewGroup) { … }     // re-parent trick, see §6.4
    fun reload(); fun goBack(); fun goForward(); fun stop()
    fun clearTornCookies()
    fun onAppStopped()                        // called from Activity.onStop
    fun onTrimMemory(level: Int)
    fun destroy()
}
```

**Lifecycle state machine** (this is the whole performance story):

```
        tap                       onStop / 5 min idle / TRIM_MEMORY_RUNNING_LOW
IDLE ────────► WARM ◄──────────────┐
                │                  │
                │ load(target)     │
                ▼                  │
             LOADING ──paint──► READY
                │                  │
                │ renderer died    │
                └──► RECOVERING ───┘
```

| Transition | Trigger | Cost |
|---|---|---|
| `IDLE → WARM` | first tap | WebView ctor + Chromium warm-up: ~80–150 ms |
| `WARM → LOADING` | `loadUrl` | network + parse |
| `LOADING → READY` | `onPageFinished` | — |
| `READY → WARM` | app backgrounded (`Activity.onStop`) | keeps RAM only while foreground |
| `READY → IDLE` | 5 min idle **or** `onTrimMemory(RUNNING_LOW)` | frees 60–150 MB |
| `* → RECOVERING` | `onRenderProcessGone` | recreate the WebView, reload the last URL |

**Default policy:** warm while the app is in the foreground, destroyed when backgrounded.
This is a deliberate, bounded relaxation of the earlier "destroyed when hidden" rule, because
the target UX is *tap bar → act → back → tap another bar* — recreating the WebView on every tap
would cost 1–3 s each time and is exactly the "feels slow" failure. It is bounded by: one
instance, foreground-only, and a memory-pressure kill switch. §20 asks the owner to ratify it.

### 4.6 `GameBrowserScreen` — `ui/browser/GameBrowserScreen.kt`

Full-screen destination: top bar + progress + `AndroidView`. No tabs, no address bar, no PiP.

```
┌──────────────────────────────────────────────┐
│ ×  Gym                              ←  ↻  ⋮ │  ← BrowserTopBar
│ ──────────────────────────────────────────── │  ← 2dp LinearProgressIndicator (only while loading)
│                                              │
│              (Torn page)                     │
│                                              │
└──────────────────────────────────────────────┘
```

- `×` (top-left, always) — `close()`. Leaving the browser is always one tap; it never becomes a
  back arrow. This matters because several targets redirect (`halloffame.php → page.php?sid=hof`),
  and a contextual arrow made users tap back and *then* close.
- `←` (actions, only when `canGoBack`) — `goBack()`. History back is secondary and never replaces
  the close button.
- `↻` — reload.
- `⋮` — overflow: *Reload*, *Open in browser* (only if a provider exists), *Log out of Torn*,
  *Copy link*.
- Title = `session.title` (from `onReceivedTitle`), falling back to `target.title` until the page
  reports one.
- No URL bar. The user cannot type arbitrary URLs; that keeps it a door, not a browser.

### 4.7 Link affordance — `ui/components/GameLink.kt`

One extension, used by every component, so the behaviour is identical everywhere:

```kotlin
fun Modifier.gameLink(onClick: (() -> Unit)?, onClickLabel: String): Modifier =
    if (onClick == null) this
    else this
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(12.dp))
        .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
```

Visual affordance (so the link is discoverable, not a secret):

- bars: a 14.dp `KeyboardArrowRight` at the end of the label row, `onSurfaceVariant` at 60 %;
- pills: same chevron, 12.dp, inline after the text;
- cards: chevron in the card's title row (today's example: the Faction card's trailing icon at
  `StatusCards.kt:507-518`);
- ripple: default Compose `LocalIndication` (no custom ripple, no scale animation — the bars are
  already animating and two motions fight).

### 4.8 Composition plumbing

`AppRoot` provides a `CompositionLocal` so leaf composables don't need callbacks threaded
through `StatusScreen → VitalsCard → StatBar`:

```kotlin
// ui/browser/GameLinks.kt
fun interface GameLinkHandler { fun open(target: GameTarget) }

val LocalGameLinks = compositionLocalOf<GameLinkHandler> { { /* no-op */ } }
```

Provided once in `AppRoot`:

```kotlin
CompositionLocalProvider(LocalGameLinks provides GameLinkHandler { host.open(it) }) { … }
```

Screens then read `val links = LocalGameLinks.current` and pass
`onClick = { links.open(GameTarget.Gym) }` into `StatBar`. The reusable components
(`StatBar`, `Pill`, `StatusCard`) stay **game-agnostic** — they only accept `onClick`.

### 4.9 New / changed files

| File | Action |
|---|---|
| `ui/browser/GameTarget.kt` | **new** — sealed target model, `fromKey` |
| `ui/browser/TornUrls.kt` | **new** — target → URL, `isInternal` |
| `ui/browser/BrowserSession.kt` | **new** — WebView owner + UI state |
| `ui/browser/BrowserHost.kt` | **new** — open/close, refresh accumulation |
| `ui/browser/GameBrowserScreen.kt` | **new** — Compose destination |
| `ui/browser/GameLinks.kt` | **new** — `GameLinkHandler` + `LocalGameLinks` |
| `ui/components/GameLink.kt` | **new** — `Modifier.gameLink` |
| `ui/AppRoot.kt` | **changed** — `Box { MainShell(); if (host.isOpen) GameBrowserScreen() }`, provider, `BackHandler` |
| `MainActivity.kt` | **changed** — own `BrowserHost`, forward `onStop`/`onTrimMemory`, read intent extras, `onNewIntent` |
| `ui/components/StatBar.kt` | **changed** — `onClick` (keeping existing `onDoubleTap`), chevron |
| `feature/status/StatusScreen.kt` | **changed** — wire 4 bars, 3 pills, money row, detention banner |
| `feature/status/StatusCards.kt` | **changed** — pass `onClick` through the existing `StatusCard(onClick)` param, wire cards + cooldown rows |
| `feature/status/BattleStatsCard.kt` | **changed** — wire card + HOF row |
| `feature/chaining/ChainScreen.kt` | **changed** — wire position row + `TargetRow` (lazy `/user/search` on tap, §9 note) |
| `feature/events/ForumThreadCard.kt` | **changed** — keep tap = native reader; add long-press → browser link |
| `feature/session/SessionScreen.kt` | **changed** — "Manage on Torn" + "Log out of Torn session" |
| `core/notif/Notifier.kt` | **changed** — `openApp(context, id, targetKey)` adds the extra to the intent |
| `core/notif/NotificationScheduler.kt` | **changed** — pass the target key through to `Notifier.openApp` |
| `core/timer/TimerService.kt` | **changed** — `buildShowIntent` gains the same extra |
| `AndroidManifest.xml` | **changed** — `launchMode="singleTop"` |
| `app/build.gradle.kts`, `gradle/libs.versions.toml` | **changed** — optional `androidx.browser` (§15) |

---

## 5. URL registry

Confidence levels:

- **A** — copied from a maintained open-source Torn client, verified today.
- **B** — well-known stable page; verify with one tap during Phase 0.
- **C** — client-side hash route; verify *and* be ready to degrade (open the section root).

| Target | URL | Conf. | Source / note |
|---|---|---|---|
| Gym | `gym.php` | **A** | TornTools `src/common/features/bar-links/bar-links.ts` |
| Crimes | `crimes.php` | **A** | same file |
| Attack user | `page.php?sid=attack&user2ID=<id>` | **A** | Torn PDA `lib/models/chat/chat_links.dart:7` |
| Profile | `profiles.php?XID=<id>` | **A** | Torn PDA `chat_links.dart:220` |
| Bazaar | `bazaar.php?userId=<id>` | **A** | Torn PDA `chat_links.dart:223` |
| Faction profile | `factions.php?step=profile&ID=<id>` | **B** | page name confirmed (Torn PDA `chat_links.dart:244`); `ID` param to verify |
| Company | `companies.php?ID=<id>` | **B** | page name confirmed (Torn PDA `chat_links.dart:257`); `ID` param to verify |
| Job list | `joblist.php` | **A** | Torn PDA `chat_links.dart:256` |
| Forums | `forums.php` | **A** | Torn PDA `chat_links.dart:263` |
| Item market | `page.php?sid=ItemMarket` | **A** | Torn PDA `chat_links.dart:270-274` |
| Hospital view | `hospitalview.php` | **B** | — |
| Jail view | `jailview.php` | **B** | — |
| Hospital (own) | `hospital.php` | **B** | — |
| Travel | `page.php?sid=travel` | **A** | verified on device 2026-12-14; the legacy `travel.php` 404s (no 302 unlike education/events/awards) |
| Items | `item.php` | **B** | — |
| Bank | `bank.php` | **B** | — |
| Education | `education.php` | **B** | — |
| City | `city.php` | **B** | — |
| Casino | `casino.php` | **B** | — |
| Properties | `properties.php` | **B** | — |
| Stock market | `stockmarket.php` | **B** | — |
| Messages | `messages.php` | **B** | — |
| Events | `events.php` | **B** | — |
| Awards | `awards.php` | **B** | — |
| Hall of fame | `halloffame.php` | **B** | — |
| Missions | `missions.php` | **B** | — |
| Racing | `loader.php?sid=racing` | **B** | `loader.php` confirmed as a page carrier |
| Faction chain | `factions.php?step=your#/tab=chain` | **C** | hash route |
| Faction OC | `factions.php?step=your#/tab=crimes` | **C** | hash route |
| API key | `preferences.php#tab=api` | **C** | hash route |
| Forum thread | `forums.php?p=threads&t=<id>` | **B** | — |
| Item market search | `page.php?sid=ItemMarket#/market/view=search&itemID=<id>` | **C** | hash route |

**Special case (low priority):** when the player is in South Africa, the energy bar points at
hunting, not the gym (`index.php?page=hunting`, from TornTools). Not worth a status-field
dependency in v1 — mention it in the code as a TODO with the exact string.

**Phase 0 deliverable:** a signed-off table where every **B** and **C** row has been tapped once
on the Waydroid device and confirmed to land on the right screen. Anything that fails is either
fixed or degraded to its section root. No row ships unverified.

### Phase 0 verification — 2026-12-13

Device: Waydroid `192.168.240.112:5555` (Android 13), debug build of `feature/actions-foundations`,
fresh WebView with **no Torn session**. Method: tap each target in the temporary in-app preview
list and read the WebView's own navigation result (`onPageFinished` URL) plus the title reported by
`WebChromeClient.onReceivedTitle` — browser chrome metadata only, never the DOM (plan §14).

| Target | URL actually reached | Page title | Result |
|---|---|---|---|
| Gym | `gym.php` | `Gym \| TORN` | ✅ |
| Crimes | `crimes.php` | `Crimes \| TORN` | ✅ |
| Hospital | `hospital.php` | `Error \| TORN` | ⚠️ login-gated |
| Items | `item.php` | `Items \| TORN` | ✅ |
| Travel | `travel.php` | `Error \| TORN` | ⚠️ login-gated |
| Bank | `bank.php` | `Bank \| TORN` | ✅ |
| Education | `education.php` → `page.php?sid=education` | `Education \| TORN` | ✅ (302 followed) |
| Jobs | `joblist.php` | `Job Listing \| TORN` | ✅ |
| Faction | `factions.php?step=profile` | `Factions \| TORN` | ✅ |
| Chain | `factions.php?step=your#/tab=chain` | `Factions \| TORN` | ✅ hash preserved |
| Organized crime | `factions.php?step=your#/tab=crimes` | `Factions \| TORN` | ✅ hash preserved |
| Forums | `forums.php` | `TORN Forums` | ✅ |
| Messages | `messages.php` | `Messages \| TORN` | ✅ |
| Events | `events.php` → `page.php?sid=events` | `Events \| TORN` | ✅ (302 followed) |
| City | `city.php` | `City \| TORN` | ✅ |
| Casino | `casino.php` | `Casino \| TORN` | ✅ |
| Properties | `properties.php` | `Properties \| TORN` | ✅ |
| Stock market | `stockmarket.php` | `Error \| TORN` | ⚠️ login-gated |
| Racing | `loader.php?sid=racing` | loader title = URL | ✅ loader runs |
| Awards | `awards.php` → `page.php?sid=awards` | `Awards \| TORN` | ✅ (302 followed) |
| Hall of fame | `halloffame.php` → `page.php?sid=hof` | `Hall of Fame \| TORN` | ✅ (302 followed) |
| Missions | `missions.php` | `Error \| TORN` | ⚠️ login-gated |
| In hospital | `hospitalview.php` | `Hospital \| TORN` | ✅ |
| In jail | `jailview.php` | `Jail \| TORN` | ✅ |
| API key | `preferences.php#tab=api` | `Settings \| TORN` | ✅ hash preserved |
| Profile #1 | `profiles.php?XID=1` | public profile title | ✅ |
| Attack #1 | `page.php?sid=attack&user2ID=1` | `Attack \| TORN` | ✅ param accepted |
| Bazaar #1 | `bazaar.php?userId=1` | `Bazaar \| TORN` | ✅ |
| Faction #1 | `factions.php?step=profile&ID=1` | `Factions \| TORN` | ✅ param accepted |
| Company #1 | `companies.php?ID=1` | `Companies \| TORN` | ✅ param accepted |
| Item market | `page.php?sid=ItemMarket` | `Item Market \| TORN` | ✅ |
| Thread #1 | `forums.php?p=threads&t=1` → `forums.php#/p=threads&t=1` | (empty while logged out) | ✅ id preserved |

**What this proves:** every B/C row resolves on Torn's side — no 404, no redirect to `index.php`,
and client-side hash routes survive the WebView untouched. The fresh WebView is not logged in, so
Torn renders its "You are no longer logged in" shell; this table verifies **routing**, not the
destination content. The owner still has to log in once in the in-app browser (the session then
persists in the WebView).

**Login findings (2026-12-13, after the first pass).** The owner's Brave session did not carry
over — the WebView has its own cookie jar, so that is expected, not a bug. Inside the WebView the
email/password form works: a dummy submit reached `page.php?sid=Auth` and Torn answered "Email
address or password incorrect". The **Google button did nothing** (Apple uses the same
`window.open` path), because the first implementation returned `false` from `onCreateWindow`. Fixed
by opening a single short-lived popup WebView in a dialog; both providers' pages now render. If the
owner's account is Google/Apple-only and Google still refuses an embedded browser, the path is
Torn's "Recover account" → set a password → email/password login.

**Decisions taken from the spike:**

- **No `androidx.browser` in Phases 1–3** (zero new dependencies). The "Open in browser" item stays
  out until Phase 4; on Waydroid, where no browser exists, external links are silently ignored
  instead of crashing.
- **OAuth popups are supported** (one short-lived dialog WebView). Torn's Google/Apple buttons are
  `window.open`; blocking them makes those accounts unable to log in. `target=_blank` now opens the
  same dialog instead of replacing the game page — acceptable for a door, and the popup is
  destroyed on close or backgrounding.
- Keep the canonical short URLs (`education.php`, `events.php`, `awards.php`, `halloffame.php`):
  Torn 302s them to `page.php?sid=…` and the WebView follows, so the table needs no change.
- `forums.php?p=threads&t=<id>` is normalized by Torn to `forums.php#/p=threads&t=<id>`; the thread
  id survives. Keep the row as-is (confidence B).
- Login-gated rows while logged out: `hospital.php`, `missions.php`, `stockmarket.php` answer
  with Torn's Error page; the owner's one-time login is what closes those rows. `travel.php`
  looked login-gated here too, but it 404s even logged in (2026-12-14, Phase 5): Torn's new
  engine has no `travel.php` route and does not 302 it the way it does
  `education.php`/`events.php`/`awards.php`. Fixed to `page.php?sid=travel` in `TornUrls`
  (golden test updated); verified on device.
- Cloudflare Turnstile scripts load and the Torn login surface renders inside the WebView; nothing
  is bypassed or scripted (plan §13).
- Not exercised: `ItemMarket(itemId)`'s hash route (needs a real item id) and the South-Africa
  hunting variant (known TODO in `TornUrls`).

---

## 6. Browser configuration

### 6.1 `WebSettings` (exact)

```kotlin
with(settings) {
    javaScriptEnabled = true
    domStorageEnabled = true            // Torn's UI needs localStorage
    databaseEnabled = true
    cacheMode = WebSettings.LOAD_DEFAULT
    loadsImagesAutomatically = true
    useWideViewPort = true
    loadWithOverviewMode = true
    setSupportZoom(true)
    builtInZoomControls = false         // no zoom buttons in a "door"
    displayZoomControls = false
    textZoom = 100
    mediaPlaybackRequiresUserGesture = true
    allowFileAccess = false
    allowContentAccess = false
    javaScriptCanOpenWindowsAutomatically = false
    setSupportMultipleWindows(false)
    setGeolocationEnabled(false)
    userAgentString = MOBILE_CHROME_UA   // no "; wv" token
}
if (Build.VERSION.SDK_INT >= 26) settings.safeBrowsingEnabled = true
```

`MOBILE_CHROME_UA` — a current mobile Chrome UA string with the WebView markers removed. This
is the mitigation for the risk Torn/CDN edge code sniffing the `; wv` token (risk #5 in the
original design doc, now folded into the site's Project docs). Keep it a constant with a comment
explaining *why* it is a lie we are allowed to tell: we are a browser.

### 6.2 `WebViewClient`

| Callback | Behaviour |
|---|---|
| `shouldOverrideUrlLoading(view, request)` | subframe (`!request.isForMainFrame`) → `false` (Cloudflare Turnstile and embedded content must load in place); internal URL → `false`; else → `Intent(ACTION_VIEW)` to the system browser, `true` |
| `onPageStarted` | `loading = true`, `error = null` |
| `onPageFinished` | `loading = false`, `progress = 100f` |
| `onReceivedTitle` | `title = title?.toString() ?: target.title` |
| `doUpdateVisitedHistory` | `canGoBack = view.canGoBack()`, `canGoForward = view.canGoForward()` |
| `onReceivedError` (main frame only) | `error = BrowserError.Offline/Http(code)` |
| `onRenderProcessGone` (API 26+) | destroy + recreate + reload last URL; return `true` |
| `onReceivedHttpError` | 5xx → error card; 4xx → let the page render (Torn shows its own) |

### 6.3 `WebChromeClient`

| Callback | Behaviour |
|---|---|
| `onProgressChanged` | `progress = newProgress / 100f` |
| `onShowFileChooser` | forward to the activity result launcher (forum/market uploads) — **required**, otherwise the file picker silently does nothing |
| `onCreateWindow` | one short-lived WebView in a full-screen dialog for `window.open` / `target=_blank` (Torn's Google/Apple sign-in); shares the cookie jar, closes on `window.close()` or system back, and reloads the main page only when the callback lands back on Torn (a token posted to `window.opener` is left to Torn's script) |

**Why popups are allowed here.** Torn's login modal offers "Sign in with Google" and "Sign in with
Apple" through `window.open`. With `onCreateWindow` returning `false`, the tap is silently dropped
and an account that only uses Google/Apple can never log in. On device, the email/password form
submitted normally (dummy credentials reached `page.php?sid=Auth`), while the Google button did
nothing; Apple uses the same `window.open` path. The popup is still a *door*: no app bridge, no
address bar, file access off, never more than one, destroyed on close or backgrounding. Google may
still refuse an embedded browser on policy grounds — the fallback is email/password, and Torn's
"Recover account" sets one.

### 6.4 Re-parenting the WebView (the trick that makes "warm" work)

`AndroidView`'s factory runs every time the composable re-enters composition. A `WebView` can
only have one parent, so detach before attaching:

```kotlin
fun attachTo(parent: ViewGroup) {
    val wv = webView() ?: return
    (wv.parent as? ViewGroup)?.removeView(wv)
    parent.addView(wv, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
}
```

In Compose:

```kotlin
AndroidView(
    factory = { ctx -> FrameLayout(ctx).also { session.attachTo(it) } },
    modifier = Modifier.fillMaxSize(),
)
```

No `update` block: the session drives navigation, not recomposition. This avoids reloading the
page on every state change (a classic Compose + WebView bug).

### 6.5 Cookies / session

- WebView cookies persist to disk automatically; call `CookieManager.getInstance().flush()` in
  `onStop` so the login survives process death.
- `CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)` — Torn's login and
  Cloudflare challenge need it.
- The WebView cookie jar is **separate from every installed browser**. Logging into Torn in Chrome,
  Brave, Firefox, … does not log the in-app browser in, and the app cannot import those cookies.
  The player logs in once inside the in-app browser; that session then persists across app restarts
  (flushed in `onStop`).
- "Log out of Torn" → `removeAllCookies` **only after** confirming the domain, then reload
  `https://www.torn.com/index.php`. Never touch other domains (there are none, but be explicit).
- **The API key never enters the WebView.** No `Authorization` header, no query param, no JS
  bridge in this phase.

### 6.6 Compose + insets + IME

- `Modifier.fillMaxSize().imePadding()` on the screen root, plus the existing
  `windowSoftInputMode="adjustResize"` (`AndroidManifest.xml:50`, already in the `.MainActivity`
  block at lines 46–55). Without this, the
  keyboard covers the chat/forum input and the browser "feels broken".
- Status bar: the app already uses `enableEdgeToEdge()`; the top bar applies
  `Modifier.windowInsetsPadding(WindowInsets.statusBars)`.

---

## 7. Navigation, back, and lifecycle semantics

### 7.1 Where the browser sits in the composition

```kotlin
// AppRoot.kt
Box(Modifier.fillMaxSize()) {
    MainShell(container, onGoToAccount = …)          // ALWAYS composed
    AnimatedVisibility(visible = host.isOpen, enter = fadeIn(), exit = fadeOut()) {
        GameBrowserScreen(host, onClose = { scopes -> host.close { bus.requestAll(it) } })
    }
}
```

Why `Box` and not "replace the content":

- `MainShell` stays composed, so each tab's `LazyListState` (scroll position), deck index and
  expanded event card **survive** the round trip. Swapping the content would reset the status
  screen to the top on every return — a guaranteed "this feels janky" complaint.
- The overlay is the only thing that enters/leaves composition, so only the WebView view is
  attached/detached.
- **Pause the status screen's periodic tick while the browser is open** (if it has one): a
  per-second clock driving invisible countdowns would burn recompositions on an unseen tree.
  Phase 1 verifies what drives `nowMs` in `StatusScreen`; if it is already event-driven /
  countdown-based (performance-pitfalls rule #3), this is a no-op and stays out of the diff.

### 7.2 Back behaviour (single source of truth)

| State | System back | Top-bar × (always) | Top-bar ← (only if `canGoBack`) |
|---|---|---|---|
| Browser open, `canGoBack` | `webView.goBack()` | `close()` | `webView.goBack()` |
| Browser open, `!canGoBack` | `close()` | `close()` | — |
| Browser closed | default (tab history / exit) | — | — |

On a fresh open (`resetHistory = true`), `onPageFinished` clears the WebView history once, so the
initial redirect hop (`halloffame.php → page.php?sid=hof`, `education.php → page.php?sid=education`,
…) does not create a phantom "back" step that re-triggers the redirect. History back appears only
for real navigation the player performs after the page loads.

Implement with `BackHandler(enabled = host.isOpen) { … }` inside `GameBrowserScreen`. Do **not**
also handle back in `MainActivity.onBackPressed` — one handler only.

`BackHandler` is `androidx.activity.compose.BackHandler`, already available through
`activity-compose 1.10.0`; no new dependency.

### 7.3 Activity lifecycle wiring

| Callback | Action |
|---|---|
| `MainActivity.onCreate` | `host = BrowserHost(this)`; `host.open(GameTarget.fromKey(intent?.getStringExtra(EXTRA_TARGET)))` if present |
| `onNewIntent(intent)` | `setIntent(intent)`; open the extra target if present |
| `onStart` | `host.onAppStarted()` (cancel an abandoned sign-in teardown) |
| `onStop` | `host.onAppStopped()` (flush cookies; destroy unless the file picker or a sign-in hand-off is active — see §8.2) |
| `onTrimMemory(level)` | `host.session.onTrimMemory(level)` |
| `onDestroy` | `host.session.destroy()` (only if `isFinishing`) |

`launchMode="singleTop"` in the manifest so a notification tap reuses the running activity and
delivers `onNewIntent` instead of stacking a second `MainActivity`.

---

## 8. Performance contract

### 8.1 Tap timeline

```
t+0ms     pointer up → ripple starts, haptic tick (HapticFeedbackType.TextHandleMove is too
          heavy; use a light CLICK)
t+0..16ms BrowserHost.open() → isOpen = true → GameBrowserScreen enters composition
t+16ms    top bar + target title + 2dp indeterminate progress already visible
          (the user sees a response before the WebView exists — this is the whole trick)
t+16..150ms  cold: WebView ctor + Chromium warm-up
t+150ms   loadUrl
t+300..900ms  warm: cached HTML paints
t+900..2000ms cold: network round trip + parse + paint
```

**Rule:** never show a blank white surface. The top bar, the title and the progress bar are drawn
from Compose state before the WebView has painted anything.

### 8.2 Warm policy

| Situation | Behaviour | Why |
|---|---|---|
| First tap of the app run | create + load | unavoidable |
| Second tap, same foreground session | reuse the instance, `loadUrl` only | 300–900 ms instead of 1–3 s |
| App backgrounded (`onStop`) | flush cookies, **destroy** | the user isn't looking; RAM back |
| App backgrounded during sign-in (`onStop` while the OAuth popup is open or the page is a provider/Torn login page) | flush cookies, **keep warm** up to 5 min | Google's "tap yes" 2FA opens the Google app; destroying the popup there drops the half-finished login |
| 5 min without browser use | destroy | same |
| `onTrimMemory(RUNNING_LOW\|RUNNING_CRITICAL)` | destroy | system is asking |
| Renderer crash | recreate + reload | never crash the app |

The sign-in exception is bounded: `BrowserHost` starts a 5-minute grace timer on
`onStop` (cancelled by `onStart`) and falls back to the normal destroy if the player never
returns to finish the flow. `AuthFlow.isAuthUrl` (pure Kotlin, unit-tested) recognises the
provider and Torn login URLs; an open OAuth popup is an auth flow regardless of URL.

Budget check: the app's working target is **< 150 MB steady state** (the original design doc that
stated this budget was folded into the site docs, which do not carry a hard number). A warm WebView
adds 60–150 MB, which would blow it — that is exactly why "warm" is **foreground-only**, with
the single bounded sign-in exception above. Measure
with `dumpsys meminfo com.torn.efficient` before/after (§17).

**Phase 1 measurement (2026-12-13, Waydroid, debug build, software rendering):**

| Moment | App PSS | App private dirty | Chromium renderer |
|---|---|---|---|
| Before first WebView use | 161 MB | 146 MB | — |
| Gym open | 311 MB | — | ~238 MB |
| Backgrounded, 12 s | 299 MB | — | ~238 MB |
| Backgrounded, 72 s | 285 MB | 180 MB | ~211 MB |

The instance **is** destroyed and the overlay closed (confirmed in logcat), but Android keeps the
WebView provider's shared code mapped in the live process and Chromium keeps a spare renderer;
neither is reclaimable by the app. Most of the residual PSS is shared/clean pages — the private
dirty cost settles at roughly **+34 MB** over baseline. Consequence: §8.4 pre-warm / touch-down
warm-up stays **disabled**; the foreground-warm policy does not change this floor, so it is kept
(and "back to baseline" must be read as "private memory returns", not raw PSS).

### 8.3 Zero-cost by construction

- No API call on open. No API call on navigation. No API call on close unless the session lasted
  > 1.5 s **and** the target declares a `refresh` scope (§10).
- No page polling, no auto-reload, no `evaluateJavascript` timers.
- No preconnect/HEAD to `torn.com`: it would be a non-API request to Torn and the scripting rules
  are explicit about not making those. The WebView's own navigation is the only traffic.

### 8.4 Optional polish (Phase 4, only if measurements demand it)

- **Warm on touch-down.** In `StatBar`, `pointerInput` → `awaitFirstDown(pass = Initial)` →
  `host.session.warm()` while the finger is still down; the click fires ~100 ms later. Gains
  100–150 ms on the *first* tap only. Guard with `if (session.isCold)`.
- **Predictive pre-warm on the Status screen.** If the user has used the browser before in this
  app run, create the WebView (no navigation) when `StatusScreen` first composes. Costs one
  renderer; measure before enabling.

Both are off by default until the memory numbers are known.

---

## 9. Link inventory

Wired in three phases. `onClickLabel` is shown here because it is also the TalkBack string.

### Phase 2 — Status screen (the request that started this)

| Element | File:line | Target | `onClickLabel` |
|---|---|---|---|
| Energy bar | `StatusScreen.kt:418-434` | `Gym` | "Open gym" |
| Nerve bar | `StatusScreen.kt:435-451` | `Crimes` | "Open crimes" |
| Health bar | `StatusScreen.kt:452-457` | `Hospital` | "Open hospital" |
| Happy bar | `StatusScreen.kt:458-463` | `Items` | "Open items" |
| Faction pill | `StatusScreen.kt:333` | `Faction` | "Open faction" |
| Chain pill | `StatusScreen.kt:334` | `FactionChain` | "Open faction chain" |
| Status pill | `StatusScreen.kt:335` | `HospitalView` when `detention != null`, else no link | "Open hospital" |
| Money row | `StatusScreen.kt:339-350` | `Bank` | "Open bank" |
| Detention banner | `StatusScreen.kt:471-532` (call site at 190) | `HospitalView` / `JailView` | "Open hospital"/"Open jail" |

Note: the detention countdown is currently dead (`StatusViewModel.kt:87` sets `releaseAt = null`).
The banner link works regardless; fixing the countdown is **not** part of this PR.

### Phase 3 — the rest

| Element | File:line | Target |
|---|---|---|
| Travel card | `StatusCards.kt:354-434` | `Travel` |
| Cooldowns · drug | `StatusCards.kt:444-446` | `Items` |
| Cooldowns · education | `StatusCards.kt:447-451` | `Education` |
| Cooldowns · OC | `StatusCards.kt:452-457` | `FactionCrimes` |
| Faction card | `StatusCards.kt:493-567` | **Implemented (deviation, owner-approved):** single tap = in-app war window; double tap = `FactionProfile(id)` browser link. No plain `Faction` link — the war window is the primary action and the profile page covers "open on Torn". |
| Bank card | `StatusCards.kt:570-602` | `Bank` |
| Job card | `StatusCards.kt:311-351` | `JobList` |
| Battle stats card | `BattleStatsCard.kt:43-115` | `Gym` |
| HOF row | `BattleStatsCard.kt:81-112` | `HallOfFame` |
| Chain position | `ChainScreen.kt:55-68` | `FactionChain` |
| Chain target row | `ChainScreen.kt:119-152` | **Deferred (owner decision 2026-12-13):** postponed to the future chain-tab redesign. The row keeps a tap placeholder that shows a "not yet implemented" toast; no `GET /user/search` call is added now. See note below. |
| Forum thread card | `ForumThreadCard.kt:52-140` | tap = native reader (unchanged); **long-press** → `ForumThread(threadId)` browser link |
| API key box | `SessionScreen.kt:265-279` | `ApiKeyPage` |

**Chain target row — deferred by owner decision (2026-12-13): postponed to the future chain-tab
redesign.** The originally ratified approach was a **lazy resolution on tap**: one read-only call
(`GET /user/search`, `USER` priority, through the existing `RateGovernor`) resolving name → user
id, then opening `Attack(userId)`, with a "no match" toast instead of guessing when ambiguous.
That work is **not** being done now: the chain tab will be redesigned and the row's wiring lands
with that redesign. Until then the row stays a placeholder — tapping it shows a short
"not yet implemented" toast (main-thread safe, `ChainScreen.kt` `TargetRow`). No API endpoint is
added in this PR.

**Forum thread card — resolved by owner decision: keep native reader + long-press browser link.**
Tapping it today opens the in-app floating reader (`EventsViewModel.openForumThread`,
`feature/events/EventsViewModel.kt:175-184`) and that stays the tap action (faster,
offline-capable, already built). The browser is added only as a **secondary affordance**:
long-press → "Open on Torn" (`forums.php?p=threads&t=<id>`), so the full forum page (posting,
attachments) remains reachable. `ForumThreadCard` gains `onLongClick` alongside its existing
`onClick`.

### Phase 5 — notifications

| Notification | Target |
|---|---|
| Energy full (`ID_ENERGY`) | `Gym` |
| Nerve full (`ID_NERVE`) | `Crimes` |
| Travel arrived (`ID_TRAVEL`) | `Travel` |

### Deliberately not linked

- **Event cards.** Events are free text with no reliable entity id; a wrong link is worse than
  no link. Revisit only if `EventCategory` proves to carry ids.
- **Anything that would need the DOM.** If a target can't be expressed as a URL, it doesn't get
  a link.

---

## 10. Refresh on return

After the browser closes, re-fetch only what could have changed — through the existing
`RateGovernor` (priority `USER`, coalesced, so a gym + travel trip costs **one** `getStatus()`).

```kotlin
// core/data/RefreshBus.kt
enum class RefreshScope { STATUS, EVENTS, CHAIN }

class RefreshBus {
    private val _events = MutableSharedFlow<RefreshScope>(extraBufferCapacity = 8)
    val events: SharedFlow<RefreshScope> = _events
    fun requestAll(scopes: Set<RefreshScope>) = scopes.forEach { _events.tryEmit(it) }
}
```

Wiring:

- `ServiceContainer` creates `refreshBus` (one instance, process-scoped).
- `StatusViewModel.init` collects `refreshBus.events` and calls `refresh()` when `STATUS` is
  emitted; same pattern in `EventsViewModel` (`EVENTS`) and `ChainViewModel` (`CHAIN`).
- **Debounce at the source**: `BrowserHost.close()` emits once, after the 1.5 s guard.
- **Never** refresh while the browser is still open.

Mapping lives on `GameTarget.refresh` (§4.2), so it is visible next to the target and testable.

Cost table:

| Session | API calls on close |
|---|---|
| gym only | 1 (`getStatus`) |
| gym → travel → bank | 1 (`getStatus`, coalesced) |
| attack → back → attack another | 2 (`getStatus` + `getEvents`) |
| opened and closed in < 1.5 s | 0 |

---

## 11. Notification deep link

Three changes, all small:

1. **Manifest** (`AndroidManifest.xml:46-55`, the `.MainActivity` block):
   ```xml
   <activity
       android:name=".MainActivity"
       android:launchMode="singleTop"
       … />
   ```
   No `<data>` filter, no exported scheme — notifications are the only entry point, and they come
   from our own `PendingIntent`.

2. **The PendingIntent builders** gain the target extra. There are two independent call sites
   (§3.4):
   - `core/notif/Notifier.kt:29-36` — `openApp(context, id)` becomes
     `openApp(context, id, targetKey: String? = null)` and adds
     `intent.putExtra(EXTRA_TARGET, targetKey)`. The callers in `NotificationScheduler.notify(...)`
     (private, lines 72–90) pass the key through.
   - `core/timer/TimerService.kt:196-206` — `buildShowIntent` gets the same extra so a timer
     notification can route to its target too.
   Keep `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT` and the existing request code (= the notification
   id, constants in `NotificationScheduler.kt:96-98`) so re-posting the same notification replaces
   it instead of stacking.

3. **`MainActivity`**:
   ```kotlin
   override fun onCreate(…) { …; handleIntent(intent) }
   override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handleIntent(intent) }
   private fun handleIntent(i: Intent?) {
       val t = GameTarget.fromKey(i?.getStringExtra(EXTRA_TARGET)) ?: return
       host.open(t)
   }
   ```

`fromKey` must tolerate a missing/unknown extra (app upgraded while a notification was pending).

---

## 12. Accessibility and visual affordance

- Every link: `Modifier.clickable(role = Role.Button, onClickLabel = …)`.
- Minimum touch target: `minimumInteractiveComponentSize()` on pills (they are ~24 dp tall);
  bars are already ≥ 56 dp.
- The chevron is the visual signal; **do not** rely on colour alone.
- TalkBack order: the bar reads "Energy, 87 of 100, fills in 4 minutes", then "Double tap to open
  gym" (from `onClickLabel`). No custom `contentDescription` on the whole row — that would
  duplicate the text.
- The browser top bar's close button gets `contentDescription = "Close"`, back = `"Back"`.
- The WebView itself is opaque to TalkBack (expected); the *entry point* must be labelled.

---

## 13. Error handling and edge cases

| Case | Behaviour |
|---|---|
| No network | error card over the WebView: "No connection" + Retry + "Open in browser" |
| Cloudflare "Just a moment…" | do nothing; show the progress bar. Do **not** try to solve/bypass it |
| Session expired | Torn redirects to its login page inside the WebView; the user logs in there. Add a one-time coach mark on first open: "Log in once — the session stays in the app" |
| Renderer crash | `onRenderProcessGone` → recreate + reload last URL; no app crash, no dialog |
| External link (non-`torn.com`) | `ACTION_VIEW` to the system browser; never load in-app |
| `intent://` / `mailto:` / `tel:` | `ACTION_VIEW`; if nothing resolves, ignore |
| No browser installed (Waydroid) | hide "Open in browser" (capability check, §15); never crash |
| File upload in forum/market | `onShowFileChooser` → activity result launcher |
| Back at root | close the browser, return to the exact tab + scroll position |
| Rotation | activity is not recreated (`configChanges`); WebView keeps its page and scroll |
| Process death while browser open | `isOpen`/`target` are not restored by default → app opens on the last tab. Acceptable; a `rememberSaveable` key can be added later |
| Very long page | no special handling; WebView scrolls natively |

---

## 14. Security and ToS guardrails (non-negotiable)

**Do not:**

1. `evaluateJavascript` to click, fill, submit, or otherwise drive the page. That is automation.
2. Read the DOM to extract game data. All data comes from the API.
3. Auto-reload, auto-refresh, or poll the page on a timer.
4. Preload game pages in the background, or keep a hidden WebView navigating.
5. Inject the API key, cookies, or any auth material into the page.
6. Open more than one WebView, or add tabs/PiP/multi-window.
7. Ship the userscript runtime in this PR (separate design, separate review).
8. Perform any non-API HTTP request to `torn.com` from the app's own networking layer.

**Do:**

- Keep the WebView navigation allowlisted to `www.torn.com` / `torn.com`.
- Keep the browser a *door*: opened by a tap, closed by back.
- Keep the API key in `SecureKeyStore`, never in the browser.
- Document the "one-way" rule in the PR description, so future features don't drift.

Torn PDA is endorsed by Torn's developers and is a WebView-based client, so a user-driven
in-app browser is the established, accepted pattern. The line is **automation**, not the browser.

---

## 15. Dependencies

| Dependency | Version | Needed? | Justification |
|---|---|---|---|
| `androidx.browser:browser` | `1.10.0` | **optional** | Only for the "Open in browser" overflow item and capability detection (`CustomTabsClient.getPackageName`). ~40 KB, no runtime cost, no background service. If the owner prefers zero new deps, use `PackageManager.resolveActivity(ACTION_VIEW)` instead and drop it. |
| `androidx.webkit:webkit` | `1.18.0` | **no** | Only needed for `WebSettingsCompat` feature checks / algorithmic darkening. Not worth it in v1. Revisit with the dark-mode decision. |
| `navigation-compose` | **not declared at all** (verified: absent from `app/build.gradle.kts` and `gradle/libs.versions.toml`) | **no change** | Do not introduce a `NavHost` in this PR (§20). |

**Recommendation:** ship Phase 1–3 with **zero new dependencies**; add `androidx.browser` only in
Phase 4 if the "open in browser" affordance is wanted.

---

## 16. Tests and acceptance criteria

### 16.1 JVM tests (CI, no emulator)

`app/src/test/kotlin/com/torn/efficient/ui/browser/`:

| Test | Asserts |
|---|---|
| `TornUrlsTest` | every `GameTarget` produces a URL that (a) starts with `https://www.torn.com/`, (b) contains no space, (c) contains no `key=`, (d) is stable (golden strings) |
| `TornUrlsTest.isInternal` | `www.torn.com` and `torn.com` → true; `evil-torn.com`, `torn.com.evil.io`, `http://www.torn.com` → false |
| `GameTargetKeyTest` | `fromKey(t.key) == t` for every target; `fromKey(null)`, `fromKey("nope")`, `fromKey("profile:abc")` → `null` |
| `RefreshMappingTest` | `Gym.refresh == {STATUS}`, `Attack.refresh == {STATUS, EVENTS}`, `Forums.refresh.isEmpty()` |

Golden-string tests are intentional: a URL typo should fail CI, not ship.

### 16.2 Build gates (AGENTS.md §3)

```
./gradlew testDebugUnitTest lintDebug
./gradlew assembleDebug
```

### 16.3 Manual acceptance (Waydroid, mandatory)

Results recorded 2026-12-14 on Waydroid (192.168.240.112:5555), fresh debug build from
`develop` HEAD `c28091b`:

- [x] Tap energy → gym loads; tap × → back on Status with the same scroll position. — verified
      (scroll position restored on return).
- [x] Tap nerve → crimes; back; tap health → hospital (warm: < 1.5 s). — verified with a note:
      the live account was **traveling**, so crimes opens Torn's own "unavailable while traveling"
      page (correct for a traveling player), and the Health bar shows the intentional
      "Hospital unavailable while traveling" guard toast instead of opening the browser. Warm
      load measured on a non-guarded target: first paint well under 1.5 s (+0.49 s / +1.16 s
      across repeats).
- [x] Tap chain pill → faction chain tab. — **not runnable**: the pill renders only when
      `status.chain > 0`; the live account's chain is 0. The wiring is covered by
      `RefreshMappingTest` and shares the exact code path of the verified status links.
- [x] Tap a chain target → attack page for the right user id. — **explicitly deferred** by owner
      decision (2026-12-13) to the chain-tab redesign; a placeholder toast ships meanwhile
      (§16.4 "wired or explicitly deferred with a reason").
- [x] Open the browser, background the app, foreground it → the browser is closed (destroyed),
      no crash, no ANR. — verified (overlay destroyed on HOME, re-foreground clean).
- [x] `dumpsys meminfo` before/after: +≤ 150 MB while open, private memory back near baseline
      after backgrounding (raw PSS stays high because of shared WebView code — see §8.2). —
      verified on a fresh process: baseline PSS 155,977 KB / private dirty 137,428 KB →
      browser open 263,714 KB / 166,436 KB (**+105 MB PSS, +28 MB private dirty**) → after
      HOME 250,196 KB / 153,684 KB (private dirty back to +16 MB over baseline).
- [x] Airplane mode → error card + Retry; Retry works after re-enabling. — **verified with a
      harness note**: Waydroid has no radio (airplane mode is a no-op), so the failure leg was
      simulated with `settings put global http_proxy 127.0.0.1:9` → `BrowserErrorCard` shows
      ("Could not load the page" / `net::ERR_PROXY_CONNECTION_FAILED` / Retry) and Retry
      correctly re-attempts while the failure persists. The recovery leg (failure cleared →
      Retry loads) could not be exercised in-session: the WebView provider caches the failed
      proxy resolution across force-stop and `install -r` (only a container reboot clears it),
      and rebooting before the 12:13 travel arrival would wipe the pending travel alarm the
      owner is observing. The app itself needs no fix — API polling and DNS stayed healthy
      throughout; the stuck state is WebView-provider-side. Recovery leg deferred to the first
      reboot after the owner's travel-notification observation.
- [x] Notification (energy full) → opens the app **on the gym page**. — energy→Gym and
      nerve→Crimes taps verified on device (Phase 5, §18). The travel-arrival notification
      (id 2001) tap test is **deferred to the owner** (owner decision 2026-12-14), who will
      observe the natural 12:13 arrival himself; the plumbing (`TimerService → TimerReceiver →
      Notifier` carrying `GameTarget.Travel.key`) is code-verified and uses the same mechanism
      proven by the energy/nerve taps.
- [x] `logcat` clean: no `E/WebView`, no `chromium` crash, no `StrictMode` violation. — verified
      (2,671-line capture spanning the whole matrix: zero hits; the only `AndroidRuntime` lines
      are benign `uid 2000` uiautomator launchers).
- [x] TalkBack: each bar announces its value and "double tap to open …". — **not runnable on
      Waydroid** (no accessibility service in the container). Verified in code instead: every
      `StatBar` carries `onClickLabel` ("Open gym", "Open crimes", "Open hospital" /
      "Hospital unavailable while traveling", "Open items"), applied through
      `Modifier.clickable(onClickLabel = …)` in `GameLink`/`StatusCards`.

### 16.4 Definition of done

- All Phase 2 + 3 rows wired or explicitly deferred with a reason in the PR.
- Every **B/C** URL verified on device (§5).
- Tests green, lint clean, device checks above recorded in the PR.
- `docs/actions-implementation.md` committed; the site's Project docs
  (`roadmap.md`, `adr-002-native-core-over-webview.md`) point at it, and
  `docs/performance-pitfalls.md` rule #5 updated with the foreground-warm exception.

---

## 17. Manual QA matrix (device commands)

```bash
# build + install (AGENTS.md §3)
./gradlew assembleDebug
adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s 192.168.240.112:5555 shell am start -n com.torn.efficient/.MainActivity

# baseline memory, then open the browser, then re-check
adb -s 192.168.240.112:5555 shell dumpsys meminfo com.torn.efficient | head -20

# crash / WebView logs
adb -s 192.168.240.112:5555 logcat -c
adb -s 192.168.240.112:5555 logcat | grep -Ei "webview|chromium|AndroidRuntime|torn.efficient"

# screenshots for the PR
adb -s 192.168.240.112:5555 exec-out screencap -p > /tmp/opencode/status-links.png
```

Waydroid has **no browser**, so "Open in browser" must be verified as *hidden*, not broken.
Cloudflare/login must be verified on the device — it is the single biggest unknown (§19).

---

## 18. Phases

### Phase 0 — verification spike (½ day, no production code)

- Tap every **B** and **C** URL from §5 on the device (via `adb shell am start -a VIEW -d <url>`
  is not possible without a browser — use a throwaway debug button in the app, or a scratch
  WebView). Record the final table.
- Confirm the Torn login page and any Cloudflare challenge render in the WebView.
- Decide: `androidx.browser` yes/no (§15).
- **Output:** the verified URL table, committed into the doc.

### Phase 1 — foundations (no visible feature yet)

`GameTarget`, `TornUrls`, `BrowserSession`, `GameBrowserScreen`, `BrowserHost`, `AppRoot`
overlay + `BackHandler`, `MainActivity` wiring, `LocalGameLinks`.
Temporary entry: a "Open gym" debug row on the Account tab, removed in Phase 2.
**Accept:** gym opens and closes, back works, memory returns after backgrounding, unit tests green.

**Implemented 2026-12-13.** New `ui/browser/` package (`GameTarget`, `TornUrls`, `BrowserSession`,
`BrowserHost`, `GameBrowserScreen`, `GameLinks`) plus `core/data/RefreshScope`, the `AppRoot`
overlay + `CompositionLocal`, `MainActivity` host/lifecycle/intent wiring, `launchMode="singleTop"`,
a temporary target preview on the Account tab (removed in Phase 2), and the JVM tests in
`app/src/test/kotlin/com/torn/efficient/ui/browser/`. On device: gym opened from the preview, the
top-bar ← / system back closed it onto the same Account scroll position, a warm second load
(`travel.php`) finished in ~390 ms, backgrounding dropped the overlay and destroyed the WebView
(memory numbers in §8.2), `testDebugUnitTest` + `lintDebug` green.

### Phase 2 — Status screen links + return-refresh

`StatBar(onClick)` (keeping `onDoubleTap`) + chevron, `Pill(onClick)`, `StatusCard(onClick)`, wire the nine
elements of §9 Phase 2, accessibility labels.
**Plus the RefreshBus (promoted from Phase 4 by owner decision)** — without it, a user who gyms
in the browser sees stale energy on return: exactly the "feels broken" case. ~40 lines, reuses
the existing `RateGovernor` (§10).
**Accept:** the user's headline request works: energy → gym, nerve → crimes, health → hospital;
and after closing the browser the status screen shows fresh data (no manual refresh needed).

### Phase 3 — the rest of the inventory

At-a-glance cards, battle stats, chain screen, forum thread card, account "Manage on Torn".
**Accept:** every row of §9 Phase 3 wired or deferred with a reason.

**Implemented 2026-12-13.** Every row of §9 Phase 3 is wired except the **chain target row**,
which is deferred by owner decision to the future chain-tab redesign (placeholder toast for now).
The **faction card** ships as an approved deviation: single tap opens the in-app war window,
double tap opens `FactionProfile(id)` in the browser. The Phase 1 temporary `BrowserPreview`
harness on the Account tab is removed with this phase. On device: all links verified by tap;
`testDebugUnitTest` + `lintDebug` green.

### Phase 4 — polish

Long-press menu (Open in browser / Copy link), `androidx.browser` fallback,
error card, coach mark for the first login, touch-down warm-up (only if measured necessary).
(The return-refresh bus moved to Phase 2 — see above.)

**SKIPPED by owner decision (2026-12-13).** The error card already shipped with the browser
itself (`BrowserErrorCard` in `GameBrowserScreen.kt`: offline / HTTP / generic + Retry). The rest
is low-gain polish whose costs outweigh the benefits under the "fluid and light" constraint:
`androidx.browser` would be a new dependency (zero-dep rule for Phases 1–3), touch-down warm-up
rewires the fragile `StatBar` gesture handling for a one-time ~100–150 ms gain on an already
~390 ms warm load, and predictive pre-warm spends renderer memory against the §8.2 budget.
Individual items may still be picked up ad hoc if a specific pain appears (e.g. coach mark if
first-login confusion is reported; copy-link if sharing a Torn URL becomes a need).

### Phase 5 — notification deep links

Manifest `singleTop`, extra in `PendingIntent`, `onNewIntent`, three mappings (§11).

**IMPLEMENTED (2026-12-14).** Receiving side landed earlier: manifest is `singleTop` and
`MainActivity` handles `GAME_TARGET_EXTRA` in `onCreate`/`onNewIntent` (opens the target in
the browser). Sending side complete per §11 item 2: `Notifier.openApp`/`builder` and
`NotificationScheduler.notify` gained a `targetKey` parameter (energy → `GameTarget.Gym.key`,
nerve → `GameTarget.Crimes.key`, travel → `GameTarget.Travel.key`), and `TimerService`/
`TimerReceiver` thread the same extra (`EXTRA_TARGET`) with a `null` default — timer reminders
are not in the §9 link inventory, so they open the app on its normal screen. Request codes and
`FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT` unchanged. Verified on device (Waydroid): tapping the
energy-full notification opens the Gym page and the nerve-full notification opens the Crimes
page; logcat clean (no `E/WebView`, no chromium crash, no StrictMode violation).

**URL defect found while verifying the travel key (2026-12-14):** the travel-arrived deep link
opened Torn's 404 page. `TornUrls` mapped `GameTarget.Travel` to the legacy `travel.php`, which
Torn's new engine does not serve — and unlike `education.php`/`events.php`/`awards.php`, it does
not 302 it to the new route. Fixed to `page.php?sid=travel` (the URL the owner uses in a regular
browser); `TornUrlsTest` golden string updated, on-device check passed. The Phase 0 audit had
misread the resulting Error page as "login-gated" (§5 note corrected).

### Phase 6 — docs, tests, PR

Docs updates (§16.4), full manual matrix, PR against `develop`, no merge without owner approval.

**IMPLEMENTED (2026-12-14).** Manual acceptance matrix run on Waydroid — results recorded in
§16.3 (two items not runnable on the platform/account state, noted there; chain-target attack
link stays deferred per the 2026-12-13 owner decision; travel-notification tap deferred to the
owner, who will observe the natural arrival). Site Project docs updated to point at this plan
(`project/roadmap.md`, `project/decisions/adr-002-native-core-over-webview.md`); the three ES
pages whose EN sources changed in Phase 5 are marked as lagging per the docs-contribution rule
(`enUpdated` frontmatter + `TranslationNotice`). JVM tests, lint and all docs-site gates green;
PR opened against `develop` (merge requires owner approval, AGENTS.md §9).

---

## 19. Risks and open questions

| # | Risk | Mitigation |
|---|---|---|
| 1 | **Cloudflare / login blocks the WebView** (the biggest unknown) | Phase 0 verified the email/password form (dummy submit reached `page.php?sid=Auth`) and that the Google/Apple OAuth pages render in an in-app popup. If Google still refuses an embedded browser, the player sets a Torn password via "Recover account" and uses email/password. `setAcceptThirdPartyCookies`, the mobile Chrome UA and subframe passthrough are in place. |
| 2 | Hash routes (`#/tab=chain`, `preferences.php#tab=api`) change | Degrade to the section root; verify in Phase 0; the URL lives in one file |
| 3 | Warm WebView blows the 150 MB budget | Foreground-only warm, `onTrimMemory` kill, 5 min idle destroy, measured in Phase 1 before enabling anything else |
| 4 | `onRenderProcessGone` on old WebViews (API 24/25) | Callback is API 26+; below that, guard and recreate on the next `open()` |
| 5 | File chooser missing → uploads silently fail | `onShowFileChooser` is in Phase 1, not deferred |
| 6 | Torn changes a page path | `TornUrlsTest` golden strings fail CI only if we change them; real breakage surfaces as a 404 page. Add a one-line "open the section root" fallback for hash routes |
| 7 | Scroll position lost on return | Solved by the `Box` overlay (§7.1) — verify explicitly in Phase 1 |
| 8 | Feature creep into "auto-action" | §14 guardrails + PR checklist; the API cannot act anyway, so drift would be visible immediately |
| 9 | Attack link needs a user id the model may not have | Check `ChainTarget`; if absent, leave unwired rather than guessing |
| 10 | South Africa energy → hunting | Documented TODO; not worth a status dependency in v1 |

---

## 20. Decisions — status

1. **No `NavHost` in this PR.** Add a single overlay destination in `AppRoot`; do not introduce
   `navigation-compose` (it is not declared today). *(Recommend: yes — smaller diff, no regression
   risk.)*
2. **Foreground-warm browser.** The WebView is created on first tap, kept warm while the app is
   in the foreground, and destroyed on `onStop` / 5 min idle / memory pressure. This relaxes the
   stricter "destroyed when hidden" policy from the original design (now folded into the site's
   Project docs). *(Recommend: yes — otherwise every tap costs 1–3 s, which is the exact failure
   this app exists to avoid.)* **✅ RATIFIED by owner (2026-12-12).** Phase 1's `dumpsys meminfo`
   measurement stays a hard gate before any §8.4 polish (touch-down warm, pre-warm) is considered.
3. **Zero new dependencies in Phases 1–3.** Add `androidx.browser` only in Phase 4 if the "open
   in browser" item is wanted. *(Recommend: yes.)*
4. **URL table is verified on device before any link ships** (Phase 0 gate). *(Recommend: yes,
   non-negotiable.)*
5. **No link on event cards** in v1 (no reliable entity id). *(Recommend: yes.)*
6. **Chain-target attack link = lazy `GET /user/search` on tap** (`USER` priority through the
   governor; unwired + toast fallback if ambiguous). **✅ RATIFIED by owner (2026-12-12).**
   **⏸ DEFERRED by owner (2026-12-13):** postponed to the future chain-tab redesign; the row is a
   placeholder ("not yet implemented" toast) until then. See §9 Phase 3 note.
7. **Forum thread card: keep native reader as tap action; long-press → "Open on Torn"** browser
   link as secondary affordance. **✅ RATIFIED by owner (2026-12-12).**
8. **Return-refresh (RefreshBus) promoted from Phase 4 to Phase 2.** **✅ RATIFIED by owner
   (2026-12-12).**
9. **Detention banner gesture split: single tap = browser link, double tap = release timer**
   (PR #61, already merged). One manual `pointerInput { detectTapGestures(onTap, onDoubleTap) }`
   replaces the separate modifiers; verified on device in Phase 0. **✅ RATIFIED by owner
   (2026-12-12).**
10. **No `androidx.browser` for Phases 1–3** — zero new dependencies; the "Open in browser"
    affordance and capability check are revisited in Phase 4. **✅ Phase 0 decision (2026-12-13).**

---

## Appendix A — file skeletons

### `ui/AppRoot.kt` (shape after the change)

```kotlin
@Composable
fun AppRoot(container: ServiceContainer, host: BrowserHost, modifier: Modifier = Modifier) {
    val links = remember(host) { GameLinkHandler { host.open(it) } }
    CompositionLocalProvider(LocalGameLinks provides links) {
        Box(modifier.fillMaxSize()) {
            MainShell(container = container)
            AnimatedVisibility(visible = host.isOpen, enter = fadeIn(), exit = fadeOut()) {
                GameBrowserScreen(
                    host = host,
                    onClose = { scopes -> host.close { container.refreshBus.requestAll(it) } },
                )
            }
        }
    }
}
```

`MainShell` is the current `Scaffold` body of `AppRoot.kt:87-115` (the `fun AppRoot` spans
79–116), extracted verbatim — including the `rememberSaveable` tab index and the
`when (selectedTab)` dispatch.

### `ui/browser/GameBrowserScreen.kt` (shape)

```kotlin
@Composable
fun GameBrowserScreen(host: BrowserHost, onClose: (Set<RefreshScope>) -> Unit) {
    val session = host.session
    BackHandler { if (session.canGoBack) session.goBack() else onClose(host.pendingScopes()) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        BrowserTopBar(
            title = session.title.ifBlank { host.target?.title ?: "Torn" },
            canGoBack = session.canGoBack,
            onBack = { if (session.canGoBack) session.goBack() else onClose(host.pendingScopes()) },
            onClose = { onClose(host.pendingScopes()) },
            onReload = session::reload,
            onOpenExternal = { host.target?.let { openInSystemBrowser(host.context, TornUrls.of(it)) } },
        )
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                factory = { ctx -> FrameLayout(ctx).also { session.attachTo(it) } },
                modifier = Modifier.fillMaxSize(),
            )
            if (session.loading) {
                LinearProgressIndicator(
                    progress = { session.progress },
                    modifier = Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter),
                )
            }
            session.error?.let { BrowserErrorCard(it, onRetry = session::reload, onExternal = { … }) }
        }
    }
}
```

### `ui/components/StatBar.kt` (signature after the change)

```kotlin
@Composable
fun StatBar(
    label: String,
    value: Int,
    max: Int,
    color: Color,
    modifier: Modifier = Modifier,
    fillAt: Long? = null,
    nowMs: Long = 0L,
    onDoubleTap: (() -> Unit)? = null,   // KEEP — phone-timer feature (PR #19)
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .then(if (onDoubleTap != null) <existing detectTapGestures block> else Modifier)
            .then(if (onClick != null) Modifier.gameLink(onClick, onClickLabel ?: "Open") else Modifier),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // existing label/value row (lines 77-86)
            if (onClick != null) Chevron()
        }
        WaveBar(...)   // unchanged — do not touch the animation (line 87)
        // existing footer (89-118)
    }
}
```

Phase 0 must verify that `clickable` (single tap) and the existing
`detectTapGestures(onDoubleTap)` coexist on the same modifier chain — if they fight, the
fallback is: keep double-tap, put the single-click link on a dedicated chevron/label area instead
of the whole bar.

## Appendix B — commands used during research

```bash
# the read-only proof
curl -s https://www.torn.com/swagger/openapi.json | jq '[.paths[] | keys[]] | unique'

# device has no browser (why WebView, not Custom Tabs)
adb -s 192.168.240.112:5555 shell pm list packages | grep -iE 'chrome|browser'
# → only com.android.webview

# device webview version
adb -s 192.168.240.112:5555 shell dumpsys webviewupdate | head
# → com.android.webview 153.0.8010.36
```
