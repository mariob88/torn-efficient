---
title: 'Núcleo nativo sobre WebView (ADR-002)'
description: Por qué torn-efficient renderiza de forma nativa y mantiene el WebView fuera del bucle central.
sidebar: { order: 2, label: 'ADR-002 · Núcleo nativo sobre WebView' }
date: 2026-11-30
status: accepted
---

## Contexto

Torn es un juego de navegador con una API centrada en la lectura, y el cliente de referencia (Torn PDA) es lento en gran parte porque cada pantalla es una carga de página respaldada por un gran número de WebViews en vivo. Las opciones de implementación se evaluaron como tres enfoques: **(A)** un cliente Kotlin nativo que solo habla con la API de Torn; **(B)** un wrapper WebView-first sobre torn.com; **(C)** un híbrido que mezcla ambos para diferentes pantallas.

## Decisión

v0 es el enfoque **A**: un cliente Kotlin nativo que solo habla con `api.torn.com` y renderiza cada pantalla desde la caché local de Room. Se permite un único WebView bajo demanda a partir de v1, pero nunca entra en la ruta de arranque ni en el bucle central.

## Consecuencias

- La UI se renderiza instantáneamente desde Room; no hay procesos de renderizado, cargas de página, Firebase ni backend (ver Reglas de rendimiento).
- Algunas acciones en juego no tienen endpoint de solo lectura en la API, así que no pueden lanzarse hasta que exista el navegador bajo demanda de v1 — ese trabajo se sigue por separado y no forma parte de v0.
- El WebView, cuando llegue, es una *puerta* (una vista acotada y bajo demanda) y no una *sala*; su diseño y sus límites duros se documentarán cuando la funcionalidad aterrice.

## Referencias

`core/api/TornApiV2.kt`, `feature/status/StatusScreen.kt`, Reglas de rendimiento, Hoja de ruta y alcance.

El plan de implementación por fases para el navegador bajo demanda de v1 (incluida la tabla verificada de URLs y la matriz de aceptación) se mantiene en el repo en [`docs/actions-implementation.md`](https://github.com/mariob88/torn-efficient/blob/develop/docs/actions-implementation.md).
