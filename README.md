# torn-efficient

![torn-efficient](docs-site/public/og.svg)

Open-source Android application (Kotlin) — an unofficial, offline-first companion app for the Torn browser game.

[![License: GPL-3.0-or-later](https://img.shields.io/badge/license-GPL%20v3+-blue.svg)](LICENSE)

**Documentation site:** <https://mariob88.github.io/torn-efficient/> (English + Spanish) — full user guide, architecture, reference and development docs. That site is the source of truth; this file only points at it.

## Quick links

| Topic | Where |
|---|---|
| User guide (EN / ES) | [Getting started](https://mariob88.github.io/torn-efficient/getting-started/requirements/) · [Guía de usuario](https://mariob88.github.io/torn-efficient/es/getting-started/requirements/) |
| Architecture & invariants | [Architecture overview](https://mariob88.github.io/torn-efficient/architecture/overview/) |
| Code reference (generated code map, endpoints, game rules) | [Reference section](https://mariob88.github.io/torn-efficient/reference/code-map/) |
| Roadmap & scope / Decisions (ADR) | [Roadmap](https://mariob88.github.io/torn-efficient/project/roadmap/) · [Decisions](https://mariob88.github.io/torn-efficient/project/decisions/) |
| Contributing (git flow, commits & PRs, checklist, agent rules) | [Contributing section](https://mariob88.github.io/torn-efficient/contributing/git-flow/) |
| FAQ / Changelog | [FAQ](https://mariob88.github.io/torn-efficient/project/faq/) · [Changelog](https://mariob88.github.io/torn-efficient/project/changelog/) |

## Requirements
- JDK 17
- Android SDK (either set `ANDROID_HOME`, or a `local.properties` with `sdk.dir`)
- The Gradle wrapper is committed — just use `./gradlew`
- Node.js + npm for the docs site (`docs-site/`)

## Build
```bash
./gradlew assembleDebug              # build the debug APK
./gradlew testDebugUnitTest          # unit tests
./gradlew lintDebug                  # lint
./gradlew assembleRelease            # signed release APK (needs signing config)

# Parallel-agent device testing: -PagentId=<slug> (or AGENT_ID=<slug>) installs
# the debug APK as com.torn.efficient.<slug>, so several agents can test side by
# side on the one Waydroid instance. Wrap device-wide operations in tools/device-lock.
# Clean up finished test builds with tools/test-packages (list / uninstall --all).
./gradlew assembleDebug -PagentId=my-feature
```

Release signing credentials are never committed; see
[docs/release-signing.md](docs/release-signing.md). Without them
`assembleRelease` produces an unsigned APK, and the Release workflow refuses to
ship an unsigned or debug-signed build. Pushing a `v*` tag builds and verifies
the signed APK, then publishes it as a GitHub Release (`torn-efficient-<tag>.apk`
plus `SHA256SUMS`).

Docs site: `cd docs-site && npm ci && npm run check` (see [Contributing → Docs contribution](https://mariob88.github.io/torn-efficient/contributing/docs-contribution/)).

## Contributing setup
```bash
git clone <repo> && cd torn-efficient
git config core.hooksPath hooks   # enables the "no direct push" guard
```

Full contributing rules: [AGENTS.md](AGENTS.md) (read this first — it is shared with AI agents) and the [Contributing section of the docs site](https://mariob88.github.io/torn-efficient/contributing/git-flow/).

## Repo-ops docs (kept in-repo, not on the site)
- [docs/performance-pitfalls.md](docs/performance-pitfalls.md) — **read before implementing any feature** (anti-patterns learned from Torn PDA)
- [docs/gitflow.md](docs/gitflow.md) — branching workflow
- [docs/release-signing.md](docs/release-signing.md) — release keystore, secrets, and signature verification
- [docs/supply-chain.md](docs/supply-chain.md) — wrapper checksum, pinned Actions, CI permissions, secret scanning

## Repository map
```
.
├── app/                    # the Android app (Kotlin, Jetpack Compose)
├── docs-site/              # documentation site (Astro + Starlight → GitHub Pages)
│   ├── src/content/docs/   #   EN pages (root locale)
│   │   └── es/             #   ES pages
│   └── scripts/            #   code-map generator, path/link checks
├── docs/                   # repo-ops Markdown (git flow, signing, supply chain…)
├── hooks/                  # pre-push guard (no direct push to main/develop)
├── tools/                  # dev tools (app-icon: launcher icon set; device-lock: flock wrapper for the shared Waydroid instance)
├── .github/workflows/      # ci.yml, docs.yml, release.yml, push-guard.yml
├── AGENTS.md               # contributor & agent rules (this repo's constitution)
└── README.md               # this file — pointer + quick links
```

## Repository
- **License:** [GPL-3.0-or-later](LICENSE) — see the [License section](https://mariob88.github.io/torn-efficient/introduction/status-disclaimer/) of the docs site for details
- **Branching:** git flow — see [docs/gitflow.md](docs/gitflow.md)
- **Changes:** only through pull requests. Enforced by `hooks/pre-push` + the CI `Push guard` workflow (GitHub Free cannot require PRs on private repos, so this is the best-effort guard set)
- **Contributor/agent guidelines:** [AGENTS.md](AGENTS.md)
- **CI:** [.github/workflows/ci.yml](.github/workflows/ci.yml) (build gate), [.github/workflows/docs.yml](.github/workflows/docs.yml) (docs-site build + deploy), [.github/workflows/push-guard.yml](.github/workflows/push-guard.yml) (direct-push guard)
