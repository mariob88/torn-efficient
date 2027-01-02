---
title: 'Decisiones (ADR)'
description: Registros de decisiones arquitectónicas para torn-efficient — fechados, inmutables, una decisión por entrada.
sidebar:
  label: 'Todas las decisiones'
  order: 0
---

Cada elección significativa y difícil de revertir en este proyecto se registra aquí como un **Registro de Decisión Arquitectónica (ADR)**. Las entradas son **fechadas e inmutables**: una decisión que cambia es reemplazada por un nuevo ADR, nunca editada en su lugar. Solo aparecen las decisiones que el propietario ha ratificado — las preguntas abiertas permanecen en issues, no en el sitio.

Numerados `ADR-001…`, listados en orden:

| # | Decisión | Estado | Fecha |
|---|----------|--------|------|
| [ADR-001](../adr-001-scope-ui-toolkit/) | Alcance v0 y Jetpack Compose | aceptado | 2026-11-30 |
| [ADR-002](../adr-002-native-core-over-webview/) | Núcleo nativo sobre WebView | aceptado | 2026-11-30 |
| [ADR-003](../adr-003-manual-di/) | Inyección de dependencias manual en v0 | aceptado | 2026-11-30 |
| [ADR-004](../adr-004-fixed-refresh-cadence/) | Cadencia fija de actualización | aceptado | 2026-11-30 |
| [ADR-005](../adr-005-destructive-room-migrations/) | Migraciones destructivas de Room | aceptado | 2026-11-30 |
| [ADR-006](../adr-006-owner-review-required/) | Sin PR fusionado sin revisión del propietario | aceptado | 2026-11-30 |
| [ADR-007](../adr-007-read-only-api-premise/) | Premisa de API de solo lectura | aceptado | 2026-11-30 |
| [ADR-010](../adr-010-readonly-market-tab/) | Pestaña Market de solo lectura (gráfica Canvas, coil-svg, watchlist/avisos locales) | aceptado | 2026-12-30 |

Las decisiones sobre ciclo de vida del navegador y navegación (WebView on-demand en primer plano, destino único de overlay) **no** están registradas aún — son preguntas abiertas que se ratificarán cuando se lance la funcionalidad de acciones.