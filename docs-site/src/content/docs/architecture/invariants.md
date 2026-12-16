---
title: 'Invariants'
description: 'The architectural invariants that hold for the life of the project, each linked to the decision that justifies it.'
sidebar:
  label: 'Invariants'
  order: 6
---

An invariant is a constraint the architecture relies on permanently. Breaking one is not a refactor — it requires a new decision that supersedes the old. Each invariant below links to the ADR (under [Project → Decisions](/torn-efficient/project/decisions/)) that ratified it, so the *why* is always one click away.

## Native core — no WebView in the critical path

Every screen is native Compose rendered from local data; there is no WebView anywhere in v0. This is what makes first paint instant and keeps renderer-process memory out of the budget.
→ [ADR-002 · Native core over WebView](/torn-efficient/project/decisions/adr-002-native-core-over-webview/) (and ADR-001, which ratified Compose as the toolkit).

## Read-only API as a premise — the app links, never acts

The app assumes the Torn API is read-only: it reads state and can link the user to a Torn page, but it performs **no in-game actions**. Verified against OpenAPI 6.23.0 (249 paths, 0 write operations). Any future action feature must first re-verify this premise and record a decision.
→ [ADR-007 · Read-only API premise](/torn-efficient/project/decisions/adr-007-read-only-api-premise/)

## No backend of our own

The app talks only to Torn (and at most well-known public game-data APIs). There is no server, no cloud functions, no third-party service standing between the user and the game.
→ Justified by [ADR-001 · v0 scope](/torn-efficient/project/decisions/adr-001-scope-ui-toolkit/) and performance rule #8 ([Performance rules](/torn-efficient/architecture/performance-rules/)).

## One Room store, with destructive migrations

There is a single local database (`TornDatabase`, v6) — no second *data* cache layer (Coil's bounded image cache holds avatar bytes only, see [ADR-008](/torn-efficient/project/decisions/adr-008-torn-image-cdn/)). Schema changes in v0 use `fallbackToDestructiveMigration()`: on an unmigrated version bump the tables are dropped and recreated rather than migrated row-by-row. Cached data is disposable (it refetches), so this trades a possible cache wipe for cheap, crash-free schema evolution.
→ [ADR-005 · Destructive Room migrations](/torn-efficient/project/decisions/adr-005-destructive-room-migrations/)

## Manual dependency injection in v0

Services are wired by hand in `ServiceContainer`, not by a DI framework. The object graph is small enough to read in one sitting; a framework's codegen and dependencies are not justified yet.
→ [ADR-003 · Manual dependency injection](/torn-efficient/project/decisions/adr-003-manual-di/)

## Fixed refresh cadence — no fixed-interval polling loops

Background refresh is a single 15-minute WorkManager safety net plus event-driven refreshes (user pull, screen open, deadline). There are no constant polling loops; the one exception (the window-scoped war poll) is adaptive and documented.
→ [ADR-004 · Fixed refresh cadence](/torn-efficient/project/decisions/adr-004-fixed-refresh-cadence/)

## Lenient decoding

API models tolerate unknown fields and default missing ones (`core/api/TornJson.kt`), so a silent change on Torn's side degrades gracefully instead of crashing a decode. Combined with centralized safe error strings (`ErrorMessages.kt`), the app never leaks internal detail into the UI.
→ Follows from the read-only premise ([ADR-007](/torn-efficient/project/decisions/adr-007-read-only-api-premise/)) and performance rule #6.

## Closed feature set

The v0 feature list is fixed by owner decision (quick status, faction war, events & forums, chain, chaining targets, hospital/jail quick view). New features are added only via an explicit owner decision recorded in the [Roadmap & scope](/torn-efficient/project/roadmap/) page.
→ [ADR-001 · v0 scope & Jetpack Compose](/torn-efficient/project/decisions/adr-001-scope-ui-toolkit/)

## No PR merged without owner review

A governance invariant: every change is admitted only through a reviewed pull request, and no merge happens without the owner's explicit consent.
→ [ADR-006 · No PR merged without owner review](/torn-efficient/project/decisions/adr-006-owner-review-required/)

---

**Related**
- [Architecture → Overview](/torn-efficient/architecture/overview/)
- [Architecture → Performance rules](/torn-efficient/architecture/performance-rules/)
- [Project → Decisions (ADR)](/torn-efficient/project/decisions/)
