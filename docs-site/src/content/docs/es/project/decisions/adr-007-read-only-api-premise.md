---
title: 'Premisa de API de solo lectura (ADR-007)'
description: Por qué torn-efficient asume que la API de Torn es de solo lectura y qué eso descarta.
sidebar: { order: 7, label: 'ADR-007 · Premisa de API de solo lectura' }
date: 2026-11-30
status: accepted
---

## Contexto

Toda la arquitectura se apoya en una suposición sobre la API de Torn: que es **centrada en la lectura por diseño**. Torn mantiene las operaciones de escritura fuera de la API pública (anti-automatización), así que un cliente construido sobre `api.torn.com` puede obtener estado pero no mutar el juego. Esta premisa se verificó contra la especificación OpenAPI oficial, no se asumió.

## Decisión

torn-efficient trata la API de Torn como **de solo lectura** y construye sus invariantes alrededor de eso: sin lectura de DOM, sin scraping, sin POST a torn.com, sin automatización. Cualquier capacidad que la API no pueda proporcionar en modo lectura queda fuera del alcance del núcleo nativo.

- **Premisa verificada (OpenAPI 6.23.0):** 249 paths, **0 operaciones de escritura**. Re-verificar la versión del spec antes de confiar en este recuento — Torn puede añadir o quitar endpoints entre releases.

## Consecuencias

- El núcleo nativo es un cliente fino, rápido y de solo lectura; no hay backend ni forma de que la app actúe en el juego a través de la API.
- Las acciones en juego requieren el navegador bajo demanda de v1 (una funcionalidad aparte), no la API — así que nunca forman parte del núcleo de solo lectura.
- "Sin automatización / sin lectura de DOM" es un límite duro, no una preferencia; está listado como *nunca* en la Hoja de ruta.

## Referencias

`core/api/TornApiV2.kt`, `core/api/RateGovernor.kt`, Reglas de rendimiento, Hoja de ruta y alcance.
