---
title: 'Changelog'
description: 'What shipped in each release, grouped by version and linked to the PRs that made it.'
sidebar:
  label: 'Changelog'
  order: 1
---

Human-curated, newest first. App releases are cut from `main` (tagged `vX.Y.Z`); every entry links the PR(s) that delivered it. Documentation and CI-only changes are listed briefly — see the [release flow](/torn-efficient/development/release-flow/) for how versions are cut.

## Unreleased (on `develop`)

The full v0 app is in development on `develop` and has not been released to `main` yet. Highlights since the initial release:

- **v0 core** — offline-first status screen with animated bars, glance cards, faction war window, events & forums, chain, account, notifications and theming ([#5](https://github.com/mariob88/torn-efficient/pull/5), [#6](https://github.com/mariob88/torn-efficient/pull/6), [#7](https://github.com/mariob88/torn-efficient/pull/7), [#10](https://github.com/mariob88/torn-efficient/pull/10), [#11](https://github.com/mariob88/torn-efficient/pull/11), [#13](https://github.com/mariob88/torn-efficient/pull/13), [#15](https://github.com/mariob88/torn-efficient/pull/15))
- **Glance-card animations** — travel, cooldowns, city bank, job and faction backdrops ([#14](https://github.com/mariob88/torn-efficient/pull/14), [#16](https://github.com/mariob88/torn-efficient/pull/16), [#17](https://github.com/mariob88/torn-efficient/pull/17), [#18](https://github.com/mariob88/torn-efficient/pull/18))
- **Double-tap timers** — energy, nerve, travel and cooldowns cards ([#19](https://github.com/mariob88/torn-efficient/pull/19))
- **Security hardening** — 16 findings resolved, dependency supply-chain checks ([#21](https://github.com/mariob88/torn-efficient/pull/21), [#22](https://github.com/mariob88/torn-efficient/pull/22))
- **Documentation site** — this site: content, Spanish translation, diagrams and design system ([#23](https://github.com/mariob88/torn-efficient/pull/23)–[#33](https://github.com/mariob88/torn-efficient/pull/33))

## v0.1.0 — 2026-11-30

Initial release: the app skeleton and contribution guardrails.

- **Release tooling** — `versionCode`/`versionName` set to `0.1.0`, pre-push hook blocking direct pushes to protected branches, CI push guard ([#1](https://github.com/mariob88/torn-efficient/pull/1))
- **Skeleton app** — minimal Kotlin/Compose project with CI and [git flow](/torn-efficient/contributing/git-flow/) documentation

> Note: the v0 feature set above was developed on `develop` after this tag; it ships in the next release cut from `main`.

---

**Related**
- [Development → Release flow](/torn-efficient/development/release-flow/)
- [Project → Roadmap & scope](/torn-efficient/project/roadmap/)
