---
title: 'API client & rate governor'
description: 'Ktor client configuration, RateGovernor priority classes, coalescing, pacing, and error handling.'
sidebar:
  label: 'API client & rate governor'
  order: 0
---

All Torn traffic goes through one hardened Ktor client (OkHttp engine) and one `RateGovernor`. There is no Retrofit — requests are built by hand so the key, URL, and error handling stay centralized. The full endpoint list is on [Endpoints used](/torn-efficient/reference/endpoints/).

The opt-in FFScouter client shares that same Ktor transport (User-Agent, timeouts, lenient JSON) but **not** the governor: FFScouter has its own limits and its own 4-hour cache, so it never competes with the Torn budget. See [ADR-009](/torn-efficient/project/decisions/adr-009-third-party-estimates/).

## The transport (`core/api/TornHttp.kt`)

- One shared `HttpClient`, created once by `ServiceContainer` and reused by status and forum traffic.
- User-Agent: `torn-efficient/<version> (Kotlin)`.
- Timeouts: 10 s connect, 20 s read/write.
- `expectSuccess = false` — the client never throws on non-2xx, so error handling is explicit in `TornRequester.kt` rather than hidden in Ktor.

Avatar pictures and stock logos use a **separate** Coil/OkHttp stack (`ServiceContainer.imageLoader`), configured only for `profileimages.torn.com` and `www.torn.com` URLs handed over by the API, with explicit connect/read/write/call timeouts and bounded memory (10 %) and disk (50 MB) caches. Keeping it separate means the API key can never be attached to an image request — only the Ktor clients (`api.torn.com`, and `ffscouter.com` for the opt-in FFScouter calls) ever receive it (see [ADR-008](/torn-efficient/project/decisions/adr-008-torn-image-cdn/) and [ADR-010](/torn-efficient/project/decisions/adr-010-readonly-market-tab/)).

## The rate governor (`core/api/RateGovernor.kt`)

A single worker coroutine drains a **priority queue** and paces calls with a token-bucket-style interval. It implements three of the performance non-negotiables at once (no head-of-line blocking, in-flight coalescing, a hard rate cap).

### Priority classes

`enum class ApiPriority { CHAIN, USER, COOLDOWN, BACKGROUND }` — lower ordinal is served first:

| Priority | Use case | Behavior |
|----------|----------|----------|
| `CHAIN` | Chain-watcher polls (faction chain, confirm polls, hospital countdown) | Highest priority — a live chain countdown must never be stuck behind anything. |
| `USER` | User-initiated (pull to refresh, screen open, key validation) | Jumps the queue — overtakes background work. |
| `COOLDOWN` | Time-critical background (live war poll, travel/energy deadlines) | Served before background, after user actions. |
| `BACKGROUND` | Opportunistic sync (WorkManager refresh) | Queued behind the other three. |

### Pacing — ~30 calls/minute

`DEFAULT_CALLS_PER_MINUTE = 30` (still 30 % of Torn's 100/min key limit; the app's other features keep their share). The worker waits until at least `60_000 / callsPerMinute` ms have elapsed since the last call before running the next one. When idle it blocks on a conflated channel — **no busy loop, no 1-second timer**.

### Urgent bypass (`enqueueUrgent`)

`enqueueUrgent` runs a block immediately, bypassing the pacing wait, guarded by a mutex so at most one urgent call runs at a time. It is the escape hatch for time-critical checks that must not sit behind the pacing interval; chain-watcher polls instead ride the `CHAIN` priority queue (highest priority, paced at the same 30/min cap).

### Coalescing

Concurrent calls that share a coalescing `key` (e.g. `"status"`, `"rankedwar:<id>"`) collapse into a single execution: the first caller runs, the rest await its result via a `CompletableDeferred`. This means a user pull and the background refresh firing at the same instant cost one API call, not two.

### Forum traffic

Forum reads are paced by the same governor. `ForumApiV2` assigns a priority class per call: opening a category, a thread, or a page of posts is `USER`, while ambient feeds (latest threads, subscribed threads, the forum feed, own threads/posts) are `BACKGROUND`. Likely repeats carry coalescing keys (`forum:thread:<id>`, `forum:posts:<id>:<offset>`), so a thread opened twice in quick succession still costs one API call.

This is a deliberate change: forum traffic previously constructed its own `TornRequester` without a governor and was limited only by HTTP timeouts. Browsing is now paced at the global ~30 calls/minute cap, and a status refresh still overtakes queued forum work.

### What happens on a 429

There is **no automatic retry/backoff** in the governor — deliberately. A server `429` surfaces as `RateLimitException` to the caller (mapped in `TornRequester.kt`), and the caller decides what to do. The only rate control is client-side pacing plus priority ordering; this keeps the app a well-behaved consumer rather than something that hammers a limit it has just hit.

## Error handling

- **Transport** — `TornRequester.kt` / `request()` in `TornApiV2.kt`: HTTP 429 → `RateLimitException`; other non-2xx → `NetworkException`; timeouts are wrapped so the URL never appears in the message (`TornUrl.redactCause`, SEC-01).
- **Body errors** — Torn reports many errors with HTTP 200, so the body is inspected before decoding. `TornApiErrors.kt` maps body error codes to a sealed `ApiException` hierarchy: invalid key, rate limit, access level, daily limit, or a generic API error.
- **UI strings** — `ErrorMessages.kt` (SEC-12) turns each exception into a safe, user-facing message; unknown exceptions produce a generic string and only the class name is logged. No internal detail leaks to the UI.

## Lenient decoding

`TornJson.kt` configures kotlinx.serialization to tolerate unknown fields and default missing ones, so a silent change on Torn's side degrades gracefully instead of crashing a decode. See [Invariants → Lenient decoding](/torn-efficient/architecture/invariants/).

---

**Related**
- [Architecture → Overview](/torn-efficient/architecture/overview/)
- [Reference → Endpoints used](/torn-efficient/reference/endpoints/)
- [Project → Decisions (ADR)](/torn-efficient/project/decisions/)
- [ADR-007 · Read-only API premise](/torn-efficient/project/decisions/adr-007-read-only-api-premise/)
