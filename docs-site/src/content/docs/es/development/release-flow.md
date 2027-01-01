---
title: 'Flujo de releases'
description: 'Cómo una release pasa de develop a un APK firmado con tag y a su GitHub Release — incluido el único --no-verify autorizado.'
sidebar:
  label: 'Flujo de releases'
  order: 3
---

Una release es una PR desde `develop` hacia `main`, seguida de un tag anotado en `main`. El tag dispara el workflow `Release` (`.github/workflows/release.yml`), que construye y verifica un APK de release **firmado**, y después lo publica como GitHub Release.

## Pasos

1. **Abrir la PR de release** — `develop` → `main`. Debe estar revisada y en verde; fusionar con **squash**.
2. **Subir la versión** si es necesario — `versionCode` / `versionName` en `app/build.gradle.kts` (actualmente `10` / `"0.7.0"`). La subida de versión va en esta PR, no después del tag.
3. **Etiquetar el commit de release en `main`:**
   ```bash
   git checkout main && git pull origin main
   git tag -a v1.0.0 -m "release v1.0.0"
   git push origin v1.0.0
   ```
   Empujar el tag es lo que publica la release: el workflow adjunta `torn-efficient-v1.0.0.apk` y `SHA256SUMS` a la GitHub Release que crea, con notas generadas por GitHub.
4. **Back-merge hacia develop** — este es el **único `--no-verify` autorizado** del repo:
   ```bash
   git checkout develop && git merge main --no-ff
   git push --no-verify origin develop
   ```
   El hook rechazaría este push, pero solo lleva commits ya fusionados y revisados, así que `docs/gitflow.md` autoriza explícitamente el bypass. Ningún otro `--no-verify` es aceptable nunca.

## Qué hace el workflow Release

Con cualquier tag `v*` (o un dispatch manual), el job `signed-release`:

0. Espera a los revisores requeridos del entorno `release`, si ese entorno está configurado con ellos (Settings → Environments → `release`). Sin la puerta del entorno, una ejecución disparada por un tag compila de inmediato; el workflow por sí solo no impone la aprobación.
1. Decodifica el keystore de release desde el secreto `RELEASE_KEYSTORE_BASE64` — **falla si el secreto no está definido** (una release nunca puede quedar sin firmar en silencio).
2. Compila con `./gradlew assembleRelease`, con las variables de entorno de firma tomadas de secretos (`TORN_RELEASE_STORE_FILE`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`).
3. Ejecuta `apksigner verify` sobre el resultado y **falla si** el APK está sin firmar, firmado con una clave de debug (`CN=Android Debug`) o su SHA-256 de certificado no coincide con el secreto `RELEASE_CERT_SHA256`.
4. Con un tag `v*`, crea la GitHub Release con el nombre del tag (notas generadas por GitHub) y adjunta `torn-efficient-<tag>.apk` y `SHA256SUMS`. Es el único paso que necesita `contents: write`; el resto del job es de solo lectura.

Un dispatch manual solo construye y verifica, salvo que se lance sobre un tag. Reejecutar el job para una release existente reemplaza sus assets en lugar de fallar. Las credenciales de firma nunca se versionan; la configuración completa está en `docs/release-signing.md`.

## Hotfixes

Un hotfix sale de `main`, llega a `main` vía una PR con commit de merge, y luego se back-mergea hacia `develop` — mismo patrón, sin tag salvo que salga una release parcheada.

---

**Relacionado**
- [Contribuir → Flujo de ramas](/torn-efficient/es/contributing/git-flow/)
- [Desarrollo → CI y protección de push](/torn-efficient/es/development/ci-push-guard/)
- [Desarrollo → Entorno local](/torn-efficient/es/development/local-setup/)
