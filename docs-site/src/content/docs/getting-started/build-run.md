---
title: 'Build & run'
description: 'Commands to build, test, lint, and run torn-efficient on a device.'
sidebar:
  label: 'Build & run'
  order: 1
---

## Quick commands

```bash
# Run unit tests + lint (CI gate)
./gradlew testDebugUnitTest lintDebug

# Build debug APK
./gradlew assembleDebug

# Install on Waydroid
adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk

# Launch app
adb -s 192.168.240.112:5555 shell am start -n com.torn.efficient/.MainActivity
```

## Gradle tasks

| Task | Purpose |
|------|---------|
| `assembleDebug` | Build debug APK (outputs to app/build/outputs/apk/debug/app-debug.apk) |
| `assembleRelease` | Build release APK (requires signing config) |
| `testDebugUnitTest` | Run JUnit tests (no emulator needed) |
| `lintDebug` | Run Android Lint |

> The project does **not** currently configure ktlint or detekt. Style is enforced by review and the CI lint step.

## Build verification (mandatory for app changes)

Per `AGENTS.md §3`, every app change must be verified on-device:

1. **Build**: `./gradlew assembleDebug`
2. **Install**: `adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk`
3. **Launch**: `adb -s 192.168.240.112:5555 shell am start -n com.torn.efficient/.MainActivity`
4. **Exercise**: Navigate changed screens (tap/swipe via `adb shell input`)
5. **Verify**: Screenshot (`adb exec-out screencap -p`) + `logcat` for crashes

## Common issues

| Error | Fix |
|-------|-----|
| `SDK location not found` | Set `ANDROID_HOME` or create `local.properties` with `sdk.dir=/path/to/sdk` |
| `JDK 17 required` | Install Temurin 17: `sudo apt install temurin-17-jdk` or use SDKMAN |
| `adb: device not found` | Start Waydroid: `waydroid session start` |
| `Keystore error on install` | Uninstall first: `adb uninstall com.torn.efficient` |

## CI commands

The GitHub Actions workflow (`.github/workflows/ci.yml`) has two jobs:

1. **Dependency review (SCA)** — `dependency-review-action`, fails on low-severity runtime findings. Pull-request events only: it needs a base and head ref that a push does not provide.
2. **Build and test** — secret scan, Gradle wrapper validation, then on JDK 17:

```bash
./gradlew testDebugUnitTest --stacktrace
./gradlew lintDebug --stacktrace
./gradlew assembleDebug
```

No emulator — unit tests use a mock Ktor `MockEngine` and in-memory Room.

---

**Related**

- [Requirements](/torn-efficient/getting-started/requirements/)
- [First launch & API key](/torn-efficient/getting-started/first-launch/)
- [Development → Testing](/torn-efficient/development/testing/)
- [Development → CI & push guard](/torn-efficient/development/ci-push-guard/)