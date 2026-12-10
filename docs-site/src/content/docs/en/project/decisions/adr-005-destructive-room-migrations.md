---
title: 'Destructive Room migrations (ADR-005)'
description: Why v0 wipes the local database on schema change instead of migrating row-by-row.
sidebar: { order: 5, label: 'ADR-005 · Destructive Room migrations' }
date: 2026-11-30
status: accepted
---

## Context

The app caches Torn data in a single Room database (`torn.db`). Early on the schema is expected to change often as features land. Writing and testing row-by-row `Migration` objects for every bump would add work before the data model is stable, and the cached data is disposable — it can be refetched from the API.

## Decision

The Room builder uses **`fallbackToDestructiveMigration()`** unconditionally: on any schema version change that has no explicit migration, Room drops and recreates the tables rather than crashing.

## Consequences

- Schema evolution in v0 is cheap and safe — a bad migration cannot brick launch.
- Trade-off: an app update can wipe cached status/events/chain data, which the user sees as an empty screen that refills on the next refresh. This is documented as a known limitation (see FAQ "why is my cache gone after an update").
- If data ever becomes worth preserving, this ADR is superseded by a new one introducing real migrations.

## References

`core/data/db/TornDatabase.kt`.
