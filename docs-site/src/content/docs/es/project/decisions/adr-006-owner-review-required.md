---
title: 'No PR merged without owner review (ADR-006)'
description: All pull requests require explicit owner approval before merging.
sidebar: { order: 6, label: 'ADR-006 · No PR merged without owner review' }
date: 2026-11-30
status: accepted
---

> **Esta página no está traducida aún.**  
> Puedes leer la versión en inglés: [ADR-006 · No PR merged without owner review](/torn-efficient/en/project/decisions/adr-006-owner-review-required/)

## Contexto

El proyecto es de un solo mantenedor con un propietario único que aprueba todas las decisiones. El flujo de trabajo de Git necesita reflejar esto.

## Decisión

Ratificada por el propietario el 2026-11-30:

- **Aprobación del propietario requerida** en cada PR antes de fusionar.
- Aplicado mediante la regla de protección de ramas de GitHub (1 revisión aprobatoria, descartar aprobaciones obsoletas).
- CI debe pasar (lint, pruebas, build).

## Consecuencias

- Un solo guardián garantiza la coherencia arquitectónica y la alineación del alcance.
- Sin fusiones accidentales de trabajo incompleto o fuera de alcance.
- Pequeña latencia para contribuciones externas — el propietario revisa en 24–48 h.

## Referencias

`.github/branch-protection.md`, `docs/gitflow.md`.