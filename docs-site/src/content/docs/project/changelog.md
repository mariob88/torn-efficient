---
title: 'Changelog'
description: 'What shipped in each release, grouped by version and linked to the PRs that made it.'
sidebar:
  label: 'Changelog'
  order: 1
---

Human-curated, newest first. App releases are cut from `main` (tagged `vX.Y.Z`); every entry links the PR(s) that delivered it. Documentation and CI-only changes are listed briefly — see the [release flow](/torn-efficient/development/release-flow/) for how versions are cut.

## v0.7.0 — 2027-01-01

The read-only Auctions tab, security hardening and a patched dependency refresh.

- **Auctions tab** — a fifth bottom tab browses Torn's global auction house read-only: Ongoing, History (completed sales) and My listings (Limited/sensitive-data key), unique-item rarity and bonus details, client-side filters (type, rarity, bonuses, damage/accuracy ranges, end window, bids, sort, name/seller, price bounds), automatic cursor paging with pull-to-refresh, and an Open auction house button for bidding or managing listings in the in-app browser; listings are kept in memory only, with no Room cache ([#133](https://github.com/mariob88/torn-efficient/pull/133))
- **Price history** — tapping any auction listing opens a per-item sheet with average, lowest and highest prices across up to the 200 most recent completed sales, a bonus-roll filter for uniques, and the individual sales list ([#133](https://github.com/mariob88/torn-efficient/pull/133))
- **Security hardening** — CodeQL analysis for the docs site and Android Lint SARIF upload to code scanning, a weekly npm Dependabot stream, full-tree secret scanning in CI, third-party cookies rejected in the main WebView while the OAuth popup keeps its session, and explicit documentation that the separate FFScouter key goes only to ffscouter.com ([#137](https://github.com/mariob88/torn-efficient/pull/137))
- **Security dependencies** — pinned patched build-tooling transitives (Bouncy Castle 1.87, Guava 33.8.0-jre, commons-lang3 3.22.0, httpclient 4.5.14, jose4j 0.9.7, jdom2 2.0.6.1) to clear the open Dependabot alerts, plus runtime updates to core-ktx 1.20.0, KSP 2.3.16 and Ktor 3.6.3 ([#131](https://github.com/mariob88/torn-efficient/pull/131), [#139](https://github.com/mariob88/torn-efficient/pull/139))
- **Social tab** — the unread-event dot is larger and gains a white ring so it stands out against the dark navigation bar ([#130](https://github.com/mariob88/torn-efficient/pull/130))
- **Tooling** — parallel device testing with a per-agent debug `applicationId` (`-PagentId=<slug>`) and a `device-lock` helper for shared Waydroid operations ([#132](https://github.com/mariob88/torn-efficient/pull/132))

## v0.6.0 — 2026-12-18

Status-tab polish, live cooldowns and the Social unread-event dot.

- **Status header** — the TC balance now opens the bank, the points balance sits as a muted line with a points icon under it (single tap opens the Points Store, double tap the Points Market), the map icon moves to the top-right next to the refresh icon (now bottom-right), and the travel/status pills open their matching travel, hospital or jail pages ([#104](https://github.com/mariob88/torn-efficient/pull/116), [#109](https://github.com/mariob88/torn-efficient/pull/112), [#120](https://github.com/mariob88/torn-efficient/pull/120))
- **Drug addiction** — a status pill shows Torn's brain-icon addiction percentage when you have one, and opens the travel page ([#107](https://github.com/mariob88/torn-efficient/pull/118))
- **Cooldowns & job cards** — booster and medical cooldowns appear alongside drug, education and organized-crime cooldowns; the Cooldowns card stays compact by showing three rows with a **Show more** control that zooms and expands the card to reveal the rest; tapping the Job card opens jobs.php ([#106](https://github.com/mariob88/torn-efficient/pull/113), [#105](https://github.com/mariob88/torn-efficient/pull/111), [#120](https://github.com/mariob88/torn-efficient/pull/120))
- **Social unread dot** — a red dot on the Social tab and an "N unseen events" line appear when Torn reports unseen events, driven by `user/newevents` only (forum activity never triggers it) and cleared when you remove your key ([#120](https://github.com/mariob88/torn-efficient/pull/120))
- **City map highlight** — the in-app browser city map marks spawned items with a local highlight-only overlay that reads data the page already loaded and never requests or collects anything ([#108](https://github.com/mariob88/torn-efficient/pull/119))
- **FFScouter key management** — change or remove the separate FFScouter key from the Account tab (with confirmation), even while estimates are toggled off, without touching your Torn key or local data ([#103](https://github.com/mariob88/torn-efficient/pull/115))
- **Profile links** — tapping your avatar on the Status or Account tab opens your Torn profile in the in-app browser ([#110](https://github.com/mariob88/torn-efficient/pull/114))

## v0.5.0 — 2026-12-17

Opt-in FFScouter battle-stat estimates, player avatars and account-tab fixes.

- **FFScouter estimates** — opt-in third-party battle-stat estimates from [ffscouter.com](https://ffscouter.com/): a gradient badge tinted by the FairFight ratio appears next to faction war members and chain target rows (both lists sortable by the estimate), and the player scout dialog gains a full estimates block; the account tab carries the toggle, key input and status line, all behind a two-key model — your Torn key is never sent to a third party ([#95](https://github.com/mariob88/torn-efficient/pull/95), [#97](https://github.com/mariob88/torn-efficient/pull/97), [#98](https://github.com/mariob88/torn-efficient/pull/98), [#99](https://github.com/mariob88/torn-efficient/pull/99), [#100](https://github.com/mariob88/torn-efficient/pull/100))
- **Player avatars** — real profile pictures from Torn's image CDN on the Status and Account tabs, with the letter circle as the permanent fallback ([#94](https://github.com/mariob88/torn-efficient/pull/94))
- **Forum rate governor** — forum requests now go through the shared rate governor like every other API call ([#93](https://github.com/mariob88/torn-efficient/pull/93))
- **Account-tab fixes** — a single identity row replaces the duplicated header block, and the energy recovery pace now follows donator status ([#101](https://github.com/mariob88/torn-efficient/pull/101))
- **Tooling** — force patched Bouncy Castle 1.85 for the lint tooling ([#91](https://github.com/mariob88/torn-efficient/pull/91))

## v0.4.0 — 2026-12-15

The Chain tab redesign: API-backed watcher, target lists and advanced search.

- **Chain watcher** — a foreground-service watcher monitors your faction's chain (15s default cadence, 30s idle) with confirmed alerts at 1:30 / 1:00 / 0:30 remaining and on chain end; exact-alarm wakes keep alerts on time in Doze ([#80](https://github.com/mariob88/torn-efficient/pull/80), [#87](https://github.com/mariob88/torn-efficient/pull/87))
- **Target list** — Ready/Unavailable sections fed by your Torn Targets/Enemies lists, a faction roster (the war enemy auto-loads), player ids/URLs or advanced search; drag to reorder, tap to attack, background status sweeps, delete-all actions and a 50-player cap shown in the header ([#85](https://github.com/mariob88/torn-efficient/pull/85), [#86](https://github.com/mariob88/torn-efficient/pull/86))
- **Advanced search** — Torn's full filter grammar (status, last action, gender, level/days ranges, factions) with quota-aware paging, Shuffle results, select-all and persisted filters; imported statuses refresh in the background instead of blocking the sheet ([#86](https://github.com/mariob88/torn-efficient/pull/86))
- **Fixes** — merged double-tap gestures so the status timer arms reliably ([#81](https://github.com/mariob88/torn-efficient/pull/81)); the in-app browser no longer cards 5xx pages that rendered ([#82](https://github.com/mariob88/torn-efficient/pull/82)); removing the API key now also stops the chain watcher ([#87](https://github.com/mariob88/torn-efficient/pull/87))
- **Docs & tooling** — git worktree workflow documented ([#78](https://github.com/mariob88/torn-efficient/pull/78)); Spanish pages synced, including the full chain guide translation and refreshed screenshot ([#84](https://github.com/mariob88/torn-efficient/pull/84), [#88](https://github.com/mariob88/torn-efficient/pull/88))

## v0.3.1 — 2026-12-14

In-app browser fix, project footer and synthwave launcher icon.

- **In-app browser fix** — the browser now survives an OAuth/2FA app switch: the Google "tap yes" 2FA prompt no longer destroys the WebViews, so sign-in completes when you return to the app ([#72](https://github.com/mariob88/torn-efficient/pull/72))
- **Project footer** — the Account tab gains a footer with a GitHub icon (opens the repo) and a documentation button ([#73](https://github.com/mariob88/torn-efficient/pull/73))
- **Synthwave launcher icon** — the placeholder icon is replaced by a hand-crafted synthwave adaptive icon set derived from the brand palette ([#74](https://github.com/mariob88/torn-efficient/pull/74))
- **Branding** — README banner and docs-site header logo ([#75](https://github.com/mariob88/torn-efficient/pull/75))

## v0.3.0 — 2026-12-14

The actions foundations: in-app browser, notification deep links and a security pass.

- **In-app browser** — scoped, on-demand in-app browser for game links: foundations ([#62](https://github.com/mariob88/torn-efficient/pull/62)), Status screen links + return-refresh ([#63](https://github.com/mariob88/torn-efficient/pull/63)), remaining game links wired ([#64](https://github.com/mariob88/torn-efficient/pull/64))
- **Notification deep links** — tapping a game-state notification opens the app on the matching Torn page ([#67](https://github.com/mariob88/torn-efficient/pull/67))
- **Double-tap detention timer** — double-tapping the hospital/jail banner arms a system-clock timer for your release ([#61](https://github.com/mariob88/torn-efficient/pull/61))
- **Security hardening** — 8 audit findings resolved ([#70](https://github.com/mariob88/torn-efficient/pull/70))
- **Toolchain & docs** — Gradle wrapper 9.9.4 ([#66](https://github.com/mariob88/torn-efficient/pull/66)); docs-only: Phase 4 marked skipped and acceptance matrix published ([#65](https://github.com/mariob88/torn-efficient/pull/65), [#68](https://github.com/mariob88/torn-efficient/pull/68)), Spanish pages synced ([#69](https://github.com/mariob88/torn-efficient/pull/69))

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
