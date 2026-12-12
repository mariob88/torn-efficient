---
title: 'Threading'
description: 'Dónde corren las coroutines, cómo StateFlow + collectAsStateWithLifecycle impulsa la UI y dónde vive el único bucle de polling justificado.'
sidebar:
  label: 'Threading'
  order: 4
---

La app sigue un único contrato de threading: **el trabajo en segundo plano corre sobre un único scope `Dispatchers.IO` con ámbito de app; la UI observa `StateFlow` con `collectAsStateWithLifecycle()`; y no hay bucles de polling a intervalo fijo** — salvo uno, en la ventana de guerra de facción, que está justificado y documentado.

## Los dos scopes

- **Scope de app** — `ServiceContainer.kt` posee exactamente un scope de vida de aplicación:
  ```kotlin
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  ```
  Esta es la única referencia a `Dispatchers.*` en las fuentes principales. El regulador de tasa y todo el tráfico API corren aquí, de modo que un crash o cancelación en una petición no puede tumbar trabajo sin relación (`SupervisorJob`). Ktor y Room hacen su propio despacho internamente; este scope solo les da un hogar.
- **Scope de ViewModel** — cada ViewModel usa `viewModelScope` (ligado al propietario del ciclo de vida) para el trabajo orientado al usuario. Su estado se expone como `MutableStateFlow` → `StateFlow` pública.

## El patrón de colección de la UI

Las pantallas nunca tocan repositorios directamente. Recogen el `StateFlow` del ViewModel con `collectAsStateWithLifecycle()`:

```kotlin
val uiState by viewModel.uiState.collectAsStateWithLifecycle()
```

`collectAsStateWithLifecycle()` suspende la colección cuando la pantalla sale del estado STARTED, de modo que una pestaña en segundo plano deja de recomponer. Las cinco pantallas (`StatusScreen`, `EventsScreen`, `ChainScreen`, `SessionScreen`, `FactionWarWindow`) usan todas este mismo patrón.

## Sin polling — salvo la ventana de guerra

La regla permanente (no negociable de rendimiento #3) es **sin bucles en segundo plano a intervalo fijo**: el refresco es guiado por eventos (pull del usuario, apertura de pantalla, plazo límite del countdown), y los temporizadores son de disparo único y guiados por plazos (`core/timer/`) — un temporizador de la app de reloj cuando el teléfono tiene una, una alarma exacta en caso contrario —, nunca un bucle.

Hay exactamente **un** bucle de polling en la app, y es intencional: `feature/status/FactionWarViewModel.kt` hace polling de la guerra clasificatoria en vivo **solo mientras la ventana flotante de guerra está abierta**:

```kotlin
while (isActive) {
    val war = _state.value.detail?.war ?: lastWar ?: return@launch
    if (war.end != null) return@launch                       // war over → stop
    if (war.start != null && war.start > nowSeconds) return@launch  // scheduled, not live
    delay(pollIntervalMs(_state.value.detail))               // adaptive 30 s / 60 s
    if (!_state.value.loading) loadInternal()                // never stack requests
}
```

Es seguro porque es **adaptativo** (60 s normalmente, ajustado a 30 s cuando una puntuación alcanza ≥90% del objetivo — coincidiendo con el suelo de caché de ~29 s de la API), **con ámbito de ventana** (se cancela cuando la ventana se cierra o la guerra termina) y **sin apilamiento** (comprueba `loading` antes de dispararse para que un refresco manual nunca se duplique). Todo lo demás — el refresco en segundo plano, los temporizadores, el reloj de pantalla a 1 Hz en `ui/RememberClock.kt` — es guiado por eventos o plazos, no un bucle.

---

**Relacionado**
- [Arquitectura → Inyección de dependencias](/torn-efficient/es/architecture/di/)
- [Referencia → Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)
- [ADR-004 · Cadencia de refresco fija](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/)
