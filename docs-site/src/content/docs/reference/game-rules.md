---
title: 'Game rules'
description: 'The game-rule constants and pure helpers the app uses — fallback bar caps, regen estimates, detention classification, and faction-war math.'
sidebar:
  label: 'Game rules'
  order: 5
---

Everything in `core/model/` is **Android-free** (no Android or Compose imports), so every rule here runs in plain JVM unit tests. The first thing to understand: the app does **not** implement Torn's game logic — the API reports authoritative values, and the code below only fills gaps and formats results.

## Bar caps & regen (`GameRules.kt`)

> ⚠️ **The API is the source of truth — except for the energy pace.** Real bar caps depend on level, donator status, property, and per-bar modifiers; Torn reports them in `bars.*.maximum` with regen in `interval/increment`. The cap/nerve constants below are used **only when the API omits a bar**, so the UI still has something to render (countdowns computed locally = zero extra API spend). The energy recovery is the exception: it arrives in fixed chunks of 5 derived from `profile.donator_status` (donators get +5 every 10 min, everyone else +5 every 15 min), so `TornApiV2` never uses the energy bar's `interval/increment` for it.

| Constant / function | Value | Meaning |
|---------------------|-------|---------|
| `MAX_HEALTH` | 100 | Fallback max health. |
| `MAX_HAPPY` | 100 | Fallback max happy. |
| `BASE_MAX_NERVE` | 10 | Fallback max nerve. |
| `ENERGY_REGEN_CHUNK` | 5 | Energy arrives in chunks of 5 — Torn adds the whole chunk at once, never point by point. |
| `ENERGY_REGEN_CHUNK_SECONDS_DONATOR` | 600 | Seconds between energy chunks for donators (+5 every 10 min). Fixed by donator status. |
| `ENERGY_REGEN_CHUNK_SECONDS_FREE` | 900 | Seconds between energy chunks for free players (+5 every 15 min). Fixed by donator status. |
| `NERVE_REGEN_SECONDS` | 1800 | Fallback seconds per nerve point (30 min). |
| `maxEnergy(level)` | `level.coerceAtLeast(1)` | Fallback max energy — roughly tracks level. |
| `maxNerve(level)` | 10 | Fallback max nerve (level-independent). |

**Example.** A level-5 player whose API response omits the energy bar renders a meter with cap 5 and the donator/free energy chunk countdown (+5 every 600 s or 900 s); if the API *does* report `bars.energy.maximum = 6` (e.g. from a property), that value wins. Torn balances change — these numbers are isolated in one object so tuning is a one-line change.

## Hospital & jail (`Detention.kt`)

Torn's status string is free-form ("Hospitalized by X", "Jailed", "Busted", "OK"), so the app classifies it by keyword:

- contains `hospital` → **HOSPITAL**
- contains `jail`, `jailed`, or `busted` → **JAIL**
- otherwise → none.

This powers the quick-view badge on the status screen. There is **no duration math in the repo**: release times come from the API timestamps and are counted down locally by the timer the user arms (a system clock timer, or an exact-alarm fallback) ([Notifications & background work](/torn-efficient/reference/notifications-background-work/)).

## Faction war (`WarRules.kt`)

Pure helpers for the war window, no Android types:

- **Member classification** — `statusKind()` maps a member's state to `ONLINE / IDLE / OFFLINE / HOSPITAL / JAIL / TRAVELING / OTHER`. Hospital/jail/travel and the faction-less states (awoken/dormant/fallen) take precedence over last-action status.
- **Display order** — `warSorted()`: Okay members first (online → idle → offline), then hospital (soonest release first), traveling, jail, other; ties break by level (desc) then name.
- **Score progress** — `scoreFraction(score, target)` = `score / target` clamped to 0…1; 0 when the target is missing or ≤ 0. This drives the war score bar and the adaptive poll interval (30 s once a side reaches ≥90% of its target).
- **Online count** — `onlineCount()` counts Okay members whose last action is online.

## Travel

The API reports travel as start/arrival timestamps; the app derives the countdown locally and arms a timer for arrival (clock-app timer, or exact-alarm fallback) — no polling, no in-repo travel-time formulas (see [Notifications & background work](/torn-efficient/reference/notifications-background-work/)).

---

**Related**
- [Reference → UI & theme](/torn-efficient/reference/ui-theme/)
- [Reference → Endpoints used](/torn-efficient/reference/endpoints/)
- [Development → Testing](/torn-efficient/development/testing/)
