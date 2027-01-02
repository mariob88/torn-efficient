---
title: 'Notificaciones y trabajo en segundo plano'
description: 'El ritmo de refresco de WorkManager, los canales de notificación, las alertas solo por transición, el servicio en primer plano del chain watcher, el contrato de enlaces profundos de notificación y cómo los temporizadores de doble toque se convierten en temporizadores del reloj del sistema (con alarmas exactas como respaldo).'
sidebar:
  label: 'Notificaciones y trabajo en segundo plano'
  order: 3
---

La actividad en segundo plano es deliberadamente mínima: **una red de seguridad periódica de WorkManager, refrescos inmediatos de disparo único, notificaciones locales solo por transición, y temporizadores del reloj del sistema guiados por plazos** para las cuentas atrás (con una alarma exacta de disparo único como respaldo en dispositivos sin app de reloj). No hay bucles de sondeo (regla de rendimiento #3) — todo lo que sigue es o dirigido por eventos o una única activación programada. La única excepción deliberada es el **chain watcher**: un bucle de sondeo acotado iniciado por el usuario que solo funciona mientras el usuario vigila una cadena de facción, y baja a ritmo en reposo cuando la cadena termina.

## Refresco en segundo plano (`core/notif/RefreshScheduler.kt`)

| Trabajo | Tipo | Ritmo / política |
|------|------|------------------|
| `torn_periodic_refresh` | Periódico, único | Cada **15 minutos** (mínimo de WorkManager), `KEEP` — la red de seguridad en reposo. |
| `torn_refresh_now` | Disparo único, único | Encolado bajo demanda (tras guardar clave, abrir la app), `REPLACE`. |

`RefreshWorker` no hace nada si no hay clave API configurada; en otro caso refresca la instantánea de estado, evalúa las transiciones de notificación, refresca eventos, actualiza el recuento de eventos no vistos para el punto rojo de la pestaña Social, y — solo mientras hay al menos un aviso de precio de acciones activado — evalúa esos avisos contra una llamada a `torn/stocks` con prioridad `BACKGROUND` — todo a través del [regulador de tasa](/torn-efficient/es/reference/api-client/). `cancel()` (usado por el purgador de datos) limpia ambas piezas de trabajo.

Este ritmo es una decisión ratificada: ver [ADR-004 · Ritmo de refresco fijo](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/).

## Notificaciones locales (`core/notif/NotificationScheduler.kt`)

Las notificaciones disparan en **transiciones**, no en cada refresco — el último estado visto se guarda en el archivo de prefs `torn_notif`:

| Alerta | Clave de prefs | Id de notificación | Dispara cuando | Abre al tocar |
|-------|----------------|--------------------|----------------|---------------|
| Energía llena | `energy_full` | 1001 | La barra de energía pasa de no llena a llena. | Gimnasio |
| Nervio lleno | `nerve_full` | 1002 | La barra de nervio pasa de no llena a llena. | Crímenes |
| Viaje iniciado/llegado | `travel_last` | 2001 | El estado del viaje cambia (se registra la última marca de tiempo). | Viaje |

Dos canales para alertas de estado de juego, creados una vez al arrancar (`NotificationChannels.kt`): `status` (ámbar, `IMPORTANCE_DEFAULT`) y `travel` (carmesí, `IMPORTANCE_HIGH`). Dos más sirven al chain watcher: `chain_watch` (turquesa, prioridad baja — la notificación continua del servicio) y `chain_alerts_v1` (morado, por defecto — alertas por umbrales). Un quinto, `stock_alerts` (verde, por defecto), sirve a los avisos locales de precio objetivo de las acciones. Los colores coinciden con la paleta de la app para que los canales sean distinguibles de un vistazo.

### Avisos de precio de acciones (`core/data/StockAlertEvaluator.kt`)

Los avisos de acciones son **solo por transición**, como las alertas de estado: el evaluador es una función pura — una notificación se dispara solo en el cruce falso → verdadero del umbral, nunca mientras la condición sigue siendo verdadera, y el aviso se rearma automáticamente cuando el precio vuelve a cruzarlo. Crear, editar o reactivar un aviso siembra su estado de cruce con el precio actual, para que un umbral ya cumplido no se dispare de inmediato. La evaluación se ejecuta en los refrescos en primer plano de la pestaña Market y se monta sobre el worker de 15 minutos (una llamada a `torn/stocks`, solo cuando hay avisos activados) — sin bucle de sondeo. Tocar un aviso de acciones lleva directamente a la pantalla de detalle de esa acción mediante el contrato interno `APP_TARGET` de abajo.

### Privacidad en la pantalla de bloqueo (SEC-08)

Cada notificación se construye con el compartido `Notifier.builder()` con **visibilidad privada** más una versión pública genérica: en una pantalla de bloqueo no segura, el usuario solo ve "Torn alert — Unlock to view", nunca valores de energía ni destinos de viaje. Ambas versiones abren `MainActivity`.

## Chain watcher (`core/notif/ChainWatchService.kt`)

El chain watcher es el único bucle de sondeo deliberado de la app: un bucle acotado iniciado por el usuario que solo funciona mientras el usuario vigila una cadena de facción, y baja a ritmo en reposo cuando la cadena termina.

- **Ciclo de vida.** Se inicia/detiene desde la pestaña Cadena (intents `ACTION_START` / `ACTION_STOP` con extras `faction_id` / `interval_ms`). Tipo `dataSync` (`FOREGROUND_SERVICE_DATA_SYNC` en API 34+), `START_STICKY` — si el sistema lo mata y lo reinicia, restaura la vigilancia desde la `chain_state` persistida y continúa.
- **Ritmo.** 15s por defecto (10s / 30s seleccionables); baja a una cadencia en reposo de 30s mientras la facción no tiene cadena; ante `RateLimitException` retrocede 15s → 30s → 60s y muestra una nota de límite de tasa en la interfaz. El poll de cadena es la única petición que salta la caché (siempre envía `timestamp`, según la regla de rendimiento #4).
- **Notificaciones.** La notificación continua del servicio (canal `chain_watch`, turquesa) lleva una acción **Detener** y refleja la cuenta atrás. Las alertas por umbrales (canal `chain_alerts_v1`, morado) disparan con 1:30 / 1:00 / 0:30 restantes y al terminar la cadena (completa frente a abandonada), cada una confirmada con un poll extra antes de disparar; el conjunto de disparadas vive en prefs para que un reinicio de la app a mitad de cadena no pueda doble-alertar. El siguiente umbral también se arma como alarma exacta (`SCHEDULE_EXACT_ALARM`, vía `ChainAlarmReceiver`) para que el poll de confirmación dispare a tiempo en Doze; sin el permiso, se degrada al despertar en proceso del watcher. Quitar la clave de API detiene primero el servicio del watcher antes de borrar los datos locales.
- **Estado.** La facción vigilada, el intervalo de polling, los umbrales disparados y el último id de cadena se persisten todos; el servicio es el único escritor de las columnas de instantánea de `chain_state` (ver [Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)).

La lógica del bucle del watcher es pura y está testeada unitariamente (`ChainWatcher`, `ChainAlertStateMachine` + sus tests en `app/src/test/kotlin/com/torn/efficient/core/data/`); el servicio es solo pegamento Android a su alrededor.

## Enlaces profundos de notificación (contrato de clave de destino)

Las tres alertas de estado de juego son enlaces profundos: al tocar una, `MainActivity` se abre directamente en la página de Torn correspondiente en el [navegador interno](/torn-efficient/es/user-guide/at-a-glance-cards/). El contrato tiene una única fuente de verdad en cada lado:

| Lado | Responsable | Contrato |
|------|-------------|----------|
| Envío | `core/notif/Notifier.kt`, `core/timer/TimerReceiver.kt` | El `PendingIntent` de la notificación lleva el destino como extra de texto `GAME_TARGET_EXTRA` (`com.torn.efficient.extra.GAME_TARGET`). |
| Recepción | `MainActivity` (`launchMode="singleTop"`) | `handleIntent`/`onNewIntent` leen el extra, `GameTarget.fromKey` lo mapea y el host del navegador abre el destino. |

- **Las claves tienen una única fuente.** Los emisores importan `GAME_TARGET_EXTRA` y los valores de `GameTarget.key` (`gym`, `crimes`, `travel`) directamente desde `ui/browser/GameTarget.kt` — una excepción deliberada y solo de texto a la regla de dependencia descendente (ver [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)), por lo que la deriva de claves entre emisor y receptor es imposible.
- **Un segundo contrato, interno.** Los avisos de precio de acciones llevan a un destino *dentro de la app*, no a una página de Torn: el emisor (`StockAlertNotifier`) lleva el `APP_TARGET_EXTRA` de `ui/AppTarget.kt` (`com.torn.efficient.extra.APP_TARGET`, p. ej. `stock:1`), y `MainActivity` lo parsea con la misma regla de parseo total — un valor desconocido o caducado mapea a `null` y la app se abre en su pantalla normal. `AppTarget.fromKey` vive en Kotlin puro precisamente para que el parseo sea total y tenga pruebas unitarias.
- **`fromKey` es total.** Una clave ausente, desconocida o caducada (p. ej. una notificación publicada por una versión anterior de la app cuyo extra sobrevive a la actualización) no mapea a ningún destino: la app se abre en su pantalla normal. Un extra caducado nunca puede bloquear la app.
- **Los códigos de petición siguen siendo el id de notificación** (1001/1002/2001) con `FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT`, por lo que volver a publicar la misma alerta la reemplaza en lugar de acumularse.
- **Los recordatorios de temporizador aún no pasan clave** — no están en el inventario de enlaces, así que abren la app en su pantalla normal. El cableado (`TimerReceiver.EXTRA_TARGET` → `Notifier.builder`) ya acepta una clave para cuando se quiera.

## Temporizadores (`core/timer/TimerService.kt`)

Para las cuentas atrás críticas en tiempo que el usuario ha armado explícitamente (doble toque en una barra, una fila de tiempo de espera, la llegada de un viaje), `TimerService` pide a la **app de reloj del sistema** que cree un temporizador real (`AlarmClock.ACTION_SET_TIMER` con la etiqueta y la duración, `EXTRA_SKIP_UI` para que no se abra nada). El temporizador aparece en Reloj → Temporizador y suena por su cuenta; no necesita ni `POST_NOTIFICATIONS` ni permiso de alarmas exactas.

- **Ruta principal — app de reloj.** Se resuelve a través de `PackageManager` (las entradas `<queries>` de `SET_TIMER`/`DISMISS_TIMER` lo permiten en API 30+). La app también declara el permiso heredado `com.android.alarm.permission.SET_ALARM` (`normal`), que DeskClock de AOSP/LineageOS exige en su actividad `HandleApiCalls`.
- **Respaldo — alarma exacta.** Cuando no se resuelve ninguna app de reloj (o rechaza el intent), `setAlarmClock` arma una alarma de `AlarmManager` de disparo único y `TimerReceiver` publica la notificación cuando suena. Esta ruta necesita `SCHEDULE_EXACT_ALARM`; la app comprueba la disponibilidad y ofrece el enlace profundo a ajustes cuando no está concedida.
- **Disparo único, nunca repetido.** Nada entra en bucle en ninguna de las dos rutas.
- **La cancelación es de mejor esfuerzo.** La API pública no puede enumerar temporizadores de terceros, así que `ACTION_DISMISS_TIMER` (solo etiqueta, sin URI) únicamente descarta temporizadores ya vencidos en DeskClock de AOSP. Por eso los temporizadores armados en la app de reloj pueden sobrevivir a *Quitar clave y datos locales*.

## Resumen de control

| Mecanismo | Controlado por |
|-----------|----------|
| Refresco periódico | Presencia de clave API (el worker no hace nada sin ella). |
| Notificaciones locales | Permiso `POST_NOTIFICATIONS` (Android 13+) + transición que ocurre realmente. |
| Avisos de precio de acciones | `POST_NOTIFICATIONS` (pedido una vez, al crear el primer aviso) + un aviso activado cuyo umbral se cruza en un refresco. |
| Temporizadores de la app de reloj | Una app de reloj que resuelva `AlarmClock.ACTION_SET_TIMER` (DeskClock de AOSP/LineageOS y la mayoría de relojes de fabricantes). |
| Respaldo de alarma exacta | Ninguna app de reloj gestionó el temporizador + permiso `SCHEDULE_EXACT_ALARM` en Android 12+. |
| Chain watcher | El usuario lo inicia desde la pestaña Cadena (necesita clave API + pertenencia a una facción); las alertas por umbrales necesitan además `POST_NOTIFICATIONS`. |

---

**Relacionado**
- [Arquitectura → Hilos](/torn-efficient/es/architecture/threading/)
- [Referencia → Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)
- [Guía de usuario → Notificaciones](/torn-efficient/es/user-guide/notifications/)
- [ADR-004 · Ritmo de refresco fijo](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/)
