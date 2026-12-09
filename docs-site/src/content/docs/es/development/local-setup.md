---
title: 'Entorno local'
description: 'IDE, JDK, SDK, catálogo de versiones y ejecución del proyecto localmente.'
sidebar:
  label: 'Entorno local'
  order: 0
---

> **Nota:** Esta página es un marcador de posición. Contenido completo en Fase 3.

## Configuración de desarrollo local

### Prerrequisitos
- JDK 17 (Temurin recomendado)
- Android SDK (API 35)
- Android Studio Koala+ o IntelliJ con plugin Android

### Clonar y abrir

```bash
git clone https://github.com/mariob88/torn-efficient.git
cd torn-efficient
./gradlew assembleDebug  # Verificar que compila
```

Abrir en Android Studio → **File → Open** → seleccionar raíz del proyecto.

### Catálogo de versiones

Todas las versiones de dependencias en `gradle/libs.versions.toml`:

```toml
[versions]
kotlin = "2.0.0"
compose-bom = "2024.09.00"
ktor = "3.0.0"
room = "2.6.1"
# ...
```

Actualizar via `./gradlew dependencyUpdates` o Dependabot.

### Ejecutar tests

```bash
./gradlew testDebugUnitTest
```

Sin emulador — tests usan `MockEngine` y Room en memoria.

### Tareas Gradle útiles

```bash
./gradlew lintDebug           # Análisis estático
./gradlew ktlintCheck         # Estilo Kotlin (si configurado)
./gradlew detekt              # Análisis estático (si configurado)
./gradlew assembleDebug       # Compilar APK
```

---

**Relacionado**
- [Primeros pasos → Compilar y ejecutar](/torn-efficient/es/getting-started/build-run/)
- [Desarrollo → Pruebas](/torn-efficient/es/development/testing/)
- [Desarrollo → CI y protección de push](/torn-efficient/es/development/ci-push-guard/)