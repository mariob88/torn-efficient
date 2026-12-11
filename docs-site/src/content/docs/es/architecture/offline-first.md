---
title: 'Flujo de datos offline-first'
description: 'Cómo las pantallas se renderizan al instante desde Room y cómo un refresco completa la caché sin bloquear la UI.'
sidebar:
  label: 'Flujo de datos offline-first'
  order: 1
---

La regla central (no negociable de rendimiento #1): **la UI se renderiza al instante desde la caché local; la red solo refresca esa caché en segundo plano.** Esto es stale-while-revalidate — una pantalla nunca espera a la red para el primer pintado, y un refresco lento o fallido nunca deja en blanco lo que ya está en pantalla.

## La ruta de lectura: Pantalla → ViewModel → Repositorio → Room Flow

```mermaid
flowchart LR
    DAO["Room DAO<br/>Flow over cached row"] --> REPO["Repository.observe()"]
    REPO --> VM["ViewModel<br/>collects into StateFlow&lt;UiState&gt;"]
    VM -->|"collectAsStateWithLifecycle()"| SCREEN["Compose screen"]
    SCREEN -.->|"user actions"| VM
```

Cada feature tiene un repositorio cuyo `observe()` devuelve un `Flow` sobre la fila en caché de Room. El ViewModel recoge ese flujo en un `StateFlow<UiState>`; la pantalla Compose recoge el estado con `collectAsStateWithLifecycle()`. Como la fuente es una lectura de base de datos local, el primer pintado ocurre en milisegundos y **sin red alguna** — la app funciona totalmente offline a partir del último refresco.

Ejemplo: `core/data/repo/StatusRepository.kt` expone `observe(): Flow<UserStatus?>` directamente desde `dao.observe()`; `feature/status/StatusViewModel.kt` lo convierte en un `StatusUiState` sellado; `feature/status/StatusScreen.kt` lo recoge.

## La ruta de escritura: refresh() → RateGovernor → Ktor → escritura en Room

Un refresco (pull del usuario, apertura de pantalla o la cadencia en segundo plano) pasa por la capa API y escribe hasta la caché:

```mermaid
flowchart TD
    R0["refresh triggered: pull / screen open / background cadence"] --> A1["1. api.getStatus() — one combined user call"]
    A1 --> RG["RateGovernor<br/>priority + coalescing + pacing"]
    RG --> KTOR[Ktor client]
    KTOR --> TORN[Torn API]
    A1 --> A2["2. cold start: upsert base snapshot immediately"]
    A1 --> A3["3. enrich (best-effort): ranked war, education course name"]
    A2 --> A4["4. dao.upsert(full snapshot) — Room write invalidates the Flow"]
    A3 --> A4
```

Dos propiedades importan aquí:

- **Escritura a través en el refresco.** El repositorio escribe los datos obtenidos en Room; el mismo `Flow` que la UI ya observa entonces emite, de modo que la pantalla se actualiza sin cableado extra. Ver `StatusRepository.refresh()`.
- **El enriquecimiento es a mejor esfuerzo y nunca bloquea el primer pintado.** Un refresco de estado hace una llamada combinada `user` y luego dos llamadas opcionales de enriquecimiento (la guerra clasificatoria de la facción, el nombre del curso de educación). Cada enriquecimiento está envuelto en `runCatching { … }.getOrNull()` — una selección ausente o una llamada fallida simplemente deja esa tarjeta oculta en lugar de fallar toda la instantánea. En un arranque en frío, la instantánea base se escribe en Room *antes* del enriquecimiento para que el primer pintado nunca espere gasto extra de API.

## Por qué esta forma

- **UI instantánea y capaz de offline** gratis: las lecturas son locales, las escrituras son en segundo plano.
- **Sin bloqueo de cola**: cada petición pasa por un único regulador de tasa con clases de prioridad y coalescencia de peticiones en vuelo, no por una FIFO compartida (ver [Cliente API y regulador de tasa](/torn-efficient/es/reference/api-client/)).
- **Una única fuente de verdad por feature** — la fila de Room — de modo que no hay divergencia entre «lo que muestra la pantalla» y «lo que guarda la caché».

La cadencia en segundo plano que dispara estos refrescos cuando el usuario no está mirando es una única red de seguridad de WorkManager cada 15 minutos, no un bucle de polling — ver [Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/) y [ADR-004 · Cadencia de refresco fija](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/).

---

**Relacionado**
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)
- [Referencia → Cliente API y regulador de tasa](/torn-efficient/es/reference/api-client/)
- [Referencia → Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)
