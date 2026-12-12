---
title: 'Notificaciones y trabajo en segundo plano'
description: 'El ritmo de refresco de WorkManager, los dos canales de notificación, las alertas solo por transición y cómo los temporizadores de doble toque se convierten en temporizadores del reloj del sistema (con alarmas exactas como respaldo).'
sidebar:
  label: 'Notificaciones y trabajo en segundo plano'
  order: 3
---

La actividad en segundo plano es deliberadamente mínima: **una red de seguridad periódica de WorkManager, refrescos inmediatos de disparo único, notificaciones locales solo por transición, y temporizadores del reloj del sistema guiados por plazos** para las cuentas atrás (con una alarma exacta de disparo único como respaldo en dispositivos sin app de reloj). No hay bucles de sondeo (regla de rendimiento #3) — todo lo que sigue es o dirigido por eventos o una única activación programada.

## Refresco en segundo plano (`core/notif/RefreshScheduler.kt`)

| Trabajo | Tipo | Ritmo / política |
|------|------|------------------|
| `torn_periodic_refresh` | Periódico, único | Cada **15 minutos** (mínimo de WorkManager), `KEEP` — la red de seguridad en reposo. |
| `torn_refresh_now` | Disparo único, único | Encolado bajo demanda (tras guardar clave, abrir la app), `REPLACE`. |

`RefreshWorker` no hace nada si no hay clave API configurada; en otro caso refresca la instantánea de estado, evalúa las transiciones de notificación y refresca eventos — todo a través del [regulador de tasa](/torn-efficient/es/reference/api-client/) con prioridad `BACKGROUND`. `cancel()` (usado por el purgador de datos) limpia ambas piezas de trabajo.

Este ritmo es una decisión ratificada: ver [ADR-004 · Ritmo de refresco fijo](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/).

## Notificaciones locales (`core/notif/NotificationScheduler.kt`)

Las notificaciones disparan en **transiciones**, no en cada refresco — el último estado visto se guarda en el archivo de prefs `torn_notif`:

| Alerta | Clave de prefs | Id de notificación | Dispara cuando |
|-------|-----------|-----------------|------------|
| Energía llena | `energy_full` | 1001 | La barra de energía pasa de no llena a llena. |
| Nervio lleno | `nerve_full` | 1002 | La barra de nervio pasa de no llena a llena. |
| Viaje iniciado/llegado | `travel_last` | 2001 | El estado del viaje cambia (se registra la última marca de tiempo). |

Solo dos canales, creados una vez al arrancar (`NotificationChannels.kt`): `status` (ámbar, `IMPORTANCE_DEFAULT`) y `travel` (carmesí, `IMPORTANCE_HIGH`). Los colores coinciden con la paleta de la app para que ambos sean distinguibles de un vistazo.

### Privacidad en la pantalla de bloqueo (SEC-08)

Cada notificación se construye con el compartido `Notifier.builder()` con **visibilidad privada** más una versión pública genérica: en una pantalla de bloqueo no segura, el usuario solo ve "Torn alert — Unlock to view", nunca valores de energía ni destinos de viaje. Ambas versiones abren `MainActivity`.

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
| Temporizadores de la app de reloj | Una app de reloj que resuelva `AlarmClock.ACTION_SET_TIMER` (DeskClock de AOSP/LineageOS y la mayoría de relojes de fabricantes). |
| Respaldo de alarma exacta | Ninguna app de reloj gestionó el temporizador + permiso `SCHEDULE_EXACT_ALARM` en Android 12+. |

---

**Relacionado**
- [Arquitectura → Hilos](/torn-efficient/es/architecture/threading/)
- [Referencia → Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)
- [ADR-004 · Ritmo de refresco fijo](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/)
