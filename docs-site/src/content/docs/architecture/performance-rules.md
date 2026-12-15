---
title: 'Performance rules'
description: 'The ten non-negotiable performance rules, each paired with the anti-pattern it prevents.'
sidebar:
  label: 'Performance rules'
  order: 5
---

These ten rules are **binding on every feature**. They are distilled from a study of Torn PDA — the reference client with 50k+ users that the owner considers slow — and recorded in `docs/performance-pitfalls.md`. Each rule exists to prevent a specific, observed failure mode. If a change would violate one, it must justify itself in the PR (and usually should not land).

| # | Rule | Anti-pattern it prevents |
|---|------|--------------------------|
| 1 | UI renders **instantly from local cache**; network refreshes it in the background (stale-while-revalidate). | First paint blocked on a network round-trip; screens that spin or blank while fetching. |
| 2 | One API client with a **priority queue + in-flight coalescing + batching**. | A shared FIFO where one slow request blocks every other (head-of-line blocking). |
| 3 | **No fixed-interval polling loops.** Event-driven refresh; adaptive intervals only for known countdowns. | The app never idling — CPU, battery, and API budget burned continuously by 1-second timers. |
| 4 | Respect the Torn rate limit: client-side governor (~30 calls/min), backoff on error, **never a retry-loop**. | Exhausting the per-key budget with blind retries and getting locked out. |
| 5 | **No WebView in the core loop**; native rendering for the core. A strictly scoped on-demand browser may come later (its design ships with the actions feature). | Renderer-process memory cost and full page loads where a small JSON payload would do. |
| 6 | Model only the endpoints we use. No mega-generated models. | Binary/compile bloat and wide invalidation from multi-megabyte generated model files. |
| 7 | Short dependency list; every new dependency needs a written justification. | Startup cost, native-library load, and supply-chain surface from ~90 transitive deps. |
| 8 | **No backend of our own**; the app is a thin, fast client for Torn. | An extra network hop and a third-party point of failure between the user and Torn. |
| 9 | Closed feature set; new features need an explicit owner decision. | Feature sprawl where every added feature ships its own timers, storage, and API spend. |
| 10 | Measure: app startup, memory footprint, scroll fluidity. A feature that regresses these must justify itself. | Slow creep no one notices until the app feels heavy. |

## How the rules show up in the code

- **Rule 1** → repositories expose Room `Flow`s and screens render from them ([Offline-first data flow](/torn-efficient/architecture/offline-first/)).
- **Rule 2 & 4** → `RateGovernor` (priority classes, coalescing, token-bucket pacing) — see [API client & rate governor](/torn-efficient/reference/api-client/).
- **Rule 3** → the only loops are the window-scoped war poll and the user-started chain watcher (bounded, paced, idles when the chain ends); timers are one-shot and deadline-driven — a system clock timer when available, an exact-alarm fallback otherwise ([Threading](/torn-efficient/architecture/threading/), [Notifications & background work](/torn-efficient/reference/notifications-background-work/)).
- **Rule 5** → no WebView in v0 at all (ADR-002).
- **Rule 6** → hand-written models for the handful of endpoints actually used (`core/api/model/`).
- **Rule 7** → the dependency list is short on purpose and locked ([Local setup](/torn-efficient/development/local-setup/)).

The full evidence — what Torn PDA does and why each choice is slow — is in `docs/performance-pitfalls.md`.

## The chain watcher's polling budget (rule #3/#4 in practice)

The chain watcher is the app's only user-facing poll loop, so it gets an explicit budget (15 s default cadence): chain poll **4 req/min** (idle: 2), threshold confirm polls ~0.1, plus the list/member refreshes from the chain-list feature (later PRs). Steady state ≈ 10–12 req/min against the 30/min governor cap — a third of the budget, leaving the rest for everything else.

Two rules the watcher follows that are worth calling out:

- **The chain poll is the only request that cache-bypasses.** It always sends `timestamp=now`, because a faction chain changes every few seconds and a cached "no chain" answer would hide a live chain. Everything else rides the governor's natural coalescing and cache expiry.
- **Confirm-before-alert.** A threshold alert (1:30 / 1:00 / 0:30) never fires on a single reading: the watcher wakes at the threshold, runs one confirm poll, and only alerts if the fresh reading still matches. A lagging Torn replica therefore cannot produce a false alarm, and the alert set is persisted so a restart mid-chain cannot double-fire.

---

**Related**
- [Architecture → Invariants](/torn-efficient/architecture/invariants/)
- [Development → Conventions](/torn-efficient/development/conventions/)
- [Reference → API client & rate governor](/torn-efficient/reference/api-client/)
