---
title: 'FAQ & troubleshooting'
description: 'Answers to the most common support questions — API key, rate limits, notifications, cached data, and empty screens.'
sidebar:
  label: 'FAQ & troubleshooting'
  order: 2
---

The top support questions, answered without reading code. Everything here describes current behavior of the v0 feature set on `develop`; if you find a mismatch between this page and the app, that's a docs bug — report it and fix the page in the same PR.

## I added my API key but no data appears

The key is saved on the Account tab; data arrives on the next sync. Saving the key triggers an immediate refresh, so within a few seconds the Status screen should show your player. If it still says **"No data yet — wait for the first sync, or refresh manually"**, tap **Refresh** and check:

- **Key validity** — use *Re-validate* on the Account tab. Torn's API key is per-account and case-sensitive; a typo shows up as an invalid-key error, not "no data".
- **Network** — if you're offline the screen shows **"Sync failed"** with the error text. Fix connectivity and refresh; nothing is lost.
- **Rate limit** — if you just hammered the API (e.g. re-saving the key several times), Torn answers with a rate-limit error and the app shows *"Too many requests. Please wait a moment."* Wait ~1 minute and retry.

## What happens to my data when I remove the API key?

Account → **Remove key & local data** wipes everything: the encrypted key, all settings, every cached screen (status, events, chain), pending timers and notifications. The confirm dialog is there because it is not reversible — add the key again to start fresh.

## Why do I see "Too many requests"?

Two limits exist, and only one is yours to manage:

- **Client pacing** — the app caps itself at ~15 calls/minute with a priority queue ([API client & rate governor](/torn-efficient/reference/api-client/)). You normally never hit this.
- **Torn's server limit** — when Torn rejects a call (HTTP 429 or error code 5), the screen shows *"Too many requests. Please wait a moment."* and the refresh is skipped; the app does **not** auto-retry in a loop, so waiting ~1 minute and refreshing is the fix.

There is also a daily read limit (error code 14) — if you see it, come back tomorrow; no amount of retrying helps.

## Why don't my notifications fire on time?

Three things to check, in order:

1. **Permission** — on Android 13+ the app asks for notification permission on first launch. If it was denied, alerts are silently skipped. Enable it in *Settings → Apps → torn-efficient → Notifications*.
2. **Cadence** — bar-full and travel-arrival alerts are evaluated by a background refresh that runs **every 15 minutes** (and can be delayed further by Doze/battery optimization). A refill at minute 0 is announced on the next pass, so expect up to ~15 min of lag. That's a deliberate trade-off for battery life — see [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/).
3. **Timers** — double-tap timers (countdowns you arm yourself) are created in your phone's Clock app when it accepts `ACTION_SET_TIMER`; those ring on their own and are not affected by the app's notification settings. On devices with no such clock app the app falls back to an exact alarm, which needs *Alarms & reminders*; if that was revoked, arming a timer shows *"Exact alarms are turned off"* and opens the right settings page.

Detention release is intentionally **not** notified in v0 — hospital/jail state is shown on the Status screen instead.

## My cache disappeared after an update

The app uses [destructive Room migrations](/torn-efficient/project/decisions/adr-005-destructive-room-migrations/): when the database schema changes in a way the migration can't cover, Room deletes and recreates the database. Cached game data (status, events, chain) is gone; **your API key survives** because it lives in encrypted preferences, not the database. Re-syncing repopulates everything within one refresh cycle.

## The screen says "Showing cached data" — is something wrong?

No. When a background refresh fails (no network, rate limit), the app keeps showing the last good data and notes *"Couldn't reach Torn. Showing cached data."* in the error slot. Bars and countdowns keep ticking locally from the cached snapshot, so the screen stays useful offline. The header shows how old the data is (*"Updated …"*); that's your staleness indicator.

## "Secure storage is unavailable on this device" — what does that mean?

The API key is stored in Android Keystore-backed encrypted preferences. On rare occasions (OS updates, backup/restore cycles) the keystore master key can become unreadable. The app self-heals: it deletes the corrupted file and re-creates it, or — as a last resort — keeps the key **in memory only** for the current session and warns you on the Account tab. Re-enter the key once; if the warning persists across reinstalls, report it with your device model and Android version.

## Which screens work offline?

All of them, from cache: Status (bars, travel, cooldowns), Events & forums, Chain, the faction war window, and Account. What *doesn't* work offline is anything that needs a fresh answer from Torn: validating or re-saving the key, and getting data for a brand-new account (there's nothing cached yet — you'll see *"No data yet"* until the first successful sync).

---

**Related**
- [Reference → API client & rate governor](/torn-efficient/reference/api-client/)
- [Reference → Notifications & background work](/torn-efficient/reference/notifications-background-work/)
- [Project → Roadmap & scope](/torn-efficient/project/roadmap/)
