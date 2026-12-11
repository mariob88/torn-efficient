---
title: 'Commits & PRs'
description: 'Conventional Commits, one logical change per commit, and what a good PR looks like.'
sidebar:
  label: 'Commits & PRs'
  order: 1
---

## Conventional Commits

Every commit message starts with a type prefix (AGENTS.md §2):

| Type | Use for | Example |
|------|---------|---------|
| `feat:` | A new feature | `feat(status): show nerve bar on the status tab` |
| `fix:` | A bug fix | `fix(api): surface rate-limit errors instead of a generic network message` |
| `chore:` | Maintenance, tooling, build | `chore: bump kotlin to 2.1.0` |
| `docs:` | Documentation | `docs: add reference page for storage` |
| `refactor:` | Behavior-preserving restructuring | `refactor(status): split StatusScreen into sub-composables` |
| `test:` | Adding or fixing tests | `test(rate-governor): cover the coalescing path` |

An optional scope in parentheses is fine (`feat(notif): …`). The body should say **why**, not what — the diff shows the what.

**One logical change per commit.** If a fix and an unrelated refactor both landed, that's two commits (and usually two PRs).

## What a good PR looks like

- **Small and focused** — one concern per PR. Reviewers should be able to read it top to bottom in one sitting.
- **Green before opening:** you ran `./gradlew testDebugUnitTest lintDebug` locally (AGENTS.md §3), and the on-device check passed if you touched UI or runtime behavior.
- **Justified additions.** Any new dependency, plugin, or framework gets a clear "why" in the PR description — the same for SDK or toolchain version bumps.
- **Docs updated in the same PR** when the workflow, build, tooling, or user-facing behavior changed (AGENTS.md §5).
- **Target branch:** `develop` (or `main` for hotfixes and releases) — see [Git flow](/torn-efficient/contributing/git-flow/).

## The checklist

The full pre-merge checklist is on the next page: [PR checklist](/torn-efficient/contributing/pr-checklist/).

---

**Related**
- [Contributing → Git flow](/torn-efficient/contributing/git-flow/)
- [Contributing → PR checklist](/torn-efficient/contributing/pr-checklist/)
- [Development → Conventions](/torn-efficient/development/conventions/)
