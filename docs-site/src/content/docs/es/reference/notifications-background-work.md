---
title: 'Notificaciones y trabajo en segundo plano'
description: 'El ritmo de refresco de WorkManager, los dos canales de notificación, las alertas solo por transición y los temporizadores de alarma exacta de disparo único.'
sidebar:
  label: 'Notificaciones y trabajo en segundo plano'
  order: 3
---

La actividad en segundo plano es deliberadamente mínima: **una red de seguridad periódica de WorkManager, refrescos inmediatos de disparo único, notificaciones locales solo por transición, y alarmas exactas de disparo único** para las cuentas atrás. No hay bucles de sondeo (regla de rendimiento #3) — todo lo que sigue es o dirigido por eventos o una única activación programada.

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

## Temporizadores de alarma exacta (`core/timer/TimerService.kt`)

Para cuentas atrás críticas en tiempo que el usuario ha armado explícitamente (doble toque en una barra, llegada de viaje), `TimerService` programa una alarma **de disparo único** con `AlarmManager.setAlarmClock()`; `TimerReceiver` publica la notificación cuando suena. Propiedades que mantienen esto dentro de las reglas:

- **Disparo único, nunca repetida** — cada plazo es su propia alarma; nada entra en bucle.
- `setAlarmClock` muestra un icono del sistema en la barra de estado mientras está armada, para que el usuario pueda ver (y descartar) los temporizadores pendientes.
- En Android 12+ requiere `SCHEDULE_EXACT_ALARM`; la app comprueba la disponibilidad y ofrece el enlace profundo a ajustes cuando no está concedida.

## Resumen de control

| Mecanismo | Controlado por |
|-----------|----------|
| Refresco periódico | Presencia de clave API (el worker no hace nada sin ella). |
| Notificaciones locales | Permiso `POST_NOTIFICATIONS` (Android 13+) + transición que ocurre realmente. |
| Alarmas exactas | Armadas por el usuario + permiso `SCHEDULE_EXACT_ALARM` en Android 12+. |

---

**Relacionado**
- [Arquitectura → Hilos](/torn-efficient/es/architecture/threading/)
- [Referencia → Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)
- [ADR-004 · Ritmo de refresco fijo](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/)
