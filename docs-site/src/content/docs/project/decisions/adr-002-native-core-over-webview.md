---
title: 'Native core over WebView (ADR-002)'
description: Why torn-efficient renders natively and keeps the WebView out of the core loop.
sidebar: { order: 2, label: 'ADR-002 · Native core over WebView' }
date: 2026-11-30
status: accepted
---

## Context

Torn is a browser game with a read-centric API, and the reference client (Torn PDA) is slow largely because every screen is a page load backed by a large number of live WebViews. The implementation options were weighed as three approaches: **(A)** a native Kotlin client talking only to the Torn API; **(B)** a WebView-first wrapper around torn.com; **(C)** a hybrid that mixes both for different screens.

## Decision

v0 is approach **A**: a native Kotlin client that talks only to `api.torn.com` for data (and to `profileimages.torn.com` for player pictures — see [ADR-008](/torn-efficient/project/decisions/adr-008-torn-image-cdn/)) and renders every screen from the local Room cache. A single on-demand WebView is allowed from v1 onward, but it never enters the startup path or the core loop.

## Consequences

- The UI renders instantly from Room; there are no renderer processes, page loads, Firebase, or backend (see Performance rules).
- Some in-game actions have no read-only API endpoint, so they cannot ship until the v1 on-demand browser exists — that work is tracked separately and not part of v0.
- The WebView, when it arrives, is a *door* (a scoped, on-demand view) rather than a *room*; its design and hard limits are documented when the feature lands.

## References

`core/api/TornApiV2.kt`, `feature/status/StatusScreen.kt`, Performance rules, Roadmap & scope.

The phase-by-phase implementation plan for the v1 on-demand browser (including the verified URL registry and the acceptance matrix) is kept in the repo at [`docs/actions-implementation.md`](https://github.com/mariob88/torn-efficient/blob/develop/docs/actions-implementation.md).
