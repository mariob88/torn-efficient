---
title: 'Decisions (ADR)'
description: Architectural decision records for torn-efficient — dated, immutable, one decision per entry.
sidebar:
  label: 'All decisions'
  order: 0
---

Every significant, hard-to-reverse choice in this project is recorded here as an **Architectural Decision Record (ADR)**. Entries are **dated and immutable**: a decision that changes is superseded by a new ADR, never edited in place. Only decisions the owner has ratified appear — open questions stay in issues, not on the site.

Numbered `ADR-001…`, listed in order:

| # | Decision | Status | Date |
|---|----------|--------|------|
| [ADR-001](/torn-efficient/project/decisions/adr-001-scope-ui-toolkit/) | v0 scope & Jetpack Compose | accepted | 2026-11-30 |
| [ADR-002](/torn-efficient/project/decisions/adr-002-native-core-over-webview/) | Native core over WebView | accepted | 2026-11-30 |
| [ADR-003](/torn-efficient/project/decisions/adr-003-manual-di/) | Manual dependency injection in v0 | accepted | 2026-11-30 |
| [ADR-004](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/) | Fixed refresh cadence | accepted | 2026-11-30 |
| [ADR-005](/torn-efficient/project/decisions/adr-005-destructive-room-migrations/) | Destructive Room migrations | accepted | 2026-11-30 |
| [ADR-006](/torn-efficient/project/decisions/adr-006-owner-review-required/) | No PR merged without owner review | accepted | 2026-11-30 |
| [ADR-007](/torn-efficient/project/decisions/adr-007-read-only-api-premise/) | Read-only API premise | accepted | 2026-11-30 |

The browser-lifecycle and navigation decisions (foreground-warm on-demand WebView, the single overlay destination) are **not** recorded yet — they are still open questions that will be ratified when the actions feature ships.
