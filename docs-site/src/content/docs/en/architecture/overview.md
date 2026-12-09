---
title: 'Overview'
description: 'High-level architecture overview: layers, data flow, and key invariants.'
sidebar:
  label: 'Overview'
  order: 0
---

> **Note:** This page is a placeholder. Full content coming in Phase 3.

## Architecture overview

torn-efficient follows a layered **offline-first** architecture:

```
UI (Compose) → Feature ViewModels → Repositories → Room Database
                     ↑                      ↓
              RateGovernor ← Ktor Client ← Torn API
```

### Layers

| Layer | Packages | Responsibility |
|-------|----------|----------------|
| **UI** | `ui/*` | Compose screens, components, theme |
| **Feature** | `feature/*` | ViewModels, UI state, user actions |
| **Core** | `core/*` | API, data, DI, model, notifications |
| **Platform** | Room, Ktor, WorkManager | Persistence, networking, scheduling |

### Key invariants

- **Native core** — no WebView in the critical path
- **Single Room store** — one database, v4 schema, destructive migrations
- **Read-only API** — app links to Torn, never POSTs
- **Lenient decoding** — API changes don't crash the app
- **Foreground-warm browser** — (v1) WebView kept warm while app visible

---

**Related**
- [Architecture → Offline-first data flow](/torn-efficient/architecture/offline-first/)
- [Architecture → Module map](/torn-efficient/architecture/module-map/)
- [Reference → API client & rate governor](/torn-efficient/reference/api-client/)