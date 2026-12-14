---
title: 'Notifications & background work'
description: 'The WorkManager refresh cadence, the two notification channels, transition-only alerts, the notification deep-link contract, and how double-tap timers become system clock timers (with exact alarms as the fallback).'
sidebar:
  label: 'Notifications & background work'
  order: 3
---

Background activity is deliberately minimal: **one periodic WorkManager safety net, one-shot immediate refreshes, transition-only local notifications, and deadline-driven system clock timers** for countdowns (with a one-shot exact alarm as the fallback on devices that have no clock app). There are no polling loops (performance rule #3) — everything below is either event-driven or a single scheduled wake.

## Background refresh (`core/notif/RefreshScheduler.kt`)

| Work | Type | Cadence / policy |
|------|------|------------------|
| `torn_periodic_refresh` | Periodic, unique | Every **15 minutes** (WorkManager's minimum), `KEEP` — the idle safety net. |
| `torn_refresh_now` | One-shot, unique | Enqueued on demand (after key save, app open), `REPLACE`. |

`RefreshWorker` does nothing when no API key is configured; otherwise it refreshes the status snapshot, evaluates notification transitions, and refreshes events — all through the [rate governor](/torn-efficient/reference/api-client/) at `BACKGROUND` priority. `cancel()` (used by the data purger) clears both pieces of work.

This cadence is a ratified decision: see [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/).

## Local notifications (`core/notif/NotificationScheduler.kt`)

Notifications fire on **transitions**, not on every refresh — the last-seen state is kept in the `torn_notif` prefs file:

| Alert | Prefs key | Notification id | Fires when | Tap opens |
|-------|-----------|-----------------|------------|-----------|
| Energy full | `energy_full` | 1001 | The energy bar goes from not-full to full. | Gym |
| Nerve full | `nerve_full` | 1002 | The nerve bar goes from not-full to full. | Crimes |
| Travel started/arrived | `travel_last` | 2001 | The travel state changes (last timestamp recorded). | Travel |

Two channels only, created once at startup (`NotificationChannels.kt`): `status` (amber, `IMPORTANCE_DEFAULT`) and `travel` (crimson, `IMPORTANCE_HIGH`). Colors match the app palette so the two are distinguishable at a glance.

### Lock-screen privacy (SEC-08)

Every notification is built by the shared `Notifier.builder()` with **private visibility** plus a generic public version: on a non-secure lock screen the user sees only "Torn alert — Unlock to view", never energy values or travel destinations. Both versions open `MainActivity`.

## Notification deep links (target-key contract)

The three game-state alerts are deep links: tapping one opens `MainActivity` directly on the matching Torn page in the [in-app browser](/torn-efficient/user-guide/at-a-glance-cards/). The contract has one source of truth on each side:

| Side | Owner | Contract |
|------|-------|----------|
| Sending | `core/notif/Notifier.kt`, `core/timer/TimerReceiver.kt` | The notification's `PendingIntent` carries the target as the `GAME_TARGET_EXTRA` string extra (`com.torn.efficient.extra.GAME_TARGET`). |
| Receiving | `MainActivity` (`launchMode="singleTop"`) | `handleIntent`/`onNewIntent` read the extra, `GameTarget.fromKey` maps it, and the browser host opens the target. |

- **Keys are single-sourced.** The senders import `GAME_TARGET_EXTRA` and the `GameTarget.key` values (`gym`, `crimes`, `travel`) directly from `ui/browser/GameTarget.kt` — a deliberate, string-only exception to the downward dependency rule (see [Architecture → Overview](/torn-efficient/architecture/overview/)), so key drift between sender and receiver is impossible.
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
| Clock-app timers | A clock app that resolves `AlarmClock.ACTION_SET_TIMER` (AOSP/LineageOS DeskClock and most OEM clocks). |
| Exact-alarm fallback | No clock app handled the timer + `SCHEDULE_EXACT_ALARM` permission on Android 12+. |

---

**Related**
- [Architecture → Threading](/torn-efficient/architecture/threading/)
- [Reference → Data & storage](/torn-efficient/reference/data-storage/)
- [User guide → Notifications](/torn-efficient/user-guide/notifications/)
- [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/)
