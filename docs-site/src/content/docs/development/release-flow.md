---
title: 'Release flow'
description: 'How a release goes from develop to a tagged, signed APK — including the one authorized --no-verify.'
sidebar:
  label: 'Release flow'
  order: 3
---

A release is a PR from `develop` to `main`, followed by an annotated tag on `main`. The tag triggers the `Release` workflow (`.github/workflows/release.yml`), which builds and verifies a **signed** release APK.

## Steps

1. **Open the release PR** — `develop` → `main`. It must be reviewed and green; merge with **squash**.
2. **Bump the version** if needed — `versionCode` / `versionName` in `app/build.gradle.kts` (currently `2` / `"0.2.0"`). The bump belongs in this PR, not after the tag.
3. **Tag the release commit on `main`:**
   ```bash
   git checkout main && git pull origin main
   git tag -a v1.0.0 -m "release v1.0.0"
   git push origin v1.0.0
   ```
4. **Back-merge into develop** — this is the **one authorized `--no-verify`** in the repo:
   ```bash
   git checkout develop && git merge main --no-ff
   git push --no-verify origin develop
   ```
   The hook would reject this push, but it carries only already-merged, reviewed commits, so `docs/gitflow.md` explicitly authorizes the bypass. No other `--no-verify` is ever acceptable.

## What the Release workflow verifies

On any `v*` tag (or manual dispatch), the `signed-release` job:

1. Decodes the release keystore from the `RELEASE_KEYSTORE_BASE64` secret — **fails if the secret is unset** (a release can never be silently unsigned).
2. Builds with `./gradlew assembleRelease`, signing env vars from secrets (`TORN_RELEASE_STORE_FILE`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`).
3. Runs `apksigner verify` on the output and **fails if** the APK is unsigned, signed with a debug key (`CN=Android Debug`), or its certificate SHA-256 does not match the `RELEASE_CERT_SHA256` secret.

Signing credentials are never committed; the full setup is in `docs/release-signing.md`.

## Hotfixes

A hotfix branches from `main`, goes to `main` via a merge-commit PR, and is then back-merged into `develop` — same pattern, no tag required unless a patched release ships.

---

**Related**
- [Contributing → Git flow](/torn-efficient/contributing/git-flow/)
- [Development → CI & push guard](/torn-efficient/development/ci-push-guard/)
- [Development → Local setup](/torn-efficient/development/local-setup/)
