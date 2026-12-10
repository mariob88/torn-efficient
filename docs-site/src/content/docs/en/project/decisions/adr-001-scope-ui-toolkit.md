---
title: 'v0 scope & Jetpack Compose (ADR-001)'
description: Owner-ratified v0 feature scope and the decision to build the UI in Jetpack Compose.
sidebar: { order: 1, label: 'ADR-001 · v0 scope & Jetpack Compose' }
date: 2026-11-30
status: accepted
---

## Context

torn-efficient is a fluid, light Android client for the Torn browser game. The owner needed to fix what ships in v0 before any architecture could be settled, and to pick the UI toolkit so the rendering model (native vs WebView) had a concrete target. The reference client, Torn PDA, was the feature menu but not a commitment — the owner had to choose which use cases were actually in scope.

## Decision

Ratified by the owner on 2026-11-30:

- **v0 is read-only.** It ships the P0 core loop (quick status, faction war, events & forums, chain) plus two P1 differentiators: **chaining targets** and **hospital/jail quick view**. No in-game actions in v0 — action endpoints are researched for a later release.
- **UI toolkit is Jetpack Compose.** All screens are native Compose, rendered from the local cache.

## Consequences

- The app has no WebView at all in v0, so the UI renders instantly from Room and there is no renderer-process cost (see ADR-002).
- The closed feature set keeps startup, memory, and API budget small; new features require an explicit owner decision (Roadmap & scope).
- Compose means a single declarative rendering path — theme, dark mode, and animation scaling are all driven from one place.

## References

`feature/status/StatusScreen.kt`, `ui/AppRoot.kt`, Roadmap & scope.
