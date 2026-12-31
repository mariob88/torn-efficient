---
title: 'CI & push guard'
description: 'What CI runs on every change and how direct pushes to main/develop are blocked.'
sidebar:
  label: 'CI & push guard'
  order: 2
---

Two layers enforce "all changes go through pull requests": a local git hook and CI. GitHub Free cannot require PRs server-side on private repos, so the enforcement is best-effort — but it fails loudly if bypassed.

## The `CI` workflow (`.github/workflows/ci.yml`)

Runs on every push to `main`/`develop` and on all pull requests. Two jobs:

### 1. Dependency review (SCA)
Runs **only on pull requests**: `dependency-review-action` needs a base and a head ref, which a `push` event does not provide. It uses `fail-on-severity: low` for runtime scope — a new dependency with even a low-severity finding fails the build. This is the teeth behind the "no new dependencies without justification" rule. Pushes to `main`/`develop` skip the job, since dependencies only change through PRs.

### 2. Build and test
Steps, in order:

1. **Secret scan (best effort)** — fails if any tracked file looks like a credential (`keystore.properties`, `local.properties`, `*.jks`/`*.keystore`/`*.p12`/`*.pem`/`*.key`) or contains secret patterns (PEM private keys, AWS `AKIA…`, Google `AIza…`, GitHub tokens).
2. **Validate Gradle wrapper** — `gradle/actions/wrapper-validation`.
3. **JDK 17** (Temurin) + Gradle setup.
4. `./gradlew testDebugUnitTest --stacktrace`
5. `./gradlew lintDebug --stacktrace` — the SARIF report is then uploaded to Security → Code scanning (Android Lint is the Kotlin SAST gate; the upload is skipped for forked PRs whose token is read-only)
6. `./gradlew assembleDebug`

This job is **required for any merge**. Do not disable or weaken it to make a change pass (AGENTS.md §3).

## The `Push guard` workflow (`.github/workflows/push-guard.yml`)

Runs only on pushes to `main`/`develop`. It inspects the pushed commits: any commit with **fewer than two parents** (i.e. not a merge/squash-merge commit) whose subject does not end in `(#N)` fails the build with "Direct push detected". Only merge commits — which is what GitHub produces when you merge a PR — pass.

## The local hook (`hooks/pre-push`)

After cloning, run once:

```bash
git config core.hooksPath hooks
```

The hook rejects any push whose remote ref is `refs/heads/main` or `refs/heads/develop`, before it ever reaches the server. The **only** authorized bypass is the back-merge from `main` into `develop` during a release (`git push --no-verify`) — see [Release flow](/torn-efficient/development/release-flow/).

## CodeQL analysis (`.github/workflows/codeql.yml`)

Runs on pushes to `main`/`develop`, on pull requests to them, and weekly: analyses `javascript-typescript` for the docs-site and uploads results to Security → Code scanning. Only the analyze job holds `security-events: write`; it also gets `actions: read` and `packages: read`, nothing else. `java-kotlin` is omitted because CodeQL's Kotlin extractor currently rejects Kotlin 2.5.0 (supports < 2.4.30); Android Lint's SARIF upload in `ci.yml` covers Kotlin until CodeQL adds support.

## Docs site CI (`.github/workflows/docs.yml`)

For changes under `docs-site/**`: on PRs it runs `npm ci && npm run check` (`astro check` + build); on pushes to `main` it builds and deploys the Astro site to GitHub Pages. The deploy job is gated to `refs/heads/main`, so even a `workflow_dispatch` from another branch builds but never deploys.

---

**Related**
- [Development → Local setup](/torn-efficient/development/local-setup/)
- [Development → Release flow](/torn-efficient/development/release-flow/)
- [Contributing → Git flow](/torn-efficient/contributing/git-flow/)
