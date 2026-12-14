---
title: 'Overview'
description: 'High-level architecture overview: layers, data flow, and key invariants.'
sidebar:
  label: 'Overview'
  order: 0
---

torn-efficient is a single-module Android app built on a layered **offline-first** model: the UI reads from a local Room cache and renders instantly, while the network only backfills that cache in the background. There is no WebView anywhere in the core loop — every screen is native Compose.

```mermaid
flowchart TD
    subgraph UI["ui/* — Compose screens"]
        S[UI components]
    end
    subgraph FEAT["feature/* — ViewModels, UiState, user actions"]
        VM[ViewModels]
    end
    subgraph CORE["core/"]
        subgraph DATA["core/data — Repositories → Room Flows"]
            REPO[Repositories]
        end
        DB[(Room cache)]
        subgraph API["core/api — RateGovernor → Ktor"]
            GOV[RateGovernor / Ktor client]
        end
    end
    TORN[Torn API]

    S -->|"observes StateFlow"| VM
    VM -->|"observe() calls"| REPO
    REPO -.->|"reads (Flow)"| DB
    REPO -->|"refresh() writes"| DB
    REPO -->|"getStatus() etc."| GOV
    GOV -->|"HTTPS"| TORN
```

## Layers

| Layer | Packages | Responsibility |
|-------|----------|----------------|
| **UI** | `ui/*` | Compose screens, shared components, theme. Renders state, holds no business logic. |
| **Feature** | `feature/*` | One ViewModel + `UiState` per feature screen; turns user actions into repository calls. |
| **Core — data** | `core/data` | Repositories that treat Room as the source of truth for the UI and backfill it from the API. |
| **Core — api** | `core/api` | The Ktor client, the rate governor, error mapping, and lenient JSON decoding. |
| **Core — model** | `core/model` | Android-free domain types and pure game-rule helpers (fully unit-testable). |
| **Core — di** | `core/di` | Manual wiring of every service in one place (`ServiceContainer`). |
| **Platform** | Room, Ktor, WorkManager, AlarmManager, system clock app | Persistence, networking, background refresh, timers (clock-app timers, exact-alarm fallback). |

The dependency direction is strictly downward: `ui` → `feature` → `core` → platform libraries. Nothing below the feature layer imports Compose or Android UI types, which is what keeps the game rules and API layer testable on the JVM. One deliberate exception: the notification senders (`core/notif`, `core/timer`) import the `GAME_TARGET_EXTRA` string constant from `ui/browser/GameTarget.kt` so notification deep links and the in-app browser share a single key source — it is a `const val`, not a UI type, so the JVM-testability invariant is unaffected. See [Reference → Notifications & background work](/torn-efficient/reference/notifications-background-work/).

## Key invariants

The short list (each with its rationale): **native core** — no WebView in the critical path; **read-only API** — the app reads and links to Torn, it never acts; **one Room store** with destructive migrations; **no backend of our own**; **manual DI** in v0; **fixed refresh cadence** (no fixed-interval polling loops); and **lenient decoding** so a silent API change can't crash a decode. See [Invariants](/torn-efficient/architecture/invariants/) for the full list with links to the decision that justifies each one.

---

**Related**
- [Architecture → Offline-first data flow](/torn-efficient/architecture/offline-first/)
- [Architecture → Module map](/torn-efficient/architecture/module-map/)
- [Reference → API client & rate governor](/torn-efficient/reference/api-client/)
