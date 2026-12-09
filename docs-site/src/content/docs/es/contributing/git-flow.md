---
title: 'Flujo de ramas'
description: 'Modelo de ramas, convenciones de命名, objetivos de PR y flujo de publicación.'
sidebar:
  label: 'Flujo de ramas'
  order: 0
---

> **Nota:** Esta página es un marcador de posición. Contenido completo en Fase 3.

## Modelo de ramas

Este repo sigue **git flow** (ver `docs/gitflow.md`):

```
main ←────────────── release ──────────────← develop
  ↑                                             ↑
  │              hotfix/*                       │
  └─────────────────────────────────────────────┘
```

### Tipos de ramas

| Prefijo | Desde | Hacia | Propósito |
|---------|-------|-------|-----------|
| `feature/*` | `develop` | `develop` | Nuevas funcionalidades |
| `fix/*` | `develop` | `develop` | Corrección de bugs |
| `chore/*` | `develop` | `develop` | Mantenimiento |
| `docs/` prefix | `develop` | `develop` | Documentación |
| `hotfix/*` | `main` | `main` | Fixes urgentes en producción |
| `release/*` | `develop` | `main` | Preparación de release |

### Reglas

- **Sin pushes directos** a `main` o `develop` (forzado por `hooks/pre-push`)
- **PRs obligatorios** para todos los cambios
- **Conventional Commits**: `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`
- **Un cambio lógico por commit**
- **PRs pequeños y enfocados**

### Flujo de publicación

1. `release/vX.Y.Z` desde `develop`
2. Bump de versión en `app/build.gradle.kts`
3. PR `release/*` → `main` (revisión del owner requerida)
4. Merge a `main` → GitHub Actions compila + despliega
5. Back-merge `main` → `develop` con `--no-verify` (único bypass autorizado)

---

**Relacionado**
- [Contribuir → Commits y PRs](/torn-efficient/es/contributing/commits-prs/)
- [Desarrollo → Flujo de publicación](/torn-efficient/es/development/release-flow/)
- [AGENTS.md](/torn-efficient/es/contributing/agent-rules/)