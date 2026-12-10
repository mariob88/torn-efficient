---
title: 'Manual dependency injection (ADR-003)'
description: Manual DI chosen over Dagger/Hilt/Koin for v0.
sidebar: { order: 3, label: 'ADR-003 · Manual dependency injection' }
date: 2026-11-30
status: accepted
---

> **Esta página no está traducida aún.**  
> Puedes leer la versión en inglés: [ADR-003 · Manual dependency injection](/torn-efficient/en/project/decisions/adr-003-manual-di/)

## Contexto

La inyección de dependencias es necesaria para la testabilidad y la modularidad. Las opciones incluían Dagger/Hilt (generación de código en tiempo de compilación), Koin (resolución en tiempo de ejecución) o DI manual (fábricas/constructores simples).

## Decisión

Ratificada por el propietario el 2026-11-30:

- **DI manual para v0.** Las dependencias se conectan en `ServiceContainer` usando constructores y fábricas Kotlin simples.
- Sin procesamiento de anotaciones, sin grafo de runtime, sin magia de reflexión.

## Consecuencias

- Tiempo de compilación ~30 % más rápido (sin procesamiento de anotaciones KSP/kapt).
- Gráfico de dependencias completamente legible en `ServiceContainer.kt` — sin archivos generados para depurar.
- Fácil de migrar a Hilt/Koin más adelante si el grafo crece.
- Código boilerplate para cada nueva dependencia; aceptable para el alcance de v0 (~15 servicios).

## Referencias

`core/di/ServiceContainer.kt`, `core/di/ServiceContainerTest.kt`.