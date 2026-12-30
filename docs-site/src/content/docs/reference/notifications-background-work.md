---
title: 'Notifications & background work'
description: 'The WorkManager refresh cadence, the notification channels, transition-only alerts, the chain watcher foreground service, the notification deep-link contract, and how double-tap timers become system clock timers (with exact alarms as the fallback).'
sidebar:
  label: 'Notifications & background work'
  order: 3
---

Background activity is deliberately minimal: **one periodic WorkManager safety net, one-shot immediate refreshes, transition-only local notifications, and deadline-driven system clock timers** for countdowns (with a one-shot exact alarm as the fallback on devices that have no clock app). There are no polling loops (performance rule #3) — everything below is either event-driven or a single scheduled wake. The one deliberate exception is the **chain watcher**: a bounded, user-started poll loop that runs only while the user is watching a faction chain, and idles down when the chain ends.

## Background refresh (`core/notif/RefreshScheduler.kt`)

| Work | Type | Cadence / policy |
|------|------|------------------|
| `torn_periodic_refresh` | Periodic, unique | Every **15 minutes** (WorkManager's minimum), `KEEP` — the idle safety net. |
| `torn_refresh_now` | One-shot, unique | Enqueued on demand (after key save, app open), `REPLACE`. |

`RefreshWorker` does nothing when no API key is configured; otherwise it refreshes the status snapshot, evaluates notification transitions, refreshes events, updates the unseen-event count for the Social tab's red-dot badge, and — only while at least one stock price alert is enabled — evaluates those alerts against one `torn/stocks` call at `BACKGROUND` priority — all through the [rate governor](/torn-efficient/reference/api-client/). `cancel()` (used by the data purger) clears both pieces of work.

This cadence is a ratified decision: see [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/).

## Local notifications (`core/notif/NotificationScheduler.kt`)

Notifications fire on **transitions**, not on every refresh — the last-seen state is kept in the `torn_notif` prefs file:

| Alert | Prefs key | Notification id | Fires when | Tap opens |
|-------|-----------|-----------------|------------|-----------|
| Energy full | `energy_full` | 1001 | The energy bar goes from not-full to full. | Gym |
| Nerve full | `nerve_full` | 1002 | The nerve bar goes from not-full to full. | Crimes |
| Travel started/arrived | `travel_last` | 2001 | The travel state changes (last timestamp recorded). | Travel |

Two channels for game-state alerts, created once at startup (`NotificationChannels.kt`): `status` (amber, `IMPORTANCE_DEFAULT`) and `travel` (crimson, `IMPORTANCE_HIGH`). Two more serve the chain watcher: `chain_watch` (teal, low priority — the ongoing service notification) and `chain_alerts_v1` (purple, default — threshold alerts). A fifth, `stock_alerts` (green, default), serves the local stock price-target alerts. Colors match the app palette so the channels are distinguishable at a glance.

### Stock price alerts (`core/data/StockAlertEvaluator.kt`)

Stock alerts are **transition-only**, like the status alerts: the evaluator is a pure function — a notification fires only on the false → true crossing of the threshold, never while the condition stays true, and the alert re-arms automatically when the price crosses back. Creating, editing or re-enabling an alert seeds its crossed-state with the current price so an already-met threshold does not fire immediately. Evaluation runs on foreground Market-tab refreshes and piggybacks on the 15-minute worker (one `torn/stocks` call, only when alerts are enabled) — no polling loop. Tapping a stock alert deep-links into the stock's detail screen via the internal `APP_TARGET` contract below.

### Lock-screen privacy (SEC-08)

Every notification is built by the shared `Notifier.builder()` with **private visibility** plus a generic public version: on a non-secure lock screen the user sees only "Torn alert — Unlock to view", never energy values or travel destinations. Both versions open `MainActivity`.

## Chain watcher (`core/notif/ChainWatchService.kt`)

The chain watcher is the one deliberate poll loop in the app: a bounded, user-started loop that runs only while the user watches a faction chain, and idles down when the chain ends.

- **Lifecycle.** Started/stopped from the Chain tab (`ACTION_START` / `ACTION_STOP` intents carrying `faction_id` / `interval_ms` extras). Type `dataSync` (`FOREGROUND_SERVICE_DATA_SYNC` on API 34+), `START_STICKY` — if the system kills and restarts it, it restores the watch from the persisted `chain_state` and resumes.
- **Cadence.** 15s by default (10s / 30s selectable); drops to a 30s idle cadence while the faction has no chain; on `RateLimitException` it backs off 15s → 30s → 60s and surfaces a rate-limit note in the UI. The chain poll is the only request that cache-bypasses (it always sends `timestamp`, per performance rule #4).
- **Notifications.** The ongoing service notification (channel `chain_watch`, teal) carries a **Stop** action and mirrors the countdown. Threshold alerts (channel `chain_alerts_v1`, purple) fire at 1:30 / 1:00 / 0:30 remaining and on chain end (completed vs dropped), each confirmed with an extra poll before firing; the fired set lives in prefs so an app restart mid-chain cannot double-alert. The next threshold is also armed as an exact alarm (`SCHEDULE_EXACT_ALARM`, via `ChainAlarmReceiver`) so the confirm poll fires on time in Doze; without the grant it degrades to the watcher's in-process wake. Removing the API key stops the watcher service before wiping local data.
- **State.** Watch faction, poll interval, fired thresholds, and last chain id are all persisted; the service is the only writer of the `chain_state` snapshot columns (see [Data & storage](/torn-efficient/reference/data-storage/)).

The watcher loop logic itself is pure and unit-tested (`ChainWatcher`, `ChainAlertStateMachine` + their tests in `app/src/test/kotlin/com/torn/efficient/core/data/`); the service is only Android glue around it.


## Notification deep links (target-key contract)

The three game-state alerts are deep links: tapping one opens `MainActivity` directly on the matching Torn page in the [in-app browser](/torn-efficient/user-guide/at-a-glance-cards/). The contract has one source of truth on each side:

| Side | Owner | Contract |
|------|-------|----------|
| Sending | `core/notif/Notifier.kt`, `core/timer/TimerReceiver.kt` | The notification's `PendingIntent` carries the target as the `GAME_TARGET_EXTRA` string extra (`com.torn.efficient.extra.GAME_TARGET`). |
| Receiving | `MainActivity` (`launchMode="singleTop"`) | `handleIntent`/`onNewIntent` read the extra, `GameTarget.fromKey` maps it, and the browser host opens the target. |

- **Keys are single-sourced.** The senders import `GAME_TARGET_EXTRA` and the `GameTarget.key` values (`gym`, `crimes`, `travel`) directly from `ui/browser/GameTarget.kt` — a deliberate, string-only exception to the downward dependency rule (see [Architecture → Overview](/torn-efficient/architecture/overview/)), so key drift between sender and receiver is impossible.
- **A second, internal contract.** Stock price alerts deep-link to an *in-app* destination, not a Torn page: the sender (`StockAlertNotifier`) carries `ui/AppTarget.kt`'s `APP_TARGET_EXTRA` (`com.torn.efficient.extra.APP_TARGET`, e.g. `stock:1`), and `MainActivity` parses it with the same total-parsing rule — an unknown or stale value maps to `null` and the app opens on its normal screen. `AppTarget.fromKey` lives in pure Kotlin precisely so the parse is total and unit-tested.
- **`fromKey` is total.** A missing, unknown, or stale key (e.g. a notification posted by an older app version whose extra outlives the upgrade) maps to no target: the app opens on its normal screen. A stale extra can never crash the app.
- **Request codes stay the notification id** (1001/1002/2001) with `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`, so re-posting the same alert replaces it instead of stacking.
- **Timer reminders pass no key yet** — they are not in the link inventory, so they open the app on its normal screen. The plumbing (`TimerReceiver.EXTRA_TARGET` → `Notifier.builder`) already accepts a key for when one is wanted.

## Timers (`core/timer/TimerService.kt`)

For time-critical countdowns the user has explicitly armed (double-tapping a bar, a cooldown row, travel arrival), `TimerService` asks the **system clock app** to create a real timer (`AlarmClock.ACTION_SET_TIMER` with the label and length, `EXTRA_SKIP_UI` so nothing opens). The timer shows up in Clock → Timer and rings on its own; it needs neither `POST_NOTIFICATIONS` nor an exact-alarm grant.

- **Primary path — clock app.** Resolved through `PackageManager` (the `<queries>` entries for `SET_TIMER`/`DISMISS_TIMER` make that possible on API 30+). The app also declares the legacy `com.android.alarm.permission.SET_ALARM` (`normal`), which AOSP/LineageOS DeskClock requires on its `HandleApiCalls` activity.
- **Fallback — exact alarm.** When no clock app resolves (or it rejects the intent), `setAlarmClock` arms a one-shot `AlarmManager` alarm and `TimerReceiver` posts the notification when it fires. This path needs `SCHEDULE_EXACT_ALARM`; the app checks availability and offers the settings deep-link when it is not granted.
- **One-shot, never repeating.** Nothing loops in either path.
- **Cancellation is best effort.** The public API cannot enumerate third-party timers, so `ACTION_DISMISS_TIMER` (label only, no URI) only clears already-expired timers on AOSP DeskClock. Timers armed in the Clock app may therefore survive *Remove key & local data*.

## Gating summary

| Mechanism | Gated by |
|-----------|----------|
| Periodic refresh | API key present (worker no-ops without one). |
| Local notifications | `POST_NOTIFICATIONS` permission (Android 13+) + transition actually occurring. |
| Stock price alerts | `POST_NOTIFICATIONS` (requested once, on first alert creation) + an enabled alert whose threshold crosses on a refresh. |
| Clock-app timers | A clock app that resolves `AlarmClock.ACTION_SET_TIMER` (AOSP/LineageOS DeskClock and most OEM clocks). |
| Exact-alarm fallback | No clock app handled the timer + `SCHEDULE_EXACT_ALARM` permission on Android 12+. |
| Chain watcher | User starts it from the Chain tab (needs an API key + faction membership); threshold alerts additionally need `POST_NOTIFICATIONS`. |

---

**Related**
- [Architecture → Threading](/torn-efficient/architecture/threading/)
- [Reference → Data & storage](/torn-efficient/reference/data-storage/)
- [User guide → Notifications](/torn-efficient/user-guide/notifications/)
- [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/)
