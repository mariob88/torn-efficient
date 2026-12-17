---
title: 'Testing'
description: 'What the unit-test suite covers, how Ktor MockEngine and fakes keep it emulator-free, and how to add a test.'
sidebar:
  label: 'Testing'
  order: 1
---

All tests are **plain JVM unit tests** under `app/src/test/` (JUnit 4 + coroutines-test). There is no `androidTest` directory and no Robolectric — the architecture is built so that everything worth testing runs on the JVM without an emulator, which is why CI needs no device farm.

## The suite (15 files)

| File | Covers |
|------|--------|
| `core/api/TornApiV2Test.kt` | The game-endpoint client: request building, selection strings, DTO→domain mapping, the faction-bundle merge + per-selection fallback, error surfacing. |
| `core/api/ForumApiV2Test.kt` | Forum endpoint params (cursors, paging limits) and DTO mapping. |
| `core/api/RateGovernorTest.kt` | Priority ordering (USER jumps BACKGROUND), coalescing, and pacing — with a fake clock for determinism. |
| `core/api/TornApiErrorsTest.kt` | Body-error-code → exception mapping (invalid key, rate limit, access level, daily limit). |
| `core/api/TornHttpTest.kt` | Client factory hardening: User-Agent, timeouts, `expectSuccess = false`. |
| `core/api/TornUrlTest.kt` | URL building and — critically — that the API key **never** appears in exception messages or logs (SEC-01), including through timeout paths. |
| `core/data/LocalDataPurgerTest.kt` | That purging empties every table and cancels background work, in the right order. |
| `core/data/mapper/MappersTest.kt` | Entity ↔ domain round-trips; corrupt JSON degrades to empty instead of throwing. |
| `core/data/repo/ForumRepositoryTest.kt` | Repository delegation to the forum API (MockEngine). |
| `core/model/DetentionTest.kt` | Hospital/jail keyword classification, including free-form status strings. |
| `core/model/GameRulesTest.kt` | Fallback caps/regen formulas + the donator/free energy pace. |
| `core/model/WarRulesTest.kt` | Member classification/sorting, score fraction, online counts. |
| `core/timer/TimerServiceTest.kt` | Pure deadline math: fill times, projection, timer length and notification ids. Scheduling itself is device-verified. |
| `feature/events/EventFormattingTest.kt` | Event text cleanup/formatting (HTML → plain). |
| `ui/FormattingTest.kt` | Money/number formatting helpers. |

## How it stays emulator-free

- **Ktor `MockEngine`** — HTTP tests build a client whose engine returns canned responses or throws, so the full request path (URL building, error mapping, decoding) runs without a network.
- **Fakes over seams** — collaborators are injected where they matter: `RateGovernor` takes a `clock` lambda; repository tests inject a MockEngine-backed client. This is why the pure-logic classes in `core/model/` and `core/api/` have no Android imports at all.
- **No Room test harness** — database code is covered indirectly through its mappers (round-trip + corruption) and the purger, rather than spinning up an in-memory Room instance. If a future change makes schema logic complex enough to need it, that is a decision to record in the PR.

## How to add a test

1. Put the file in the `app/src/test` tree, mirroring the package of the class under test.
2. Use `runTest { }` for anything involving coroutines; pass a fake clock where timing matters (see `RateGovernorTest`).
3. For HTTP, build the client with `HttpClient(MockEngine) { ... }` and assert on the request URL/params as well as the decoded result.
4. Keep the class under test Android-free — if you find yourself needing an `android.*` type in a test, that is a signal the production code has a seam to extract first.

Run locally with:

```
./gradlew testDebugUnitTest
```

CI runs exactly this (plus `lintDebug`) on every PR — see [CI & push guard](/torn-efficient/development/ci-push-guard/).

---

**Related**
- [Development → Conventions](/torn-efficient/development/conventions/)
- [Reference → Game rules](/torn-efficient/reference/game-rules/)
- [Architecture → Module map](/torn-efficient/architecture/module-map/)
