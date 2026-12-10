---
title: 'Native core over WebView (ADR-002)'
description: Decision to build a fully native Android core instead of a WebView-based shell.
sidebar: { order: 2, label: 'ADR-002 · Native core over WebView' }
date: 2026-11-30
status: accepted
---

> **Esta página no está traducida aún.**  
> Puedes leer la versión en inglés: [ADR-002 · Native core over WebView](/torn-efficient/en/project/decisions/adr-002-native-core-over-webview/)

## Contexto

El propietario quería una aplicación Android nativa, no un contenedor WebView. La aplicación de referencia, Torn PDA, usa WebView para algunas pantallas. El propietario necesitaba decidir si torn-efficient seguiría ese camino o sería completamente nativo.

## Decisión

Ratificada por el propietario el 2026-11-30:

- **Núcleo 100 % nativo.** Sin WebView en v0. Todas las pantallas son Jetpack Compose renderizado desde Room.
- Los datos se sincronizan en segundo plano a través de WorkManager; la UI nunca bloquea a la espera de la red.

## Consecuencias

- Arranque en frío < 1 s en dispositivos de gama media; sin parpadeo del renderizador WebView.
- Sin superficie de ataque WebView (JS bridge, carga de orígenes mixtos, CSP).
- La sincronización en segundo plano desacopla la frescura de la UI de la latencia de red.
- Ligeramente mayor tamaño del APK (~4 MB) por código nativo, pero sin carga de biblioteca WebView en tiempo de ejecución.

## Referencias

`core/sync/SyncWorker.kt`, `core/api/TornApi.kt`, `ui/`.