# AGENTS.md

Rules for AI agents working in this repository (humans too — this file is shared).
Read this **before** making any change. When in doubt, ask before acting.

## 1. Branching & PRs — mandatory
- This repo follows **git flow**: read [docs/gitflow.md](docs/gitflow.md) and follow it exactly.
- **All changes are admitted only through pull requests.** Never push directly to `main` or `develop`; direct pushes are rejected server-side.
- Work happens on short-lived branches: `feature/*`, `fix/*`, `chore/*` (from `develop`), `hotfix/*` (from `main`).
- PRs target `develop` (releases and hotfixes target `main`), and must be green on CI + reviewed before merging.
- Do not merge or force-push on behalf of the user unless explicitly asked.

## 2. Commits
- **Conventional Commits** only: `feat:`, `fix:`, `chore:`, `docs:`, `refactor:`, `test:`.
- One logical change per commit. Keep PRs small and focused — one concern per PR.

## 3. Build & quality gates
- Before opening/updating a PR, run locally:
  ```
  ./gradlew testDebugUnitTest lintDebug
  ```
- Do not disable, weaken, or delete tests, lint, or CI to make a change pass.
- The CI check (`Build and test`) is **required** for any merge; make it pass, don't bypass it.

## 4. App constraints (torn-efficient)
- **Kotlin only** for new code. No Java.
- Keep the app **fluid and light**: do not add new dependencies, plugins, or frameworks without a clear justification stated in the PR description.
- `minSdk = 24`, `targetSdk = 35`, `compileSdk = 35`. Do not bump SDK or toolchain versions without an explicit decision recorded in the PR.
- No secrets, tokens, or keystores in the repo (see `.gitignore`).

## 5. Documentation
- If you change the workflow, build, tooling, or public behavior, update the matching doc (`README.md`, `docs/gitflow.md`, this file) **in the same PR**.

## 6. Owner's extra rules
<!-- The owner adds their own rules below. Respect them as mandatory. -->
- (none yet)
