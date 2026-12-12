---
title: 'Compilar y ejecutar'
description: 'Comandos para compilar, probar, hacer lint y ejecutar torn-efficient en un dispositivo.'
sidebar:
  label: 'Compilar y ejecutar'
  order: 1
---

## Comandos rápidos

```bash
# Ejecutar tests unitarios + lint (puerta de CI)
./gradlew testDebugUnitTest lintDebug

# Compilar APK debug
./gradlew assembleDebug

# Instalar en Waydroid
adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk

# Lanzar app
adb -s 192.168.240.112:5555 shell am start -n com.torn.efficient/.MainActivity
```

## Tareas de Gradle

| Tarea | Propósito |
|-------|-----------|
| `assembleDebug` | Compila APK debug (genera app/build/outputs/apk/debug/app-debug.apk) |
| `assembleRelease` | Compila APK release (requiere config de firma) |
| `testDebugUnitTest` | Ejecuta tests JUnit (sin emulador) |
| `lintDebug` | Ejecuta Android Lint |

> El proyecto **no** configura actualmente ktlint ni detekt. El estilo se impone por revisión y el paso de lint de CI.

## Verificación de compilación (obligatoria para cambios en la app)

Por `AGENTS.md §3`, todo cambio en la app debe verificarse en dispositivo:

1. **Compilar**: `./gradlew assembleDebug`
2. **Instalar**: `adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk`
3. **Lanzar**: `adb -s 192.168.240.112:5555 shell am start -n com.torn.efficient/.MainActivity`
4. **Ejercitar**: Navegar pantallas cambiadas (tap/swipe via `adb shell input`)
5. **Verificar**: Captura (`adb exec-out screencap -p`) + `logcat` para crashes

## Problemas comunes

| Error | Solución |
|-------|----------|
| `SDK location not found` | Define `ANDROID_HOME` o crea `local.properties` con `sdk.dir=/ruta/a/sdk` |
| `JDK 17 required` | Instala Temurin 17: `sudo apt install temurin-17-jdk` o usa SDKMAN |
| `adb: device not found` | Inicia Waydroid: `waydroid session start` |
| `Keystore error on install` | Desinstala primero: `adb uninstall com.torn.efficient` |

## Comandos de CI

El workflow de GitHub Actions (`.github/workflows/ci.yml`) tiene dos trabajos:

1. **Revisión de dependencias (SCA)** — `dependency-review-action`, falla con hallazgos de runtime de baja severidad. Solo en eventos de pull request: necesita una ref base y una ref head que un push no proporciona.
2. **Compilar y probar** — escaneo de secretos, validación del wrapper de Gradle, y luego en JDK 17:

```bash
./gradlew testDebugUnitTest --stacktrace
./gradlew lintDebug --stacktrace
./gradlew assembleDebug
```

Sin emulador — los tests unitarios usan un `MockEngine` mock de Ktor y Room en memoria.

---

**Relacionado**

- [Requisitos](/torn-efficient/es/getting-started/requirements/)
- [Primer arranque y clave API](/torn-efficient/es/getting-started/first-launch/)
- [Desarrollo → Pruebas](/torn-efficient/es/development/testing/)
- [Desarrollo → CI y protección de push](/torn-efficient/es/development/ci-push-guard/)