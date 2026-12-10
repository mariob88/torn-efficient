---
title: 'Read-only API premise (ADR-007)'
description: v0 operates on a read-only subset of the Torn API; no write endpoints are used.
sidebar: { order: 7, label: 'ADR-007 · Read-only API premise' }
date: 2026-11-30
status: accepted
---

> **Esta página no está traducida aún.**  
> Puedes leer la versión en inglés: [ADR-007 · Read-only API premise](/torn-efficient/en/project/decisions/adr-007-read-only-api-premise/)

## Contexto

La API de Torn expone endpoints de lectura y escritura. El propietario quiere lanzar un v0 útil sin la complejidad de la gestión de estado mutante, la idempotencia o el manejo de errores del lado del servidor.

## Decisión

Ratificada por el propietario el 2026-11-30:

- **v0 es estrictamente de solo lectura.** Solo se llaman endpoints GET.
- No se envían peticiones POST/PUT/DELETE por la aplicación.
- Los endpoints de escritura se investigan y documentan para un v1 futuro.

## Consecuencias

- Cero riesgo de cambios de estado no intencionados (gastar dinero, usar objetos, atacar).
- Modelo mental simple: la app es una "ventana" al estado del juego, no un controlador.
- La superficie de la API es menor — solo se necesitan mocks de lectura en pruebas.
- Diferenciación clara: v0 = leer, v1 = actuar.

## Referencias

`core/api/TornApi.kt`, `core/api/endpoints/`, Hoja de ruta y alcance.