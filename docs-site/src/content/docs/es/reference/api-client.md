---
title: 'Cliente API y regulador'
description: 'Configuración del cliente Ktor, clases de prioridad de RateGovernor, coalescing y backoff.'
sidebar:
  label: 'Cliente API y regulador'
  order: 0
---

> **Nota:** Esta página es un marcador de posición. Contenido completo en Fase 3.

## Cliente API

La app usa **Ktor + OkHttp + kotlinx.serialization** (sin Retrofit).

### `TornApiService`
- Generado desde especificación OpenAPI 6.23.0
- 249 paths, **0 operaciones de escritura** — solo lectura por diseño
- Decodificación tolerante: campos desconocidos ignorados, campos faltantes con default

### `RateGovernor` (`core/api/RateGovernor.kt`)

Impone **15 llamadas/minuto** con:

| Prioridad | Caso de uso | Comportamiento |
|-----------|-------------|----------------|
| `CRITICAL` | Refresh iniciado por usuario | Inmediato, salta la cola |
| `HIGH` | Cambio de pestaña, pull-to-refresh | Encolado al frente |
| `NORMAL` | Refresh periódico en background | Encolado al final |
| `LOW` | Prefetch, no esencial | Coalescido, retrasado |

**Coalescing**: Peticiones en vuelo para mismo endpoint se deduplican.
**Backoff**: Exponencial en 429/5xx, máx 60s.

---

**Relacionado**
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)
- [Referencia → Endpoints de Torn usados](/torn-efficient/es/reference/endpoints/)
- [Proyecto → Decisiones → Premisa API solo lectura](/torn-efficient/es/project/decisions/#read-only-api-premise)