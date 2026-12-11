---
title: 'Reglas para agentes'
description: 'Las reglas de trabajo para agentes de IA (y humanos) en este repositorio — un resumen del AGENTS.md canónico.'
sidebar:
  label: 'Reglas para agentes'
  order: 4
---

Este repositorio se trabaja con agentes de codificación de IA además de humanos, y lleva un único reglamento compartido: [`AGENTS.md`](https://github.com/mariob88/torn-efficient/blob/main/AGENTS.md) en la raíz del repo. **Ese archivo es el canónico** — esta página es un resumen para orientarse; si alguna vez discrepan, el archivo manda. Lee el archivo completo antes de hacer cualquier cambio.

## Lo que dice, en corto

### Ramas y PRs (obligatorio)
- Solo git flow: [las reglas completas aquí](/torn-efficient/es/contributing/git-flow/). `feature/*`, `fix/*`, `chore/*` salen de `develop`; `hotfix/*` de `main`.
- **Todos los cambios entran por pull request.** Nunca hacer push directamente a `main` o `develop` — el hook local pre-push (`hooks/pre-push`) lo bloquea y la CI [Push guard](/torn-efficient/es/development/ci-push-guard/) falla cualquier commit no de merge que de alguna forma llegue.
- El único bypass `--no-verify` autorizado es el back-merge desde `main` hacia `develop` durante una release.

### Commits
- Solo [Conventional Commits](/torn-efficient/es/contributing/commits-prs/), un cambio lógico por commit, PRs pequeñas y enfocadas.

### Build y puertas de calidad
- Antes de cualquier PR: `./gradlew testDebugUnitTest lintDebug`.
- **La comprobación en dispositivo es obligatoria** antes de declarar nada terminado — compilar el APK de debug, instalarlo en la instancia de Waydroid, ejercitar las pantallas tocadas, revisar screenshots y logcat (ver [Checklist de PR](/torn-efficient/es/contributing/pr-checklist/)).
- Nunca desactivar, debilitar ni borrar tests, lint o CI para que un cambio pase.

### Restricciones de la app
- **Solo Kotlin** para código nuevo; nada de Java.
- Mantener la app fluida y ligera: sin nuevas dependencias, plugins o frameworks sin justificación en la descripción de la PR.
- `minSdk = 24`, `targetSdk = 35`, `compileSdk = 37.2` — sin subir SDK ni toolchain sin una decisión explícita registrada en la PR.
- Sin secretos, tokens o keystores en el repo.

### Documentación
- Los cambios de workflow, build, tooling o comportamiento público actualizan el doc correspondiente (`README.md`, `docs/gitflow.md`, `AGENTS.md`) **en la misma PR**. La documentación del sitio sigue [Contribución de docs](/torn-efficient/es/contributing/docs-contribution/).

### Reglas de trabajo para agentes
- Seguir trabajando hasta completar la tarea entera; no parar a reportar progreso.
- Nunca terminar un mensaje anunciando el siguiente paso — ejecutarlo inmediatamente.
- Solo terminar cuando todo esté implementado y verificado que compila/ejecuta.
- La exploración del código (búsquedas multi-archivo, trazado de dependencias) se delega primero a un subagente de exploración; las lecturas directas de archivos concretos se hacen una vez conocidos los paths.

### Reglas extra del propietario
- **No fusionar PRs sin el consentimiento explícito o la revisión del propietario** — ver [ADR-006 · No PR merged without owner review](/torn-efficient/es/project/decisions/adr-006-owner-review-required/).

---

**Relacionado**
- [Contribuir → Flujo de ramas](/torn-efficient/es/contributing/git-flow/)
- [Contribuir → Checklist de PR](/torn-efficient/es/contributing/pr-checklist/)
- [Desarrollo → CI y protección de push](/torn-efficient/es/development/ci-push-guard/)
