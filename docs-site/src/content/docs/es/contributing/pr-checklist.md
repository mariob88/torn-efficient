---
title: 'Checklist de PR'
description: 'Ejecuta esto antes de abrir o actualizar una PR — build, tests, lint, comprobación en dispositivo, docs, secretos.'
sidebar:
  label: 'Checklist de PR'
  order: 2
---

Recorre esta lista de arriba abajo antes de abrir (o actualizar) un pull request. La CI te atrapará la mayoría de los puntos mecánicos, pero la comprobación en dispositivo y las actualizaciones de docs son cosa tuya.

## Mecánico (la CI lo aplica — haz que pase localmente primero)

- [ ] **Tests en verde** — `./gradlew testDebugUnitTest`
- [ ] **Lint limpio** — `./gradlew lintDebug` (no desactives ni debilites reglas para que pase)
- [ ] **La APK compila** — `./gradlew assembleDebug` (JDK 17)
- [ ] **Sin secretos** — ninguna clave API, token, keystore o credencial en el diff. El keystore de release vive en los secretos de GitHub Actions; nunca en el repo.

## Comprobación en dispositivo (obligatoria para cualquier cambio de la app)

Los tests de la CI son solo JVM por diseño, así que *tú* eres el parque de dispositivos:

- [ ] Instala la APK de debug en la instancia activa de Waydroid:
  `adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk`
- [ ] Lánzala (`am start -n com.torn.efficient/.MainActivity`) y **ejercita cada pantalla que tu cambio toca** — navega con `adb shell input tap/swipe`.
- [ ] Toma screenshots (`adb exec-out screencap -p`) y revisa `logcat` buscando crashes.
- [ ] Arregla cualquier crash, error o regresión visual encontrada y vuelve a verificar. "Hecho" solo está permitido cuando la app funciona en el dispositivo.

## Contenido y proceso

- [ ] **Un cambio lógico por commit**, en formato Conventional Commits (ver [Commits y PRs](/torn-efficient/es/contributing/commits-prs/)).
- [ ] **Docs actualizadas en la misma PR** si cambiaste el workflow, la build, el tooling o el comportamiento público (`README.md`, `docs/gitflow.md`, `AGENTS.md`, este sitio).
- [ ] **Sin nuevas dependencias** sin una justificación clara declarada en la descripción de la PR (mantén la app ligera — ver [Convenciones](/torn-efficient/es/development/conventions/)).
- [ ] **Versiones del SDK/toolchain sin cambios** salvo que una decisión explícita esté registrada en la PR.
- [ ] El nombre de la rama sigue el [Flujo de ramas](/torn-efficient/es/contributing/git-flow/) (`feature/*`, `fix/*`, `chore/*` desde `develop`; `hotfix/*` desde `main`).
- [ ] La PR apunta a la rama correcta: `develop` para todo, `main` solo para releases y hotfixes.
- [ ] **No fusionar** — una PR se fusiona solo cuando la CI está en verde y el propietario la ha revisado ([ADR-006](/torn-efficient/es/project/decisions/adr-006-owner-review-required/)).

---

**Relacionado**
- [Contribuir → Flujo de ramas](/torn-efficient/es/contributing/git-flow/)
- [Desarrollo → CI y protección de push](/torn-efficient/es/development/ci-push-guard/)
- [Desarrollo → Pruebas](/torn-efficient/es/development/testing/)
