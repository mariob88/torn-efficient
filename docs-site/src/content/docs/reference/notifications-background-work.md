---
title: 'Notifications & background work'
description: 'The WorkManager refresh cadence, the two notification channels, transition-only alerts, and how double-tap timers become system clock timers (with exact alarms as the fallback).'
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

| Alert | Prefs key | Notification id | Fires when |
|-------|-----------|-----------------|------------|
| Energy full | `energy_full` | 1001 | The energy bar goes from not-full to full. |
| Nerve full | `nerve_full` | 1002 | The nerve bar goes from not-full to full. |
| Travel started/arrived | `travel_last` | 2001 | The travel state changes (last timestamp recorded). |

Two channels only, created once at startup (`NotificationChannels.kt`): `status` (amber, `IMPORTANCE_DEFAULT`) and `travel` (crimson, `IMPORTANCE_HIGH`). Colors match the app palette so the two are distinguishable at a glance.

### Lock-screen privacy (SEC-08)

Every notification is built by the shared `Notifier.builder()` with **private visibility** plus a generic public version: on a non-secure lock screen the user sees only "Torn alert — Unlock to view", never energy values or travel destinations. Both versions open `MainActivity`.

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
- [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/)
