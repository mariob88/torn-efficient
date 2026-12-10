---
title: 'Fixed refresh cadence (ADR-004)'
description: Fixed 5-minute refresh cadence for all API endpoints in v0.
sidebar: { order: 4, label: 'ADR-004 · Fixed refresh cadence' }
date: 2026-11-30
status: accepted
---

> **Esta página no está traducida aún.**  
> Puedes leer la versión en inglés: [ADR-004 · Fixed refresh cadence](/torn-efficient/en/project/decisions/adr-004-fixed-refresh-cadence/)

## Contexto

La API de Torn tiene límites de tasa (100 req/5 min por clave). La aplicación necesita datos frescos sin exceder los límites ni agotar la batería.

## Decisión

Ratificada por el propietario el 2026-11-30:

- **Cadencia fija de 5 minutos** para todos los endpoints en v0.
- WorkManager ejecuta `SyncWorker` cada 5 min cuando la app está en primer plano; en segundo plano, respeta el modo Ahorro de Batería de Android.
- RateGovernor aplica 100 req / 5 min por clave con back-off exponencial en 429.

## Consecuencias

- Predecible uso de la cuota de API — nunca excede los límites.
- Simplicidad: sin lógica de sondeo adaptativo, sin priorización por pantalla.
- Los datos pueden estar hasta 5 min desactualizados; aceptable para v0 de solo lectura.
- El usuario puede forzar sincronización mediante pull-to-refresh.

## Referencias

`core/sync/SyncWorker.kt`, `core/api/RateGovernor.kt`, `core/api/TornApi.kt`.