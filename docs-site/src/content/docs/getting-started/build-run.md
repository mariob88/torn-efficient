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

## Parallel device testing

Multiple agents (or humans) may test against the **same Waydroid instance** at the same time. A plain `install -r` clobbers the other agents' app, so give each test stream its own applicationId:

```bash
# Build as com.torn.efficient.<slug> (slug is sanitized to [a-z0-9_])
./gradlew assembleDebug -PagentId=my-feature
AGENT_ID=my-feature ./gradlew assembleDebug   # equivalent, via env var

adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk

# Launch: the activity class keeps the namespace package, so a suffixed build
# needs the fully-qualified component (the relative .MainActivity form
# resolves against the suffixed package and fails)
adb -s 192.168.240.112:5555 shell am start -n com.torn.efficient.my-feature/com.torn.efficient.MainActivity
```

The suffix applies to **debug builds only** — release keeps `com.torn.efficient`. Each variant has its own data directory: `adb shell pm clear com.torn.efficient.my-feature` resets one agent's state without touching the others or restarting the container.

Device-wide operations — restarting the Waydroid session, changing density/locale/rotation — affect the whole container and must not run concurrently. Serialize them with the flock wrapper:

```bash
tools/device-lock waydroid session stop
tools/device-lock -- sh -c 'waydroid session stop && waydroid session start'
```

Per-package operations (`install -r`, `am start`, `pm clear`, `screencap`, `logcat`) are safe to run in parallel without the lock. Override the lockfile with `TORN_DEVICE_LOCK` and the wait timeout with `TORN_LOCK_TIMEOUT` (default 600 s).

Once a verification is finished, remove that agent's test build so the container doesn't accumulate stale packages:

```bash
tools/test-packages list                 # installed com.torn.efficient.<slug> packages
tools/test-packages uninstall my-feature # remove one
tools/test-packages uninstall --all      # remove every suffixed test build
```

The script never touches the base `com.torn.efficient` install. Point it at a specific device with `TORN_ADB_SERIAL`.

## Common issues

| Error | Fix |
|-------|-----|
| `SDK location not found` | Set `ANDROID_HOME` or create `local.properties` with `sdk.dir=/path/to/sdk` |
| `JDK 17 required` | Install Temurin 17: `sudo apt install temurin-17-jdk` or use SDKMAN |
| `adb: device not found` | Start Waydroid: `waydroid session start` |
| `Keystore error on install` | Uninstall first: `adb uninstall com.torn.efficient` |
| `Activity class … does not exist` launching a suffixed build | Use the fully-qualified component: `am start -n com.torn.efficient.<slug>/com.torn.efficient.MainActivity` — the relative `.MainActivity` form resolves against the suffixed package |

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