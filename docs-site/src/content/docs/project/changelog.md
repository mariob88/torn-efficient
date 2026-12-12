---
title: 'Changelog'
description: 'What shipped in each release, grouped by version and linked to the PRs that made it.'
sidebar:
  label: 'Changelog'
  order: 1
---

Human-curated, newest first. App releases are cut from `main` (tagged `vX.Y.Z`); every entry links the PR(s) that delivered it. Documentation and CI-only changes are listed briefly — see the [release flow](/torn-efficient/development/release-flow/) for how versions are cut.

## v0.2.2 — 2026-12-12

Clock-app timers and open-source licensing.

- **Clock-app timers** — double-tapping an energy, nerve, travel or cooldown card now arms a real timer in the system Clock app (`ACTION_SET_TIMER`), so it shows up under Clock → Timer and rings on its own; devices without a clock app keep the exact-alarm plus notification fallback ([#59](https://github.com/mariob88/torn-efficient/pull/59))
- **Licensing** — the project moves to GPL-3.0-or-later, with the licence and open-source wording documented ([#58](https://github.com/mariob88/torn-efficient/pull/58))
- **CI** — the push guard now inspects only first-parent commits, so release back-merges no longer trip it ([#56](https://github.com/mariob88/torn-efficient/pull/56))

## v0.2.1 — 2026-12-11

Toolchain and dependency refresh — no user-facing feature changes.

- **Toolchain** — Kotlin 2.5.0, AGP 9.4.1, Gradle 9.8.1, KSP 2.3.15 and Room 2.8.5 (required under KSP2) ([#51](https://github.com/mariob88/torn-efficient/pull/51))
- **Runtime dependencies** — Compose BOM 2026.12.00, ktor 3.6.2, kotlinx-serialization 1.13.0, coroutines 1.11.0 and WorkManager 2.12.0; `compileSdk` 37.2 (`targetSdk` stays 35) ([#53](https://github.com/mariob88/torn-efficient/pull/53))
- **CI** — dependabot now targets `develop`, and action SHAs are pinned across workflows ([#52](https://github.com/mariob88/torn-efficient/pull/52))

## v0.2.0 — 2026-12-11

The full v0 app, released to `main` for the first time. Highlights since v0.1.0:

- **v0 core** — offline-first status screen with animated bars, glance cards, faction war window, events & forums, chain, account, notifications and theming ([#5](https://github.com/mariob88/torn-efficient/pull/5), [#6](https://github.com/mariob88/torn-efficient/pull/6), [#7](https://github.com/mariob88/torn-efficient/pull/7), [#10](https://github.com/mariob88/torn-efficient/pull/10), [#11](https://github.com/mariob88/torn-efficient/pull/11), [#13](https://github.com/mariob88/torn-efficient/pull/13), [#15](https://github.com/mariob88/torn-efficient/pull/15))
- **Glance-card animations** — travel, cooldowns, city bank, job and faction backdrops ([#14](https://github.com/mariob88/torn-efficient/pull/14), [#16](https://github.com/mariob88/torn-efficient/pull/16), [#17](https://github.com/mariob88/torn-efficient/pull/17), [#18](https://github.com/mariob88/torn-efficient/pull/18))
- **Double-tap timers** — energy, nerve, travel and cooldowns cards ([#19](https://github.com/mariob88/torn-efficient/pull/19))
- **Security hardening** — 16 findings resolved, dependency supply-chain checks ([#21](https://github.com/mariob88/torn-efficient/pull/21), [#22](https://github.com/mariob88/torn-efficient/pull/22))
- **Documentation site** — this site: content, Spanish translation, diagrams, design system and governance ([#23](https://github.com/mariob88/torn-efficient/pull/23)–[#35](https://github.com/mariob88/torn-efficient/pull/35))

## v0.1.0 — 2026-11-30

Initial release: the app skeleton and contribution guardrails.

- **Release tooling** — `versionCode`/`versionName` set to `0.1.0`, pre-push hook blocking direct pushes to protected branches, CI push guard ([#1](https://github.com/mariob88/torn-efficient/pull/1))
- **Skeleton app** — minimal Kotlin/Compose project with CI and [git flow](/torn-efficient/contributing/git-flow/) documentation

> Note: the v0 feature set above was developed on `develop` after this tag; it shipped in [v0.2.0](#v020--2026-12-11).

---

**Related**
- [Development → Release flow](/torn-efficient/development/release-flow/)
- [Project → Roadmap & scope](/torn-efficient/project/roadmap/)
