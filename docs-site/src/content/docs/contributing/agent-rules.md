---
title: 'Agent rules'
description: 'The working rules for AI agents (and humans) in this repository — a summary of the canonical AGENTS.md.'
sidebar:
  label: 'Agent rules'
  order: 4
---

This repository is worked on with AI coding agents as well as humans, and it carries a single shared rulebook: [`AGENTS.md`](https://github.com/mariob88/torn-efficient/blob/main/AGENTS.md) at the repo root. **That file is canonical** — this page is a summary for orientation; if they ever disagree, the file wins. Read the full file before making any change.

## What it says, in short

### Branching & PRs (mandatory)
- Git flow only: [full rules here](/torn-efficient/contributing/git-flow/). `feature/*`, `fix/*`, `chore/*` branch from `develop`; `hotfix/*` from `main`.
- **All changes land through pull requests.** Never push directly to `main` or `develop` — the local pre-push hook (`hooks/pre-push`) blocks it and the CI [Push guard](/torn-efficient/development/ci-push-guard/) fails any non-merge commit that somehow lands.
- The only authorized `--no-verify` bypass is the back-merge from `main` into `develop` during a release.

### Commits
- [Conventional Commits](/torn-efficient/contributing/commits-prs/) only, one logical change per commit, small focused PRs.

### Build & quality gates
- Before any PR: `./gradlew testDebugUnitTest lintDebug`.
- **On-device check is mandatory** before declaring anything done — build the debug APK, install it on the Waydroid instance, exercise the touched screens, check screenshots and logcat (see [PR checklist](/torn-efficient/contributing/pr-checklist/)).
- **Parallel agents share the one Waydroid instance.** Build with `-PagentId=<slug>` for a side-by-side applicationId (`com.torn.efficient.<slug>`), launch with the fully-qualified component name, reset state with `pm clear`, and serialize device-wide ops with `tools/device-lock` (see [Build & run](/torn-efficient/getting-started/build-run/)).
- Never disable, weaken, or delete tests, lint, or CI to make a change pass.

### App constraints
- **Kotlin only** for new code; no Java.
- Keep the app fluid and light: no new dependencies, plugins, or frameworks without a justification in the PR description.
- `minSdk = 24`, `targetSdk = 35`, `compileSdk = 37.2` — no SDK or toolchain bumps without an explicit decision recorded in the PR.
- No secrets, tokens, or keystores in the repo.

### Documentation
- Workflow, build, tooling, or public-behavior changes update the matching doc (`README.md`, `docs/gitflow.md`, `AGENTS.md`) **in the same PR**. Site docs follow [Docs contribution](/torn-efficient/contributing/docs-contribution/).

### Working rules for agents
- Keep working until the whole task is complete; do not stop to report progress.
- Never end a message by announcing a next step — perform it immediately.
- Only finish when everything is implemented and verified to build/run.
- Codebase exploration (multi-file search, dependency tracing) is delegated to an explore subagent first; direct reads of specific files happen after the paths are known.

### Owner's extra rules
- **Do not merge PRs without the explicit consent or review of the owner** — see [ADR-006 · No PR merged without owner review](/torn-efficient/project/decisions/adr-006-owner-review-required/).

---

**Related**
- [Contributing → Git flow](/torn-efficient/contributing/git-flow/)
- [Contributing → PR checklist](/torn-efficient/contributing/pr-checklist/)
- [Development → CI & push guard](/torn-efficient/development/ci-push-guard/)
