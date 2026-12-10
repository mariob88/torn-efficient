---
title: 'Fixed refresh cadence (ADR-004)'
description: How background refresh is scheduled — a single 15-minute WorkManager safety net, not fixed timers.
sidebar: { order: 4, label: 'ADR-004 · Fixed refresh cadence' }
date: 2026-11-30
status: accepted
---

## Context

Torn PDA's slowness comes in part from constant polling loops that keep the app busy and burn API budget. The performance rules forbid fixed-interval background loops, so refresh must be event-driven with a safety net — but the safety net still needs a concrete cadence and a single mechanism.

## Decision

Background refresh is **one WorkManager periodic job at a 15-minute minimum interval** (the platform floor), plus an optional one-shot "refresh now" for opportunistic moments (after key save, app open). There are no 1-second loops and no per-feature timers in the background path.

## Consequences

- The worker self-gates on "has API key", so it is a no-op until sign-in.
- Refresh stays event-driven in the foreground (pull-to-refresh, screen open, countdown expiry); WorkManager only backfills while idle.
- A single named job (`torn_periodic_refresh`) means there is exactly one thing to reason about when tuning cadence or battery impact.

## References

`core/notif/RefreshScheduler.kt`, `core/api/RateGovernor.kt`, Performance rules.
