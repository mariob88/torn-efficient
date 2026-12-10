---
title: 'Notifications & background work'
description: 'The WorkManager refresh cadence, the two notification channels, transition-only alerts, and one-shot exact-alarm timers.'
sidebar:
  label: 'Notifications & background work'
  order: 3
---

Background activity is deliberately minimal: **one periodic WorkManager safety net, one-shot immediate refreshes, transition-only local notifications, and one-shot exact alarms** for countdowns. There are no polling loops (performance rule #3) — everything below is either event-driven or a single scheduled wake.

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

## Exact-alarm timers (`core/timer/TimerService.kt`)

For time-critical countdowns the user has explicitly armed (double-tapping a bar, travel arrival), `TimerService` schedules a **one-shot** `AlarmManager.setAlarmClock()` alarm; `TimerReceiver` posts the notification when it fires. Properties that keep this within the rules:

- **One-shot, never repeating** — each deadline is its own alarm; nothing loops.
- `setAlarmClock` shows a system status-bar icon while armed, so the user can see (and dismiss) pending timers.
- On Android 12+ it requires `SCHEDULE_EXACT_ALARM`; the app checks availability and offers the settings deep-link when it is not granted.

## Gating summary

| Mechanism | Gated by |
|-----------|----------|
| Periodic refresh | API key present (worker no-ops without one). |
| Local notifications | `POST_NOTIFICATIONS` permission (Android 13+) + transition actually occurring. |
| Exact alarms | Armed by the user + `SCHEDULE_EXACT_ALARM` permission on Android 12+. |

---

**Related**
- [Architecture → Threading](/torn-efficient/architecture/threading/)
- [Reference → Data & storage](/torn-efficient/reference/data-storage/)
- [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/)
