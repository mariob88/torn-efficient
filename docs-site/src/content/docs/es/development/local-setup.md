---
title: 'Entorno local'
description: 'JDK 17, Android SDK 35, catálogo de versiones y ejecución del proyecto localmente.'
sidebar:
  label: 'Entorno local'
  order: 0
---

Todo se ejecuta desde el wrapper de Gradle commitado — no hace falta instalar Gradle localmente.

## Prerrequisitos

- **JDK 17** (Temurin recomendado) — la toolchain está fijada en `app/build.gradle.kts` (`jvmToolchain(17)`), así que cualquier JDK 17 sirve.
- **Android SDK** con API 35 (`compileSdk = 35`). Apunta Gradle a él o bien definiendo `ANDROID_HOME` o bien con un `local.properties` con `sdk.dir=…` (nunca commitado).
- Un checkout git del repo.

## Clonar y activar la protección de push

```bash
git clone https://github.com/mariob88/torn-efficient.git
cd torn-efficient
git config core.hooksPath hooks   # activa la guardia "sin push directo"
./gradlew assembleDebug           # verifica que el build funciona
```

La guardia `hooks/pre-push` rechaza localmente cualquier push directo a `main` o `develop`; el Push guard de CI es la segunda línea de defensa. Ver [CI y protección de push](/torn-efficient/es/development/ci-push-guard/).

## Catálogo de versiones

Todas las versiones de dependencias viven en un solo lugar, `gradle/libs.versions.toml`. El fijado actual (a fecha de v0):

| Dependencia | Versión |
|---|---|
| AGP | 8.7.3 |
| Kotlin (+ plugins serialization, compose) | 2.1.0 |
| Compose BOM | 2024.12.01 |
| Room | 2.6.1 (KSP 2.1.0-1.0.29) |
| Ktor client | 3.0.3 |
| kotlinx-serialization-json | 1.7.3 |
| coroutines | 1.9.0 |
| WorkManager | 2.10.0 |
| security-crypto (Keystore) | 1.1.0 (+ restricción tink-android 1.24.0) |
| JUnit | 4.13.2 |

Subir una versión es un cambio en ese archivo — y según [Convenciones](/torn-efficient/es/development/conventions/), las nuevas dependencias requieren justificación en la descripción del PR. El build también activa el bloqueo de dependencias (`lockAllConfigurations()` en `app/build.gradle.kts`), así que las versiones resueltas quedan fijadas y cualquier desviación aparece en la diff del lockfile.

## Comandos de build y ejecución

```bash
./gradlew assembleDebug          # compila el APK debug
./gradlew testDebugUnitTest      # tests unitarios (sin emulador)
./gradlew lintDebug              # Android Lint
./gradlew assembleRelease        # release firmado — requiere config de firma
```

`assembleRelease` sin config de firma produce un APK sin firmar, y el workflow de Release se niega a distribuir uno. Las credenciales de firma nunca se commitan — ver `docs/release-signing.md`.

## Probar sin emulador

Los tests unitarios corren en JVM: la red usa el `MockEngine` de Ktor y Room corre en memoria. CI tampoco necesita emulador — ver [Pruebas](/torn-efficient/es/development/testing/).

---

**Relacionado**
- [Primeros pasos → Compilar y ejecutar](/torn-efficient/es/getting-started/build-run/)
- [Desarrollo → Pruebas](/torn-efficient/es/development/testing/)
- [Desarrollo → CI y protección de push](/torn-efficient/es/development/ci-push-guard/)
