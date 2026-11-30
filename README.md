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

## Repository
- **Branching:** git flow — see [docs/gitflow.md](docs/gitflow.md)
- **Changes:** only through pull requests (enforced by branch protection)
- **Contributor/agent guidelines:** [AGENTS.md](AGENTS.md)
- **CI:** [.github/workflows/ci.yml](.github/workflows/ci.yml) — required check for any merge
