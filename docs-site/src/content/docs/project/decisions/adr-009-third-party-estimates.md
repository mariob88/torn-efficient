---
title: 'Opt-in third-party estimates (ADR-009)'
description: Why the app talks to ffscouter.com, and the limits that keep it opt-in, additive and light.
sidebar: { order: 9, label: 'ADR-009 · Opt-in third-party estimates' }
date: 2026-12-15
status: accepted
---

## Context

The faction war window lists both rosters, but Torn's API exposes **no battle stats for other players** — only your own. Choosing a war target therefore relies on memorised knowledge or a browser tab. [FFScouter](https://ffscouter.com/) is a long-running community tool that estimates battle stats from public BSS and attack data and exposes them through a public API (`get-stats`, up to **205 players per request**).

ADRs [001–003](/torn-efficient/project/decisions/) and [007](/torn-efficient/project/decisions/adr-007-read-only-api-premise/) keep the core free of third parties: until now the app contacted only Torn's own hosts — `api.torn.com` and, since [ADR-008](/torn-efficient/project/decisions/adr-008-torn-image-cdn/), the image CDN. Adding FFScouter changes that premise, so it needs a recorded decision rather than a silent dependency.

## Decision

Battle-stat estimates are an **optional enrichment**, never a second source of truth:

- **Opt-in, off by default.** A preference gate is the first line of the repository; while it is off, no request is made and every call site renders a dash. Nothing about the feature is otherwise wired into the UI.
- **Two keys, two boxes (two-key model).** The Torn API key and the FFScouter key are **different credentials**, configured in separate input boxes in the account tab and stored as separate encrypted entries. FFScouter authenticates with its own key, registered at ffscouter.com; the Torn key is never sent to a third party. The app never ships or shares a key, which is exactly what FFScouter's [API guidance](https://ffscouter.com/api-docs/guidance) requires.
- **Read-only, two endpoints.** `GET /api/v1/get-stats` (batch, ≤205 ids) and `GET /api/v1/check-key` (registration/premium state). No marketplace, no orders, no write paths — consistent with ADR-007.
- **Batch + 4-hour in-memory cache.** One request per roster or chain list, never per player. FFScouter asks for at least one hour; battle stats move slowly enough that four hours stays accurate while cutting traffic further. Nothing is persisted, so there is no Room migration and no new data at rest.
- **Additive only.** A failure — not registered, rate limited, banned, offline — hides the numbers and never blocks the war window, the chain tab or any Torn call.
- **Attribution and data policy.** Any surface that shows the data links to FFScouter's data policy, as Torn's rules and FFScouter's guidance require.

## Consequences

- A **third egress host** (`ffscouter.com`, after `api.torn.com` and the image CDN of [ADR-008](/torn-efficient/project/decisions/adr-008-torn-image-cdn/)) exists in the network security config and on the [Endpoints used](/torn-efficient/reference/endpoints/) page. It is HTTPS-only with platform trust anchors, like Torn.
- The **FFScouter key** is sent to `ffscouter.com` **only after an explicit opt-in**; the Torn key never leaves `api.torn.com`. `check-key` is the first call so a setup card can say "not registered yet" instead of surfacing an error.
- The feature can be deleted without touching the war window's data flow, the chain schema or any Torn client.
- Premium fields are rendered **only when the API actually returns them**. Verified live: a free key receives `premium_insights_available: true` while `distribution` is `null`, so that boolean must never gate UI.
- No Gradle dependency is added: the client reuses the existing hardened Ktor transport and lenient JSON.

## Alternatives considered

| Option | Why not |
|---|---|
| Deep link to ffscouter.com only | Cheapest, but no inline FF/BS next to the roster — the entire value of the integration. |
| Mirror FFScouter into Room | Persistence buys nothing: estimates change on a scale of days, and it would add a migration plus data at rest. |
| An app-owned key | Explicitly forbidden by FFScouter (key sharing) and would leak one player's quota to everyone. |
| Reuse the Torn key for FFScouter | The original plan, rejected in practice: the user's Torn key is not (and should not be) registered at a third party, and sending it there conflates two credentials. Hence the two-key model. |
| Full FFScouter feature parity (losses, bounties, flights) | Out of scope for a read-only client, and mostly premium-only. |

## References

`core/api/FfScouterApiV1.kt`, `core/api/FfScouterUrl.kt`, `core/data/repo/FfScouterRepository.kt`, `core/api/model/FfScouterModels.kt`, [Endpoints used](/torn-efficient/reference/endpoints/), [Data storage](/torn-efficient/reference/data-storage/).
