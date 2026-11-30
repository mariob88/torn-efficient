# torn-efficient

Private Android application (Kotlin).

## Requirements
- JDK 17
- Android SDK (either set `ANDROID_HOME`, or a `local.properties` with `sdk.dir`)
- The Gradle wrapper is committed — just use `./gradlew`

## Build
```bash
./gradlew assembleDebug              # build the debug APK
./gradlew testDebugUnitTest          # unit tests
./gradlew lintDebug                  # lint
```

## Contributing setup
```bash
git clone <repo> && cd torn-efficient
git config core.hooksPath hooks   # enables the "no direct push" guard
```

## Project docs
- [application.md](application.md) — project purpose and current steps
- [possible-use-cases.md](possible-use-cases.md) — candidate feature menu (owner picks)
- [possible-implementation.md](possible-implementation.md) — implementation options & recommendation
- [docs/performance-pitfalls.md](docs/performance-pitfalls.md) — **read before implementing any feature** (anti-patterns learned from Torn PDA)
- [docs/gitflow.md](docs/gitflow.md) — branching workflow

## Repository
- **Branching:** git flow — see [docs/gitflow.md](docs/gitflow.md)
- **Changes:** only through pull requests. Enforced by `hooks/pre-push` + the CI `Push guard` workflow (GitHub Free cannot require PRs on private repos, so this is the best-effort guard set)
- **Contributor/agent guidelines:** [AGENTS.md](AGENTS.md)
- **CI:** [.github/workflows/ci.yml](.github/workflows/ci.yml) (build gate) and [.github/workflows/push-guard.yml](.github/workflows/push-guard.yml) (direct-push guard)
