---
title: 'Read-only API premise (ADR-007)'
description: Why torn-efficient assumes the Torn API is read-only and what that rules out.
sidebar: { order: 7, label: 'ADR-007 · Read-only API premise' }
date: 2026-11-30
status: accepted
---

## Context

The entire architecture rests on one assumption about the Torn API: that it is **read-centric by design**. Torn keeps write operations off the public API (anti-automation), so a client built on `api.torn.com` can fetch state but not mutate the game. This premise was verified against the official OpenAPI specification rather than assumed.

## Decision

torn-efficient treats the Torn API as **read-only** and builds its invariants around that: no DOM reading, no scraping, no POST to torn.com, no automation. Any capability the API cannot provide read-only is out of scope for the native core.

- **Verified premise (OpenAPI 6.23.0):** 249 paths, **0 write operations**. Re-verify the spec version before relying on this count — Torn may add or remove endpoints between releases.

## Consequences

- The native core is a thin, fast, read-only client; there is no backend and no way for the app to act in-game through the API.
- In-game actions require the v1 on-demand browser (a separate feature), not the API — so they are never part of the read-only core.
- "No automation / no DOM reading" is a hard boundary, not a preference; it is listed as *never* on the Roadmap.

## References

`core/api/TornApiV2.kt`, `core/api/RateGovernor.kt`, Performance rules, Roadmap & scope.
