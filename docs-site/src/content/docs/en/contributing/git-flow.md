---
title: 'Git flow'
description: 'Branch model, naming conventions, PR targets, and release flow.'
sidebar:
  label: 'Git flow'
  order: 0
---

> **Note:** This page is a placeholder. Full content coming in Phase 3.

## Branching model

This repo follows **git flow** (see `docs/gitflow.md`):

```
main ←────────────── release ──────────────← develop
  ↑                                             ↑
  │              hotfix/*                       │
  └─────────────────────────────────────────────┘
```

### Branch types

| Prefix | From | Target | Purpose |
|--------|------|--------|---------|
| `feature/*` | `develop` | `develop` | New features |
| `fix/*` | `develop` | `develop` | Bug fixes |
| `chore/*` | `develop` | `develop` | Maintenance |
| `docs/` prefix | `develop` | `develop` | Documentation |
| `hotfix/*` | `main` | `main` | Urgent production fixes |
| `release/*` | `develop` | `main` | Release preparation |

### Rules

- **No direct pushes** to `main` or `develop` (enforced by `hooks/pre-push`)
- **PRs required** for all changes
- **Conventional Commits**: `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`
- **One logical change per commit**
- **Small, focused PRs**

### Release flow

1. `release/vX.Y.Z` from `develop`
2. Version bump in `app/build.gradle.kts`
3. PR `release/*` → `main` (owner review required)
4. Merge to `main` → GitHub Actions builds + deploys
5. Back-merge `main` → `develop` with `--no-verify` (only authorized bypass)

---

**Related**
- [Contributing → Commits & PRs](/torn-efficient/contributing/commits-prs/)
- [Development → Release flow](/torn-efficient/development/release-flow/)
- [AGENTS.md](/torn-efficient/contributing/agent-rules/)