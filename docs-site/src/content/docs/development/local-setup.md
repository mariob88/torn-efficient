---
title: 'Local setup'
description: 'JDK 17, Android SDK 37.2, version catalog, and running the project locally.'
sidebar:
  label: 'Local setup'
  order: 0
---

Everything runs from the committed Gradle wrapper — no local Gradle install needed.

## Prerequisites

- **JDK 17** (Temurin recommended) — the toolchain is pinned in `app/build.gradle.kts` (`jvmToolchain(17)`), so any JDK 17 works.
- **Android SDK** with API 37.2 (`compileSdk = 37.2`). Point Gradle at it either by setting `ANDROID_HOME` or by a `local.properties` with `sdk.dir=…` (never committed).
- A git checkout of the repo.

## Clone and enable the push guard

```bash
git clone https://github.com/mariob88/torn-efficient.git
cd torn-efficient
git config core.hooksPath hooks   # enables the "no direct push" guard
./gradlew assembleDebug           # verify the build works
```

The `hooks/pre-push` guard rejects any direct push to `main` or `develop` locally; CI's Push guard is the second line of defense. See [CI & push guard](/torn-efficient/development/ci-push-guard/).

## Version catalog

All dependency versions live in one place, `gradle/libs.versions.toml`. The current pinning (as of v0):

| Dependency | Version |
|---|---|
| Gradle (wrapper) | 9.9.4 |
| AGP | 9.5.3 |
| Kotlin (+ serialization, compose plugins) | 2.5.0 |
| Compose BOM | 2026.12.00 |
| Activity Compose | 1.13.1 |
| Lifecycle | 2.11.1 |
| Room | 2.8.5 (KSP 2.3.16) |
| Ktor client | 3.6.3 |
| kotlinx-serialization-json | 1.13.0 |
| coroutines | 1.11.0 |
| WorkManager | 2.12.0 |
| security-crypto (Keystore) | 1.1.0 (+ tink-android 1.24.0 constraint) |
| JUnit | 4.13.2 |

Bumping a version is a change to that file — and per [Conventions](/torn-efficient/development/conventions/), new dependencies require justification in the PR description. The build also enables dependency locking (`lockAllConfigurations()` in `app/build.gradle.kts`), so resolved versions are pinned and any drift shows up in the lockfile diff.

## Build & run commands

```bash
./gradlew assembleDebug          # build the debug APK
./gradlew testDebugUnitTest      # unit tests (no emulator needed)
./gradlew lintDebug              # Android Lint
./gradlew assembleRelease        # signed release — needs signing config
```

`assembleRelease` without a signing config produces an unsigned APK, and the Release workflow refuses to ship one. Signing credentials are never committed — see `docs/release-signing.md`.

Testing in parallel with other agents on the shared Waydroid instance? Add `-PagentId=<slug>` to build a side-by-side applicationId — see [Build & run → Parallel device testing](/torn-efficient/getting-started/build-run/).

## Testing without an emulator

Unit tests run on the JVM: networking uses Ktor's `MockEngine`, Room runs in-memory. CI needs no emulator either — see [Testing](/torn-efficient/development/testing/).

---

**Related**
- [Getting started → Build & run](/torn-efficient/getting-started/build-run/)
- [Development → Testing](/torn-efficient/development/testing/)
- [Development → CI & push guard](/torn-efficient/development/ci-push-guard/)
