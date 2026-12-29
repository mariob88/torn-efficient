---
title: 'PR checklist'
description: 'Run this before opening or updating a PR — build, tests, lint, on-device check, docs, secrets.'
sidebar:
  label: 'PR checklist'
  order: 2
---

Go through this list top to bottom before you open (or update) a pull request. CI will catch most of the mechanical items for you, but the on-device check and the doc updates are yours to do.

## Mechanical (CI enforces these — make them pass locally first)

- [ ] **Tests green** — `./gradlew testDebugUnitTest`
- [ ] **Lint clean** — `./gradlew lintDebug` (do not disable or weaken rules to make it pass)
- [ ] **APK builds** — `./gradlew assembleDebug` (JDK 17)
- [ ] **No secrets** — no API keys, tokens, keystores, or credentials in the diff. The release keystore lives in GitHub Actions secrets; never in the repo.

## On-device check (mandatory for any app change)

CI tests are JVM-only by design, so *you* are the device farm:

- [ ] Install the debug APK on the active Waydroid instance:
  `adb -s 192.168.240.112:5555 install -r app/build/outputs/apk/debug/app-debug.apk`
- [ ] Launch it (`am start -n com.torn.efficient/.MainActivity`) and **exercise every screen your change touches** — navigate with `adb shell input tap/swipe`.
- [ ] Take screenshots (`adb exec-out screencap -p`) and check `logcat` for crashes.
- [ ] **Parallel agents on the one Waydroid?** Build with `-PagentId=<slug>` so your APK installs as `com.torn.efficient.<slug>` side-by-side, launch with the fully-qualified component (`am start -n com.torn.efficient.<slug>/com.torn.efficient.MainActivity`), reset state with `pm clear com.torn.efficient.<slug>`, and serialize device-wide ops (Waydroid restarts) with `tools/device-lock` — see [Build & run](/torn-efficient/getting-started/build-run/).
- [ ] Fix any crash, error, or visual regression found, then re-verify. "Done" is only allowed once the app works on the device.

## Content & process

- [ ] **One logical change per commit**, Conventional Commits format (see [Commits & PRs](/torn-efficient/contributing/commits-prs/)).
- [ ] **Docs updated in the same PR** if you changed the workflow, build, tooling, or public behavior (`README.md`, `docs/gitflow.md`, `AGENTS.md`, this site).
- [ ] **No new dependencies** without a clear justification stated in the PR description (keep the app light — see [Conventions](/torn-efficient/development/conventions/)).
- [ ] **SDK/toolchain versions unchanged** unless an explicit decision is recorded in the PR.
- [ ] Branch naming follows [Git flow](/torn-efficient/contributing/git-flow/) (`feature/*`, `fix/*`, `chore/*` from `develop`; `hotfix/*` from `main`).
- [ ] PR targets the right branch: `develop` for everything, `main` only for releases and hotfixes.
- [ ] **Do not merge** — a PR is merged only after CI is green and the owner has reviewed it ([ADR-006](/torn-efficient/project/decisions/adr-006-owner-review-required/)).

---

**Related**
- [Contributing → Git flow](/torn-efficient/contributing/git-flow/)
- [Development → CI & push guard](/torn-efficient/development/ci-push-guard/)
- [Development → Testing](/torn-efficient/development/testing/)
