---
title: 'Local setup'
description: 'IDE, JDK, SDK, version catalog, and running the project locally.'
sidebar:
  label: 'Local setup'
  order: 0
---

> **Note:** This page is a placeholder. Full content coming in Phase 3.

## Local development setup

### Prerequisites
- JDK 17 (Temurin recommended)
- Android SDK (API 35)
- Android Studio Koala+ or IntelliJ with Android plugin

### Clone and open

```bash
git clone https://github.com/mariob88/torn-efficient.git
cd torn-efficient
./gradlew assembleDebug  # Verify build works
```

Open in Android Studio → **File → Open** → select the project root.

### Version catalog

All dependency versions in `gradle/libs.versions.toml`:

```toml
[versions]
kotlin = "2.0.0"
compose-bom = "2024.09.00"
ktor = "3.0.0"
room = "2.6.1"
# ...
```

Update via `./gradlew dependencyUpdates` or Dependabot.

### Running tests

```bash
./gradlew testDebugUnitTest
```

No emulator needed — tests use `MockEngine` and in-memory Room.

### Useful Gradle tasks

```bash
./gradlew lintDebug           # Static analysis
./gradlew ktlintCheck         # Kotlin style (if configured)
./gradlew detekt              # Static analysis (if configured)
./gradlew assembleDebug       # Build APK
```

---

**Related**
- [Getting started → Build & run](/torn-efficient/getting-started/build-run/)
- [Development → Testing](/torn-efficient/development/testing/)
- [Development → CI & push guard](/torn-efficient/development/ci-push-guard/)