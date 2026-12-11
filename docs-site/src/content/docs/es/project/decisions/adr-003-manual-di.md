---
title: 'Inyección de dependencias manual en v0 (ADR-003)'
description: Por qué v0 cablea sus servicios a mano en lugar de adoptar un framework de DI.
sidebar: { order: 3, label: 'ADR-003 · Inyección de dependencias manual' }
date: 2026-11-30
status: accepted
---

## Contexto

La app necesita un pequeño conjunto de servicios de larga vida (cliente API, regulador de tasa, repositorios, schedulers) compartidos entre ViewModels y el worker de WorkManager. Un framework de DI (Hilt/Dagger/Koin) añadiría un plugin de compilador, código generado y una dependencia — en contra de la regla de "mantener la lista de dependencias corta" para una v0 que debe mantenerse ligera.

## Decisión

v0 usa **inyección de dependencias manual**: un único `ServiceContainer` se crea una vez en `Application.onCreate()` y se entrega a los consumidores a través de funciones de acceso. No se usa ningún framework de DI.

## Consecuencias

- Una instancia por proceso, alcanzable desde ViewModels y el worker de WorkManager vía `ServiceContainer.get()`.
- Cero codegen extra en tiempo de compilación y sin dependencias nuevas; el cableado es visible en un solo archivo.
- Contrapartida: añadir un servicio implica editar el contenedor a mano — aceptable con el tamaño de v0, se revisará si el grafo crece.

## Referencias

`core/di/ServiceContainer.kt`, `TornApp.kt`.
