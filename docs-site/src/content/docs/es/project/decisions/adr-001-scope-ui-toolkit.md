---
title: 'v0 scope & Jetpack Compose (ADR-001)'
description: Owner-ratified v0 feature scope and the decision to build the UI in Jetpack Compose.
sidebar: { order: 1, label: 'ADR-001 · v0 scope & Jetpack Compose' }
date: 2026-11-30
status: accepted
---

> **Esta página no está traducida aún.**  
> Puedes leer la versión en inglés: [ADR-001 · v0 scope & Compose](/torn-efficient/en/project/decisions/adr-001-scope-ui-toolkit/)

## Contexto

torn-efficient es un cliente fluido y ligero de Android para el juego de navegador Torn. El propietario necesitaba fijar lo que se incluye en v0 antes de que se pudiera definir cualquier arquitectura, y elegir el toolkit de UI para que el modelo de renderizado (nativo vs WebView) tuviera un objetivo concreto. El cliente de referencia, Torn PDA, era el menú de características pero no un compromiso — el propietario tuvo que elegir qué casos de uso estaban realmente en scope.

## Decisión

Ratificada por el propietario el 2026-11-30:

- **v0 es de solo lectura.** Incluye el bucle principal P0 (estado rápido, guerra de facción, eventos y foros, cadena) más dos diferenciadores P1: **objetivos de cadena** y **vista rápida de hospital/cárcel**. Sin acciones en juego en v0 — los endpoints de acción se investigan para una versión posterior.
- **El toolkit de UI es Jetpack Compose.** Todas las pantallas son Compose nativo, renderizadas desde la caché local.

## Consecuencias

- La aplicación no tiene WebView en v0, por lo que la UI se renderiza instantáneamente desde Room y no hay coste de proceso de renderizado (ver ADR-002).
- El conjunto cerrado de características mantiene pequeño el inicio, la memoria y el presupuesto de API; las nuevas características requieren una decisión explícita del propietario (Hoja de ruta y alcance).
- Compose significa un único camino de renderizado declarativo — tema, modo oscuro y escalado de animaciones están todos controlados desde un solo lugar.

## Referencias

`feature/status/StatusScreen.kt`, `ui/AppRoot.kt`, Hoja de ruta y alcance.