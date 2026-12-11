---
title: 'Migraciones destructivas de Room (ADR-005)'
description: Por qué v0 borra la base de datos local al cambiar el esquema en lugar de migrar fila a fila.
sidebar: { order: 5, label: 'ADR-005 · Migraciones destructivas de Room' }
date: 2026-11-30
status: accepted
---

## Contexto

La app cachea datos de Torn en una única base de datos Room (`torn.db`). Al principio se espera que el esquema cambie a menudo a medida que llegan características. Escribir y probar objetos `Migration` fila a fila para cada subida añadiría trabajo antes de que el modelo de datos sea estable, y los datos cacheados son descartables — pueden volver a obtenerse de la API.

## Decisión

El builder de Room usa **`fallbackToDestructiveMigration()`** incondicionalmente: ante cualquier cambio de versión de esquema sin migración explícita, Room descarta y recrea las tablas en lugar de crashear.

## Consecuencias

- La evolución del esquema en v0 es barata y segura — una mala migración no puede bloquear el arranque.
- Contrapartida: una actualización de la app puede borrar los datos cacheados de estado/eventos/cadena, lo que el usuario ve como una pantalla vacía que se rellena en el siguiente refresco. Esto está documentado como limitación conocida (ver FAQ "por qué desapareció mi caché tras una actualización").
- Si algún día los datos llegan a merecer la pena conservarlos, este ADR queda superado por uno nuevo que introduzca migraciones reales.

## Referencias

`core/data/db/TornDatabase.kt`.
