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
| `ktlintCheck` | Chequeo de estilo Kotlin (si configurado) |
| `detekt` | Análisis estático (si configurado) |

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

El workflow de GitHub Actions (`.github/workflows/ci.yml`) ejecuta:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Sin emulador — tests unitarios usan `MockEngine` para Ktor y Room en memoria.

---

**Relacionado**

- [Requisitos](/torn-efficient/es/getting-started/requirements/)
- [Primer arranque y clave API](/torn-efficient/es/getting-started/first-launch/)
- [Desarrollo → Pruebas](/torn-efficient/es/development/testing/)
- [Desarrollo → CI y protección de push](/torn-efficient/es/development/ci-push-guard/)