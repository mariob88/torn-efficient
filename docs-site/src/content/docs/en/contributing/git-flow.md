---
title: 'Git flow'
description: 'Branch model, naming conventions, PR targets, and release flow.'
sidebar:
  label: 'Git flow'
  order: 0
---

This repo follows the git flow described in `docs/gitflow.md`. The one sentence version: **all changes are admitted only through pull requests** — never a direct push to `main` or `develop`.

```
   feature/* · fix/* · chore/*   hotfix/*
        (from develop)          (from main)
              │                       │
              ▼                       ▼
      develop ────── PR ──────► main ◄────────┐
                              ▲               │
                              └── back-merge ─┘
```

## Branch types

| Prefix | From | PR targets | Purpose |
|--------|------|-----------|---------|
| `feature/*` | `develop` | `develop` | New features |
| `fix/*` | `develop` | `develop` | Bug fixes |
| `chore/*` | `develop` | `develop` | Maintenance, tooling, docs |
| `hotfix/*` | `main` | `main` | Urgent production fixes |

## Rules (from `docs/gitflow.md`)

1. **Never push directly to `main` or `develop`.** Enforced locally by the `hooks/pre-push` hook and in CI by the Push guard workflow — see [CI & push guard](/torn-efficient/development/ci-push-guard/).
2. **The flow is:** branch → commit → push → PR → review + green CI → merge.
3. **Merge style:** merge commit into `develop`, squash into `main`.
4. **Conventional Commits only:** `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:` — one logical change per commit, small focused PRs (see [Commits & PRs](/torn-efficient/contributing/commits-prs/)).
5. **A release** is a PR from `develop` to `main`, then an annotated tag `vX.Y.Z` on `main`. The back-merge of `main` into `develop` is the **one authorized `--no-verify` push** in the repo — see [Release flow](/torn-efficient/development/release-flow/).
6. **A hotfix** branches from `main`, goes to `main` via a merge-commit PR, then back-merges into `develop`.

## Owner rule (AGENTS.md §9)

> Do not merge PRs without the explicit consent or the review of the owner before.

Every PR — including docs and chores — waits for the owner's review and sign-off.

---

**Related**
- [Contributing → Commits & PRs](/torn-efficient/contributing/commits-prs/)
- [Development → Release flow](/torn-efficient/development/release-flow/)
- [AGENTS.md — agent rules](/torn-efficient/contributing/agent-rules/)
