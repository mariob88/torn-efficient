---
title: 'Destructive Room migrations (ADR-005)'
description: Allow destructive migrations for Room database in v0 to avoid migration complexity.
sidebar: { order: 5, label: 'ADR-005 · Destructive Room migrations' }
date: 2026-11-30
status: accepted
---

> **Esta página no está traducida aún.**  
> Puedes leer la versión en inglés: [ADR-005 · Destructive Room migrations](/torn-efficient/en/project/decisions/adr-005-destructive-room-migrations/)

## Contexto

El esquema de Room evoluciona a medida que se añaden características. Escribir migraciones manuales para cada cambio de esquema es propenso a errores y consume tiempo.

## Decisión

Ratificada por el propietario el 2026-11-30:

- **Migraciones destructivas permitidas en v0.** `fallbackToDestructiveMigration()` en el builder de Room.
- La base de datos se borra y se recrea en cambios de esquema; los datos se vuelven a sincronizar desde la API.

## Consecuencias

- Desarrollo de esquema sin fricción — sin archivos de migración, sin coincidencia de esquema en tiempo de ejecución.
- Los usuarios pierden datos cachés locales en actualizaciones de esquema; se recuperan automáticamente en la siguiente sincronización (v0 es de solo lectura, sin datos generados por el usuario).
- No apto para post-v0 cuando existan datos de usuario (preferencias, borradores, acciones offline).

## Referencias

`core/data/TornDatabase.kt`, `core/sync/SyncWorker.kt`.