---
title: 'Cliente API y regulador de tasa'
description: 'Configuración del cliente Ktor, clases de prioridad de RateGovernor, coalescing, ritmo y manejo de errores.'
sidebar:
  label: 'Cliente API y regulador de tasa'
  order: 0
---

Todo el tráfico a Torn pasa por un único cliente Ktor endurecido (motor OkHttp) y un único `RateGovernor`. No hay Retrofit — las peticiones se construyen a mano para que la clave, la URL y el manejo de errores permanezcan centralizados. La lista completa de endpoints está en [Endpoints de Torn usados](/torn-efficient/es/reference/endpoints/).

## El transporte (`core/api/TornHttp.kt`)

- Un `HttpClient` compartido, creado una vez por `ServiceContainer` y reutilizado por el tráfico de estado y foros.
- User-Agent: `torn-efficient/<version> (Kotlin)`.
- Timeouts: 10 s de conexión, 20 s de lectura/escritura.
- `expectSuccess = false` — el cliente nunca lanza excepciones ante no-2xx, así que el manejo de errores es explícito en `TornRequester.kt` en lugar de estar oculto en Ktor.

## El regulador de tasa (`core/api/RateGovernor.kt`)

Una sola coroutine de worker drena una **cola de prioridad** y regula las llamadas con un intervalo de tipo token-bucket. Implementa a la vez tres de los requisitos no negociables de rendimiento (sin bloqueo head-of-line, coalescing de peticiones en vuelo, tope duro de tasa).

### Clases de prioridad

`enum class ApiPriority { CHAIN, USER, COOLDOWN, BACKGROUND }` — el ordinal menor se atiende primero:

| Prioridad | Caso de uso | Comportamiento |
|-----------|-------------|----------------|
| `CHAIN` | Polls del chain watcher (cadena de facción, polls de confirmación, cuenta atrás del hospital) | Máxima prioridad — una cuenta atrás de cadena en curso nunca debe quedar bloqueada detrás de nada. |
| `USER` | Iniciado por el usuario (pull-to-refresh, abrir pantalla, validación de clave) | Salta la cola — adelanta al trabajo en background. |
| `COOLDOWN` | Background crítico en el tiempo (polling de guerra en vivo, plazos de viaje/energía) | Se atiende antes que background, después que las acciones del usuario. |
| `BACKGROUND` | Sincronización oportunista (refresco de WorkManager) | Encolada detrás de las otras tres. |

### Ritmo — ~30 llamadas/minuto

`DEFAULT_CALLS_PER_MINUTE = 30` (sigue siendo el 30 % del límite de 100/min por clave de Torn; el resto de features de la app guardan su parte). El worker espera hasta que al menos `60_000 / callsPerMinute` ms hayan transcurrido desde la última llamada antes de ejecutar la siguiente. Cuando está inactivo bloquea en un canal confluente — **sin bucle ocupado, sin temporizador de 1 segundo**.

### Bypass urgente (`enqueueUrgent`)

`enqueueUrgent` ejecuta un bloque de inmediato, saltándose la espera de ritmo, protegido por un mutex para que como máximo se ejecute una llamada urgente a la vez. Es la vía de escape para comprobaciones críticas en el tiempo que no deben quedarse detrás del intervalo de ritmo; los polls del chain watcher, en cambio, usan la cola de prioridad `CHAIN` (máxima prioridad, con ritmo en el mismo tope de 30/min).

### Coalescing

Las llamadas concurrentes que comparten una `key` de coalescing (p. ej. `"status"`, `"rankedwar:<id>"`) se colapsan en una única ejecución: el primer llamador ejecuta y los demás esperan su resultado vía un `CompletableDeferred`. Esto significa que un pull del usuario y el refresco en background disparados en el mismo instante cuestan una llamada a la API, no dos.

### Qué pasa con un 429

**No hay reintento/backoff automático** en el regulador — deliberadamente. Un `429` del servidor se manifiesta como `RateLimitException` al llamador (mapeado en `TornRequester.kt`), y el llamador decide qué hacer. El único control de tasa es el ritmo en cliente más el orden por prioridad; esto mantiene la app como un consumidor bien comportado en lugar de algo que martillea un límite que acaba de alcanzar.

## Manejo de errores

- **Transporte** — `TornRequester.kt` / `request()` en `TornApiV2.kt`: HTTP 429 → `RateLimitException`; otros no-2xx → `NetworkException`; los timeouts se envuelven para que la URL nunca aparezca en el mensaje (`TornUrl.redactCause`, SEC-01).
- **Errores de cuerpo** — Torn reporta muchos errores con HTTP 200, así que el cuerpo se inspecciona antes de decodificar. `TornApiErrors.kt` mapea los códigos de error del cuerpo a una jerarquía sellada `ApiException`: clave inválida, límite de tasa, nivel de acceso, límite diario o un error genérico de API.
- **Strings de UI** — `ErrorMessages.kt` (SEC-12) convierte cada excepción en un mensaje seguro para el usuario; las excepciones desconocidas producen una cadena genérica y solo se registra el nombre de la clase. Ningún detalle interno filtra a la UI.

## Decodificación tolerante

`TornJson.kt` configura kotlinx.serialization para tolerar campos desconocidos y dar default a los faltantes, de modo que un cambio silencioso en Torn degrada con gracia en lugar de crashear una decodificación. Ver [Invariantes → Decodificación tolerante](/torn-efficient/es/architecture/invariants/).

---

**Relacionado**
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)
- [Referencia → Endpoints de Torn usados](/torn-efficient/es/reference/endpoints/)
- [Proyecto → Decisiones (ADR)](/torn-efficient/es/project/decisions/)
- [ADR-007 · Premisa de API de solo lectura](/torn-efficient/es/project/decisions/adr-007-read-only-api-premise/)
