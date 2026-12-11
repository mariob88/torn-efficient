---
title: 'Flujo de ramas'
description: 'Modelo de ramas, convenciones de nomenclatura, objetivos de PR y flujo de publicación.'
sidebar:
  label: 'Flujo de ramas'
  order: 0
---

Este repo sigue el git flow descrito en `docs/gitflow.md`. En una sola frase: **todos los cambios se admiten solo a través de pull requests** — nunca un push directo a `main` o `develop`.

```mermaid
flowchart LR
    F["feature/* · fix/* · chore/<br/>(desde develop)"] --> D["develop"]
    H["hotfix/*<br/>(desde main)"] --> M["main"]
    D -->|"PR (squash)"| M
    M -.->|"back-merge (--no-ff)"| D
```

## Tipos de ramas

| Prefijo | Desde | Objetivo del PR | Propósito |
|---------|-------|-----------------|-----------|
| `feature/*` | `develop` | `develop` | Nuevas funcionalidades |
| `fix/*` | `develop` | `develop` | Corrección de bugs |
| `chore/*` | `develop` | `develop` | Mantenimiento, tooling, docs |
| `hotfix/*` | `main` | `main` | Fixes urgentes en producción |

## Reglas (de `docs/gitflow.md`)

1. **Nunca hacer push directo a `main` o `develop`.** Forzado localmente por el hook `hooks/pre-push` y en CI por el workflow Push guard — ver [CI y protección de push](/torn-efficient/es/development/ci-push-guard/).
2. **El flujo es:** rama → commit → push → PR → revisión + CI en verde → merge.
3. **Estilo de merge:** merge commit a `develop`, squash a `main`.
4. **Solo Conventional Commits:** `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:` — un cambio lógico por commit, PRs pequeños y enfocados (ver [Commits y PRs](/torn-efficient/es/contributing/commits-prs/)).
5. **Un release** es un PR desde `develop` a `main`, y luego una tag anotada `vX.Y.Z` en `main`. El back-merge de `main` a `develop` es el **único push `--no-verify` autorizado** del repo — ver [Flujo de publicación](/torn-efficient/es/development/release-flow/).
6. **Un hotfix** parte de `main`, llega a `main` vía un PR de merge-commit, y luego se back-mergea a `develop`.

## Regla del owner (AGENTS.md §9)

> No fusionar PRs sin el consentimiento explícito o la revisión previa del owner.

Todo PR — incluidos docs y chores — espera la revisión y aprobación del owner.

---

**Relacionado**
- [Contribuir → Commits y PRs](/torn-efficient/es/contributing/commits-prs/)
- [Desarrollo → Flujo de publicación](/torn-efficient/es/development/release-flow/)
- [AGENTS.md — reglas para agentes](/torn-efficient/es/contributing/agent-rules/)
