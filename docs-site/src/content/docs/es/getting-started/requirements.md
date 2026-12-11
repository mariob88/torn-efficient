---
title: 'Requisitos'
description: 'Requisitos del sistema y prerrequisitos para compilar torn-efficient.'
sidebar:
  label: 'Requisitos'
  order: 0
---

## Entorno de compilación

| Herramienta | Versión | Notas |
|-------------|---------|-------|
| **JDK** | 17 (Temurin/OpenJDK) | Requerido por AGP 9 / Gradle 9.x |
| **Android SDK** | API 37.2 (compileSdk) | `ANDROID_HOME` o `local.properties` |
| **Gradle** | Wrapper incluido | `./gradlew` — no instalación separada |
| **SO** | Linux, macOS, Windows | Linux recomendado para Waydroid |

## Dispositivo / emulador

- **minSdk**: 24 (Android 7.0 Nougat)
- **targetSdk**: 35
- **Arch**: arm64-v8a o x86_64
- **Recomendado**: Waydroid (ver abajo) o dispositivo físico con depuración USB

### Waydroid (Linux)

El proyecto usa una instancia de Waydroid para verificación en dispositivo:

```bash
# Iniciar sesión Waydroid
waydroid session start

# Verificar conexión
adb devices
# Debe mostrar: 192.168.240.112:5555  device
```

La IP `192.168.240.112:5555` es el endpoint ADB por defecto de Waydroid. Ajusta si la tuya es diferente.

## IDE

- **Android Studio** Koala (2024.1.2) o posterior
- **IntelliJ IDEA** con plugin Android
- **VS Code** con extensiones Kotlin y Gradle (soporte limitado de preview Compose)

## Red

- Acceso a Internet para resolución de dependencias Gradle (primera compilación)
- Acceso a API de Torn (https://api.torn.com) para datos en runtime

## Opcional

- **ImageMagick** (`magick` o `convert`) para script de optimización de capturas
- **Node.js 24** + npm para sitio de documentación (`docs-site/`)

---

**Relacionado**

- [Compilar y ejecutar](/torn-efficient/es/getting-started/build-run/)
- [Primer arranque y clave API](/torn-efficient/es/getting-started/first-launch/)
- [Desarrollo → Entorno local](/torn-efficient/es/development/local-setup/)