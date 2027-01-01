---
title: 'Requirements'
description: 'System requirements and prerequisites for building torn-efficient.'
sidebar:
  label: 'Requirements'
  order: 0
---

## Build environment

| Tool | Version | Notes |
|------|---------|-------|
| **JDK** | 17 (Temurin/OpenJDK) | Required by AGP 9 / Gradle 9.x |
| **Android SDK** | API 37.2 (compileSdk) | `ANDROID_HOME` or `local.properties` |
| **Gradle** | Wrapper included | `./gradlew` — no separate install needed |
| **OS** | Linux, macOS, Windows | Linux recommended for Waydroid |

## Device / emulator

- **minSdk**: 24 (Android 7.0 Nougat)
- **targetSdk**: 35
- **Arch**: arm64-v8a or x86_64
- **Recommended**: Waydroid (see below) or physical device with USB debugging

### Waydroid (Linux)

The project uses a Waydroid instance for on-device verification:

```bash
# Start Waydroid session
waydroid session start

# Verify connection
adb devices
# Should show: 192.168.240.112:5555  device
```

The IP `192.168.240.112:5555` is the default Waydroid ADB endpoint. Adjust if yours differs.

Multiple agents testing against the one instance at the same time? Each stream builds its own applicationId with `-PagentId=<slug>` and serializes device-wide operations with `tools/device-lock` — see [Build & run → Parallel device testing](/torn-efficient/getting-started/build-run/).

## IDE

- **Android Studio** Koala (2024.1.2) or later
- **IntelliJ IDEA** with Android plugin
- **VS Code** with Kotlin and Gradle extensions (limited Compose preview support)

## Network

- Internet access for Gradle dependency resolution (first build)
- Torn API access (https://api.torn.com) for runtime data

## Optional

- **ImageMagick** (`magick` or `convert`) for screenshot optimization script
- **Node.js 24** + npm for documentation site (`docs-site/`)

---

**Related**

- [Build & run](/torn-efficient/getting-started/build-run/)
- [First launch & API key](/torn-efficient/getting-started/first-launch/)
- [Development → Local setup](/torn-efficient/development/local-setup/)