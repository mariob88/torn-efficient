---
title: 'Dependency injection'
description: 'How services are wired by hand in ServiceContainer, why there is no DI framework in v0, and how to add a repository.'
sidebar:
  label: 'Dependency injection'
  order: 3
---

There is **no Hilt, Dagger, or Koin** in this app. All services are constructed once, by hand, in `core/di/ServiceContainer.kt`, and handed out through accessor methods. This is a deliberate v0 decision — see [ADR-003 · Manual dependency injection](/torn-efficient/project/decisions/adr-003-manual-di/) for the rationale (a DI framework's compile-time codegen and added dependencies are not worth it while the object graph is this small).

## The lifecycle

```
TornApp.onCreate()  ──▶  ServiceContainer.init(context)      // once per process
                                   │
                                   ▼
              builds: DB, RateGovernor, Ktor client, API,
                      repositories, schedulers, purger
                                   │
        ViewModels + WorkManager worker ──▶  ServiceContainer.get()  (accessors)
```

- **One instance per process.** `init()` is double-checked and idempotent; `get()` throws a clear error if called before init. It is created by `TornApp` and reachable from every ViewModel and the WorkManager worker via `ServiceContainer.get()`.
- **A single app-scoped coroutine scope** lives here: `CoroutineScope(SupervisorJob() + Dispatchers.IO)`. All background work (the rate governor, API calls) runs on it. ViewModels use their own `viewModelScope`; only this container owns the application-lifetime scope. See [Threading](/torn-efficient/threading/).

## How to add a repository

1. Create the class in `core/data/repo/` taking its dependencies (the API and/or a DAO) as constructor parameters — never build them inside.
2. Add a `private val myRepository = MyRepository(api, database.myDao())` field in `ServiceContainer`, ordered after the dependencies it uses.
3. Expose it with an accessor: `fun myRepository(): MyRepository = myRepository`.
4. In the feature's ViewModel, obtain it from the passed `ServiceContainer` (or `ServiceContainer.get()` for the worker).

That is the whole change — one file plus your new class. If adding a service starts touching more than that, stop and reconsider: the graph is meant to stay small enough to read in one sitting.

## How to add a service of a different kind

The same pattern applies to anything long-lived (a scheduler, a timer service, an API client). The `LocalDataPurger` shows how cross-cutting services are composed: it is built from lambdas that close over the other services (`clearStatus`, `cancelRefresh`, …), so "remove key" wipes every local trace in one call without the purger needing to know each service's internals.

---

**Related**
- [Architecture → Module map](/torn-efficient/architecture/module-map/)
- [Architecture → Threading](/torn-efficient/threading/)
- [ADR-003 · Manual dependency injection](/torn-efficient/project/decisions/adr-003-manual-di/)
