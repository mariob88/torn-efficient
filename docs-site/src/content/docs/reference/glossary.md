---
title: 'Glossary'
description: 'Torn game terms and app-specific vocabulary, for readers who are new to Torn or to this project.'
sidebar:
  label: 'Glossary'
  order: 6
---

A quick reference for the game terms that appear throughout the docs and the UI. (This glossary also serves as the translation checklist when the Spanish edition is written in Phase 4.)

## Game resources & bars

| Term | Meaning |
|------|---------|
| **Energy** | The main action resource; regenerates over time — donators recover 5 energy per 10 min, free players 5 per 15 min (the app derives the pace from your donator status). Powers jobs, travel, and most activities. |
| **Nerve** | A secondary resource used for certain actions (e.g. organized crime); regenerates much slower (fallback: one point per 30 min). |
| **Health** | Physical health; hits zero after enough combat damage and leads to the hospital. |
| **Happy** | Happiness level; affects battle performance and job pay. |
| **Cooldown** | A timed restriction after an action ("you may do X again in Y hours"). The app shows cooldown countdowns from API timestamps. |

## Locations & states

| Term | Meaning |
|------|---------|
| **Hospital** | Where a player goes after losing all health (or being hospitalized by another player). The app detects it from the status string and counts down the release time. |
| **Jail / Busted** | Detention after a failed crime or combat; "busted" is Torn's term for getting caught mid-crime. Detected the same way as the hospital. |
| **Travel** | Moving between locations takes in-game time; the API reports arrival timestamps and the app arms a timer for them (in the clock app when available, otherwise an exact alarm). |

## Combat & factions

| Term | Meaning |
|------|---------|
| **Battle stats** | Strength, defense, speed, dexterity — the four combat attributes (with modifiers) that determine battle outcomes. Shown on the status screen's battle card. |
| **Faction** | A player group; members fight **ranked wars** against other factions. |
| **Faction war / ranked war** | A timed score attack between two factions: each side racks up points (attacks, defends) until the timer ends or a target is hit. The app's floating war window shows both sides' scores, chains, and member status. |
| **Chain** | In wars, consecutive successful actions by one faction — streaks that raise the score faster. The app also has a local "chaining targets" feature for tracking your own action chains. |

## App-specific terms

| Term | Meaning |
|------|---------|
| **API key** | The per-player Torn API credential (v2). Stored in EncryptedSharedPreferences, validated against the `user?selections=basic` endpoint. Never logged, never backed up. |
| **Rate limit / rate governor** | Torn allows up to 100 API calls per minute per user (rolling, across all keys). The app's `RateGovernor` paces all traffic client-side (token bucket, 30/min) with priority classes — see [API client & rate governor](/torn-efficient/reference/api-client/). |
| **Snapshot** | The combined status payload fetched in one `user` call (bars, job, money, work stats, cooldowns, education, battle stats, organized crime, faction, war, bank, HOF) and stored as a single Room row. |
| **Enrichment** | The optional follow-up calls after the base snapshot (ranked war bundle, education course names) that are best-effort — a failure hides a card instead of failing the refresh. |
| **Cache-first / stale-while-revalidate** | The data-flow rule: screens render from Room instantly; the network only backfills the cache in the background. See [Offline-first data flow](/torn-efficient/architecture/offline-first/). |
| **Coalescing key** | The string that groups concurrent identical API calls (e.g. `"status"`) so they collapse into one execution — see [API client & rate governor](/torn-efficient/reference/api-client/). |

---

**Related**
- [Reference → Game rules](/torn-efficient/reference/game-rules/)
- [Reference → Endpoints used](/torn-efficient/reference/endpoints/)
