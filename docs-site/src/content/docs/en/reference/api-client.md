---
title: 'API client & rate governor'
description: 'Ktor client configuration, RateGovernor priority classes, coalescing, and backoff.'
sidebar:
  label: 'API client & rate governor'
  order: 0
---

> **Note:** This page is a placeholder. Full content coming in Phase 3.

## API client

The app uses **Ktor + OkHttp + kotlinx.serialization** (no Retrofit).

### `TornApiService`
- Generated from OpenAPI 6.23.0 spec
- 249 paths, **0 write operations** — read-only by design
- Lenient decoding: unknown fields ignored, missing fields defaulted

### `RateGovernor` (`core/api/RateGovernor.kt`)

Enforces **15 calls/minute** with:

| Priority | Use case | Behavior |
|----------|----------|----------|
| `CRITICAL` | User-initiated refresh | Immediate, bypasses queue |
| `HIGH` | Tab switch, pull-to-refresh | Queued front |
| `NORMAL` | Periodic background refresh | Queued back |
| `LOW` | Prefetch, non-essential | Coalesced, delayed |

**Coalescing**: In-flight requests for same endpoint are deduplicated.
**Backoff**: Exponential on 429/5xx, max 60s.

---

**Related**
- [Architecture → Overview](/torn-efficient/architecture/overview/)
- [Reference → Torn endpoints used](/torn-efficient/reference/endpoints/)
- [Project → Decisions (ADR)](/torn-efficient/project/decisions/)
- [ADR-007 · Read-only API premise](/torn-efficient/project/decisions/adr-007-read-only-api-premise/)