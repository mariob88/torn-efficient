---
title: 'Inyección de dependencias'
description: 'Cómo los servicios se cablean a mano en ServiceContainer, por qué no hay un framework de DI en v0 y cómo añadir un repositorio.'
sidebar:
  label: 'Inyección de dependencias'
  order: 3
---

En esta app **no hay Hilt, Dagger ni Koin**. Todos los servicios se construyen una sola vez, a mano, en `core/di/ServiceContainer.kt`, y se entregan a través de métodos de acceso. Esta es una decisión deliberada de v0 — ver [ADR-003 · Inyección de dependencias manual](/torn-efficient/es/project/decisions/adr-003-manual-di/) para la justificación (la generación de código en tiempo de compilación y las dependencias adicionales de un framework de DI no compensan mientras el grafo de objetos sea tan pequeño).

## El ciclo de vida

```mermaid
flowchart TD
    APP["TornApp.onCreate()<br/>(once per process)"] --> INIT["ServiceContainer.init(context)<br/>double-checked, idempotent"]
    INIT --> BUILD["builds: DB, RateGovernor, Ktor client,<br/>API, repositories, schedulers, purger"]
    VM[ViewModels] --> GET["ServiceContainer.get()<br/>(accessors)"]
    WM[WorkManager worker] --> GET
```

- **Una instancia por proceso.** `init()` usa doble comprobación y es idempotente; `get()` lanza un error claro si se llama antes de la inicialización. La crea `TornApp` y es alcanzable desde cada ViewModel y el worker de WorkManager mediante `ServiceContainer.get()`.
- **Un único scope de coroutines con ámbito de app** vive aquí: `CoroutineScope(SupervisorJob() + Dispatchers.IO)`. Todo el trabajo en segundo plano (el regulador de tasa, las llamadas a la API) se ejecuta sobre él. Los ViewModels usan su propio `viewModelScope`; solo este contenedor posee el scope de vida de la aplicación. Ver [Threading](/torn-efficient/es/architecture/threading/).

## Cómo añadir un repositorio

1. Crea la clase en `core/data/repo/` recibiendo sus dependencias (la API y/o un DAO) como parámetros del constructor — nunca las construyas dentro.
2. Añade un campo `private val myRepository = MyRepository(api, database.myDao())` en `ServiceContainer`, ordenado después de las dependencias que usa.
3. Expónlo con un método de acceso: `fun myRepository(): MyRepository = myRepository`.
4. En el ViewModel del feature, obténlo desde el `ServiceContainer` pasado (o `ServiceContainer.get()` para el worker).

Ese es todo el cambio — un archivo más tu nueva clase. Si añadir un servicio empieza a tocar más de eso, detente y repiensa: el grafo debe permanecer lo bastante pequeño como para leerse de una sentada.

## Cómo añadir un servicio de otro tipo

El mismo patrón aplica a cualquier cosa de larga duración (un planificador, un servicio de temporizadores, un cliente API). `LocalDataPurger` muestra cómo se componen los servicios transversales: se construye a partir de lambdas que cierran sobre los demás servicios (`clearStatus`, `cancelRefresh`, …), de modo que «eliminar la clave» borra todas las pistas locales con una sola llamada sin que el purger necesite conocer el interior de cada servicio.

---

**Relacionado**
- [Arquitectura → Mapa de módulos](/torn-efficient/es/architecture/module-map/)
- [Arquitectura → Threading](/torn-efficient/es/architecture/threading/)
- [ADR-003 · Inyección de dependencias manual](/torn-efficient/es/project/decisions/adr-003-manual-di/)
