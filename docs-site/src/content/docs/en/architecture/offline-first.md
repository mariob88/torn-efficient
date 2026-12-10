---
title: 'Offline-first data flow'
description: 'How screens render instantly from Room and how a refresh backfills the cache without blocking the UI.'
sidebar:
  label: 'Offline-first data flow'
  order: 1
---

The core rule (performance non-negotiable #1): **the UI renders instantly from local cache; the network only refreshes that cache in the background.** This is stale-while-revalidate — a screen never waits on the network for first paint, and a slow or failed refresh never blanks what is already on screen.

## The read path: Screen → ViewModel → Repository → Room Flow

```
Screen  ── collectAsStateWithLifecycle() ──▶  UiState
   ▲                                            │
   │ (recomposition)                             │ produced from
   └────────────── StateFlow ◀──────────────────┘
                              ViewModel
                                   │ collects
                              Repository.observe(): Flow
                                   │
                                Room DAO  (Flow, cached row)
```

Each feature has a repository whose `observe()` returns a `Flow` over the cached Room row. The ViewModel collects that flow into a `StateFlow<UiState>`; the Compose screen collects the state with `collectAsStateWithLifecycle()`. Because the source is a local database read, first paint happens in milliseconds and **with no network at all** — the app works fully offline from the last refresh onward.

Example: `core/data/repo/StatusRepository.kt` exposes `observe(): Flow<UserStatus?>` straight off `dao.observe()`; `feature/status/StatusViewModel.kt` turns it into a sealed `StatusUiState`; `feature/status/StatusScreen.kt` collects it.

## The write path: refresh() → RateGovernor → Ktor → Room write

A refresh (user pull, screen open, or the background cadence) goes through the API layer and writes through to the cache:

```
refresh()
  │  1. api.getStatus()          ── one combined `user` call
  │        └─▶ RateGovernor (priority + coalescing + pacing) ─▶ Ktor ─▶ Torn API
  │  2. if cache was empty: upsert the base snapshot immediately   (cold start)
  │  3. enrich (best-effort): ranked war, education course name
  └─▶ 4. dao.upsert(full snapshot)     ── Room write invalidates the Flow
```

Two properties matter here:

- **Write-through on refresh.** The repository writes the fetched data into Room; the same `Flow` the UI already observes then emits, so the screen updates with no extra wiring. See `StatusRepository.refresh()`.
- **Enrichment is best-effort and never blocks first paint.** A status refresh makes one combined `user` call, then two optional enrichment calls (the faction's ranked war, the education course name). Each enrichment is wrapped in `runCatching { … }.getOrNull()` — a missing selection or a failed call simply leaves that card hidden instead of failing the whole snapshot. On a cold start the base snapshot is written to Room *before* enrichment so first paint never waits on extra API spend.

## Why this shape

- **Instant, offline-capable UI** for free: reads are local, writes are background.
- **No head-of-line blocking**: every request goes through one rate governor with priority classes and in-flight coalescing, not a shared FIFO (see [API client & rate governor](/torn-efficient/reference/api-client/)).
- **One source of truth per feature** — the Room row — so there is no divergence between "what the screen shows" and "what the cache holds".

The background cadence that triggers these refreshes when the user isn't looking is a single 15-minute WorkManager safety net, not a polling loop — see [Notifications & background work](/torn-efficient/reference/notifications-background-work/) and [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/).

---

**Related**
- [Architecture → Overview](/torn-efficient/architecture/overview/)
- [Reference → API client & rate governor](/torn-efficient/reference/api-client/)
- [Reference → Data & storage](/torn-efficient/reference/data-storage/)
