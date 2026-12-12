---
title: 'Threading'
description: 'Where coroutines run, how StateFlow + collectAsStateWithLifecycle drives the UI, and where the one justified polling loop lives.'
sidebar:
  label: 'Threading'
  order: 4
---

The app follows a single threading contract: **background work runs on one app-scoped `Dispatchers.IO` scope; the UI observes `StateFlow` with `collectAsStateWithLifecycle()`; and there are no fixed-interval polling loops** — except one, in the faction-war window, that is justified and documented.

## The two scopes

- **App scope** — `ServiceContainer.kt` owns exactly one application-lifetime scope:
  ```kotlin
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  ```
  This is the only `Dispatchers.*` reference in the main source. The rate governor and all API traffic run here, so a crash or cancellation in one request cannot take down unrelated work (`SupervisorJob`). Ktor and Room do their own dispatching internally; this scope just gives them a home.
- **ViewModel scope** — every ViewModel uses `viewModelScope` (tied to the lifecycle owner) for user-facing work. Its state is exposed as a `MutableStateFlow` → public `StateFlow`.

## The UI collection pattern

Screens never touch repositories directly. They collect the ViewModel's `StateFlow` with `collectAsStateWithLifecycle()`:

```kotlin
val uiState by viewModel.uiState.collectAsStateWithLifecycle()
```

`collectAsStateWithLifecycle()` suspends collection when the screen leaves the STARTED state, so a backgrounded tab stops recomposing. The five screens (`StatusScreen`, `EventsScreen`, `ChainScreen`, `SessionScreen`, `FactionWarWindow`) all use this same pattern.

## No polling — except the war window

The standing rule (performance non-negotiable #3) is **no fixed-interval background loops**: refresh is event-driven (user pull, screen open, countdown deadline), and timers are one-shot and deadline-driven (`core/timer/`) — a system clock timer when the phone has a clock app, an exact alarm otherwise — never a loop.

There is exactly **one** polling loop in the app, and it is intentional: `feature/status/FactionWarViewModel.kt` polls the live ranked war **only while the floating war window is open**:

```kotlin
while (isActive) {
    val war = _state.value.detail?.war ?: lastWar ?: return@launch
    if (war.end != null) return@launch                       // war over → stop
    if (war.start != null && war.start > nowSeconds) return@launch  // scheduled, not live
    delay(pollIntervalMs(_state.value.detail))               // adaptive 30 s / 60 s
    if (!_state.value.loading) loadInternal()                // never stack requests
}
```

It is safe because it is **adaptive** (60 s normally, tightened to 30 s when a score reaches ≥90% of the target — matching the API's ~29 s cache floor), **window-scoped** (cancelled when the window closes or the war ends), and **non-stacking** (it checks `loading` before firing so a manual refresh is never doubled). Everything else — background refresh, timers, the 1 Hz display clock in `ui/RememberClock.kt` — is event- or deadline-driven, not a loop.

---

**Related**
- [Architecture → Dependency injection](/torn-efficient/architecture/di/)
- [Reference → Notifications & background work](/torn-efficient/reference/notifications-background-work/)
- [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/)
