---
title: 'Reglas de rendimiento'
description: 'Las diez reglas de rendimiento no negociables, cada una emparejada con el antipatrón que previene.'
sidebar:
  label: 'Reglas de rendimiento'
  order: 5
---

Estas diez reglas son **vinculantes para cada feature**. Se destilaron del estudio de Torn PDA — el cliente de referencia con más de 50k usuarios que el propietario considera lento — y se registraron en `docs/performance-pitfalls.md`. Cada regla existe para prevenir un modo de fallo específico y observado. Si un cambio violara una, debe justificarse en el PR (y normalmente no debería fusionarse).

| # | Regla | Antipatrón que previene |
|---|------|--------------------------|
| 1 | La UI se renderiza **al instante desde la caché local**; la red lo refresca en segundo plano (stale-while-revalidate). | Primer pintado bloqueado en un ida-y-vuelta de red; pantallas que giran o se quedan en blanco mientras obtienen datos. |
| 2 | Un único cliente API con **cola de prioridades + coalescencia de peticiones en vuelo + lotes**. | Una FIFO compartida donde una petición lenta bloquea a todas las demás (bloqueo de cola). |
| 3 | **Sin bucles de polling a intervalo fijo.** Refresco guiado por eventos; intervalos adaptativos solo para countdowns conocidos. | La app sin descansar nunca — CPU, batería y presupuesto API quemados continuamente por temporizadores de 1 segundo. |
| 4 | Respetar el límite de tasa de Torn: regulador en cliente (~30 llamadas/min), retroceso ante error, **nunca un bucle de reintento**. | Agotar el presupuesto por clave con reintentos a ciegas y quedarse bloqueado. |
| 5 | **Sin WebView en el bucle central**; render nativo para el núcleo. Un navegador bajo demanda estrictamente acotado podría llegar después (su diseño se publica con la feature de acciones). | Coste de memoria del proceso de render y cargas completas de página donde bastaría un pequeño payload JSON. |
| 6 | Modelar solo los endpoints que usamos. Sin mega-modelos generados. | Inflación binaria/de compilación y invalidación amplia desde archivos de modelos generados de varios megabytes. |
| 7 | Lista de dependencias corta; cada nueva dependencia necesita una justificación escrita. | Coste de arranque, carga de librerías nativas y superficie de cadena de suministro de ~90 dependencias transitivas. |
| 8 | **Sin backend propio**; la app es un cliente delgado y rápido para Torn. | Un salto de red extra y un punto de fallo de terceros entre el usuario y Torn. |
| 9 | Conjunto de features cerrado; las nuevas features necesitan una decisión explícita del propietario. | Dispersión de features donde cada feature añadida publica sus propios temporizadores, almacenamiento y gasto API. |
| 10 | Medir: arranque de la app, huella de memoria, fluidez del scroll. Una feature que regrese estos debe justificarse. | El lento deterioro que nadie nota hasta que la app se siente pesada. |

## Cómo aparecen las reglas en el código

- **Regla 1** → los repositorios exponen `Flow`s de Room y las pantallas renderizan desde ellos ([Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/)).
- **Reglas 2 y 4** → `RateGovernor` (clases de prioridad, coalescencia, regulación por token-bucket) — ver [Cliente API y regulador de tasa](/torn-efficient/es/reference/api-client/).
- **Regla 3** → los únicos bucles son el poll de guerra con ámbito de ventana y el chain watcher iniciado por el usuario (acotado, con ritmo, en reposo cuando la cadena termina); los temporizadores son de disparo único y guiados por plazos — un temporizador de la app de reloj cuando está disponible, un respaldo de alarma exacta en caso contrario ([Threading](/torn-efficient/es/architecture/threading/), [Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)).
- **Regla 5** → sin WebView en v0 en absoluto (ADR-002).
- **Regla 6** → modelos escritos a mano para el puñado de endpoints realmente usados (`core/api/model/`).
- **Regla 7** → la lista de dependencias es corta a propósito y está bloqueada ([Configuración local](/torn-efficient/es/development/local-setup/)).

La evidencia completa — qué hace Torn PDA y por qué cada elección es lenta — está en `docs/performance-pitfalls.md`.

## El presupuesto de polling del chain watcher (las reglas #3/#4 en la práctica)

El chain watcher es el único bucle de polling visible para el usuario en la app, así que tiene un presupuesto explícito (cadencia por defecto de 15 s): poll de cadena **4 req/min** (en reposo: 2), polls de confirmación de umbrales ~0,1, más los refrescos de lista/miembros de la feature de lista de cadena (PRs posteriores). Estado estable ≈ 10–12 req/min frente al tope del regulador de 30/min — un tercio del presupuesto, dejando el resto para todo lo demás.

Dos reglas que sigue el watcher y que conviene destacar:

- **El poll de cadena es la única petición que salta la caché.** Siempre envía `timestamp=now`, porque una cadena de facción cambia cada pocos segundos y una respuesta cacheada de «sin cadena» ocultaría una cadena en curso. Todo lo demás se apoya en la coalescencia natural del regulador y la cadencia de expiración de la caché.
- **Confirmar antes de alertar.** Una alerta por umbral (1:30 / 1:00 / 0:30) nunca dispara con una sola lectura: el watcher se activa en el umbral, ejecuta un poll de confirmación y solo alerta si la lectura fresca sigue coincidiendo. Una réplica rezagada de Torn no puede, por tanto, producir una falsa alarma, y el conjunto de disparadas se persiste para que un reinicio a mitad de cadena no pueda disparar dos veces.

---

**Relacionado**
- [Arquitectura → Invariantes](/torn-efficient/es/architecture/invariants/)
- [Desarrollo → Convenciones](/torn-efficient/es/development/conventions/)
- [Referencia → Cliente API y regulador de tasa](/torn-efficient/es/reference/api-client/)
