---
title: 'Visión general'
description: 'Visión general de la arquitectura: capas, flujo de datos e invariantes clave.'
sidebar:
  label: 'Visión general'
  order: 0
---

torn-efficient es una app Android de módulo único construida sobre un modelo por capas **offline-first**: la UI lee desde una caché local de Room y renderiza al instante, mientras que la red solo rellena esa caché en segundo plano. No hay ningún WebView en el bucle central — cada pantalla es Compose nativo.

```mermaid
flowchart TD
    subgraph UI["ui/* — pantallas Compose"]
        S[Componentes UI]
    end
    subgraph FEAT["feature/* — ViewModels, UiState, acciones de usuario"]
        VM[ViewModels]
    end
    subgraph CORE["core/"]
        subgraph DATA["core/data — Repositorios → Flows de Room"]
            REPO[Repositorios]
        end
        DB[(caché Room)]
        subgraph API["core/api — RateGovernor → Ktor"]
            GOV[RateGovernor / cliente Ktor]
        end
    end
    TORN[Torn API]

    S -->|"observa StateFlow"| VM
    VM -->|"llamadas a observe()"| REPO
    REPO -.->|"lee (Flow)"| DB
    REPO -->|"refresh() escribe"| DB
    REPO -->|"getStatus() etc."| GOV
    GOV -->|"HTTPS"| TORN
```

## Capas

| Capa | Paquetes | Responsabilidad |
|------|----------|-----------------|
| **UI** | `ui/*` | Pantallas Compose, componentes compartidos, tema. Renderiza estado, no contiene lógica de negocio. |
| **Feature** | `feature/*` | Un ViewModel + `UiState` por pantalla de feature; convierte acciones de usuario en llamadas a repositorios. |
| **Core — data** | `core/data` | Repositorios que tratan Room como la fuente de verdad para la UI y lo rellenan desde la API. |
| **Core — api** | `core/api` | El cliente Ktor, el regulador de tasa, el mapeo de errores y la decodificación JSON tolerante. |
| **Core — model** | `core/model` | Tipos de dominio libres de Android y helpers puros de reglas de juego (totalmente testeables). |
| **Core — di** | `core/di` | Cableado manual de todos los servicios en un solo lugar (`ServiceContainer`). |
| **Plataforma** | Room, Ktor, WorkManager, AlarmManager, app de reloj del sistema | Persistencia, red, refresco en segundo plano, temporizadores (temporizadores de la app de reloj, respaldo de alarma exacta). |

La dirección de dependencias estrictamente descendente: `ui` → `feature` → `core` → librerías de plataforma. Nada por debajo de la capa feature importa Compose ni tipos de UI de Android, y eso es lo que mantiene las reglas de juego y la capa API testeables en JVM. Una excepción deliberada: los emisores de notificaciones (`core/notif`, `core/timer`) importan la constante de texto `GAME_TARGET_EXTRA` desde `ui/browser/GameTarget.kt` para que los enlaces profundos de notificación y el navegador interno compartan una única fuente de claves — es un `const val`, no un tipo de UI, así que el invariante de testabilidad en JVM no se ve afectado. Ver [Referencia → Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/).

## Invariantes clave

La lista corta (cada una con su justificación): **núcleo nativo** — sin WebView en la ruta crítica; **API de solo lectura** — la app lee y enlaza a Torn, nunca actúa; **un único almacén Room** con migraciones destructivas; **sin backend propio**; **DI manual** en v0; **cadencia de refresco fija** (sin bucles de polling a intervalo fijo); y **decodificación tolerante** para que un cambio silencioso de la API no crashee una decodificación. Ver [Invariantes](/torn-efficient/es/architecture/invariants/) para la lista completa con enlaces a la decisión que justifica cada una.

---

**Relacionado**
- [Arquitectura → Flujo offline-first](/torn-efficient/es/architecture/offline-first/)
- [Arquitectura → Mapa de módulos](/torn-efficient/es/architecture/module-map/)
- [Referencia → Cliente API y regulador de tasa](/torn-efficient/es/reference/api-client/)
