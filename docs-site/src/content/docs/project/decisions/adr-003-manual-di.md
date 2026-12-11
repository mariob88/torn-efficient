---
title: 'Manual dependency injection in v0 (ADR-003)'
description: Why v0 wires its services by hand instead of adopting a DI framework.
sidebar: { order: 3, label: 'ADR-003 · Manual dependency injection' }
date: 2026-11-30
status: accepted
---

## Context

The app needs a small set of long-lived services (API client, rate governor, repositories, schedulers) shared across ViewModels and the WorkManager worker. A DI framework (Hilt/Dagger/Koin) would add a compiler plugin, generated code, and a dependency — against the "keep the dependency list short" rule for a v0 that must stay light.

## Decision

v0 uses **manual dependency injection**: a single `ServiceContainer` is created once in `Application.onCreate()` and handed to consumers through accessor functions. No DI framework is used.

## Consequences

- One instance per process, reachable from ViewModels and the WorkManager worker via `ServiceContainer.get()`.
- Zero extra build-time codegen and no new dependency; wiring is visible in one file.
- Trade-off: adding a service means editing the container by hand — acceptable at v0's size, revisited if the graph grows.

## References

`core/di/ServiceContainer.kt`, `TornApp.kt`.
