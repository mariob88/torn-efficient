---
title: 'CI y protección de push'
description: 'Lo que ejecuta la CI en cada cambio y cómo se bloquean los pushes directos a main/develop.'
sidebar:
  label: 'CI y protección de push'
  order: 2
---

Dos capas aplican la regla "todos los cambios pasan por pull requests": un hook de git local y la CI. GitHub Free no puede exigir PRs a nivel de servidor en repos privados, así que el cumplimiento es a mejor esfuerzo — pero falla con estrépito si se elude.

## El workflow `CI` (`.github/workflows/ci.yml`)

Se ejecuta en cada push a `main`/`develop` y en todos los pull requests. Dos jobs:

### 1. Revisión de dependencias (SCA)
Se ejecuta **solo en pull requests**: `dependency-review-action` necesita una ref base y una ref head, que un evento `push` no proporciona. Usa `fail-on-severity: low` para el alcance runtime — una nueva dependencia con un hallazgo de severidad baja, aunque sea mínima, hace fallar la build. Este es el diente tras la regla "no hay nuevas dependencias sin justificación". Los pushes a `main`/`develop` omiten el job, porque las dependencias solo cambian mediante PRs.

### 2. Build y pruebas
Pasos, en orden:

1. **Búsqueda de secretos (a mejor esfuerzo)** — falla si algún archivo versionado parece una credencial (`keystore.properties`, `local.properties`, `*.jks`/`*.keystore`/`*.p12`/`*.pem`/`*.key`) o contiene patrones de secretos (claves privadas PEM, AWS `AKIA…`, Google `AIza…`, tokens de GitHub).
2. **Validar el wrapper de Gradle** — `gradle/actions/wrapper-validation`.
3. **JDK 17** (Temurin) + configuración de Gradle.
4. `./gradlew testDebugUnitTest --stacktrace`
5. `./gradlew lintDebug --stacktrace`
6. `./gradlew assembleDebug`

Este job es **obligatorio para cualquier fusión**. No lo desactives ni lo debilites para que un cambio pase (AGENTS.md §3).

## El workflow `Push guard` (`.github/workflows/push-guard.yml`)

Solo se ejecuta en pushes a `main`/`develop`. Inspecciona los commits empujados: cualquier commit con **menos de dos padres** (es decir, que no es un commit de merge/squash-merge) cuyo asunto no termine en `(#N)` hace fallar la build con "Direct push detected". Solo pasan los commits de merge — lo que GitHub produce al fusionar una PR.

## El hook local (`hooks/pre-push`)

Después de clonar, ejecutar una vez:

```bash
git config core.hooksPath hooks
```

El hook rechaza cualquier push cuya ref remota sea `refs/heads/main` o `refs/heads/develop`, antes de que llegue al servidor. El **único** bypass autorizado es el back-merge desde `main` hacia `develop` durante una release (`git push --no-verify`) — ver [Flujo de releases](/torn-efficient/es/development/release-flow/).

## CI del sitio de documentación (`.github/workflows/docs.yml`)

Para cambios bajo `docs-site/**`: en PRs ejecuta `npm ci && npm run check` (`astro check` + build); en pushes a `main` compila y despliega el sitio Astro en GitHub Pages. El job de despliegue está limitado a `refs/heads/main`, así que incluso un `workflow_dispatch` desde otra rama compila pero nunca despliega.

---

**Relacionado**
- [Desarrollo → Entorno local](/torn-efficient/es/development/local-setup/)
- [Desarrollo → Flujo de releases](/torn-efficient/es/development/release-flow/)
- [Contribuir → Flujo de ramas](/torn-efficient/es/contributing/git-flow/)
