---
title: 'Conventions'
description: 'The working rules for code in this repo: Kotlin only, no new dependencies without reason, small screens, split state.'
sidebar:
  label: 'Conventions'
  order: 4
---

These are the standing rules from AGENTS.md §4 plus the structural habits the codebase follows. They exist to keep the app **fluid and light** — a v0 that stays easy to review in one sitting.

## Hard rules (AGENTS.md)

- **Kotlin only** for new code. No Java.
- **No new dependencies, plugins, or frameworks** without a clear justification stated in the PR description. The dependency list is short on purpose — see [Local setup](/torn-efficient/development/local-setup/) for the current catalog.
- `minSdk = 24`, `targetSdk = 35`, `compileSdk = 37.2`. Do not bump SDK or toolchain versions without an explicit decision recorded in the PR.
- **No secrets, tokens, or keystores** in the repo.

## Structural habits

- **Small screens, split state.** A screen composable should fit on one screenful of code; its state lives in a `UiState` data class held by the ViewModel, not scattered across the composable. If a screen grows, it is split into sub-composables before it gets bigger.
- **One module, manual DI.** There is no Hilt/Koin — services are wired by hand in `core/di/ServiceContainer.kt`. Adding a service means editing that one file (see [Architecture → Dependency injection](/torn-efficient/architecture/di/)).
- **No Navigation-Compose graph.** Tab switching is a `Tab` enum plus a `when (selectedTab)` in `ui/AppRoot.kt`. Keep it that way unless a decision records otherwise.
- **Offline-first reads.** Screens render from Room; the network only backfills. See [Architecture → Offline-first data flow](/torn-efficient/architecture/offline-first/).
- **Lenient decoding.** API models default every field so a silent Torn change never crashes a decode (`core/api/TornJson.kt`).

## Performance rules

The ten non-negotiables from `docs/performance-pitfalls.md` are binding on every feature — see [Architecture → Performance rules](/torn-efficient/architecture/performance-rules/) for the full list with the anti-pattern each one prevents.

---

**Related**
- [Development → Testing](/torn-efficient/development/testing/)
- [Contributing → PR checklist](/torn-efficient/contributing/pr-checklist/)
- [Architecture → Invariants](/torn-efficient/architecture/invariants/)
