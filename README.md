# torn-efficient

Private Android application (Kotlin).

## Requirements
- JDK 17
- Android SDK (either set `ANDROID_HOME`, or a `local.properties` with `sdk.dir`)
- The Gradle wrapper is committed — just use `./gradlew`

## Build
```bash
./gradlew assembleDebug              # build the debug APK
./gradlew testDebugUnitTest          # unit tests
./gradlew lintDebug                  # lint
./gradlew assembleRelease            # signed release APK (needs signing config)
```

Release signing credentials are never committed; see
[docs/release-signing.md](docs/release-signing.md). Without them
`assembleRelease` produces an unsigned APK, and the Release workflow refuses to
ship an unsigned or debug-signed build.

## Contributing setup
```bash
git clone <repo> && cd torn-efficient
git config core.hooksPath hooks   # enables the "no direct push" guard
```

## Project docs
- **Documentation site** (Astro + Starlight, in `docs-site/`): <https://mariob88.github.io/torn-efficient/en/> — full user guide, architecture, reference and development docs in English and Spanish
- [application.md](application.md) — project purpose and current steps
- [possible-use-cases.md](possible-use-cases.md) — candidate feature menu (owner picks)
- [possible-implementation.md](possible-implementation.md) — implementation options & recommendation
- [docs/performance-pitfalls.md](docs/performance-pitfalls.md) — **read before implementing any feature** (anti-patterns learned from Torn PDA)
- [docs/gitflow.md](docs/gitflow.md) — branching workflow
- [docs/release-signing.md](docs/release-signing.md) — release keystore, secrets, and signature verification
- [docs/supply-chain.md](docs/supply-chain.md) — wrapper checksum, pinned Actions, CI permissions, secret scanning
- [security.md](security.md) — static security assessment, findings, and remediation roadmap

## Architecture (v0 — native read-only core)
Offline-first, Jetpack Compose, **zero WebView**. The UI renders instantly from a
single Room cache; the network refreshes it in the background (stale-while-revalidate).

```
app/src/main/kotlin/com/torn/efficient/
  TornApp.kt                 Application: DI init, notification channels, periodic refresh
  MainActivity.kt            Compose host (ComponentActivity)
  core/
    api/                     TornApi (v1 multi-select), RateGovernor, lenient models
    data/                    Room (status/events/chain), repositories, secure key store
    model/                   UI domain models + GameRules (regen constants)
    notif/                   Local notifications + WorkManager refresh
    timer/                   Double-tap phone timers (exact AlarmManager alarms)
    di/                      ServiceContainer (manual DI, no Hilt)
  feature/
    status/                  Live status: animated bars, sliding job/travel/cooldown/
                             faction/bank cards, floating faction-war window, battle stats
    events/                  Formatted event feed: category cards, day grouping, slide/fade animations, cursor deltas
    chaining/                Chaining targets + live chain counter (P1)
    session/                 API key entry + validation (Android Keystore-backed, self-healing)
  ui/                        Theme (dark mode day one), shared components, tab shell
```

**API key storage:** `EncryptedSharedPreferences` with an Android Keystore master key.
The prefs file is excluded from Auto Backup and device transfer (its ciphertext is
useless without the Keystore key). If the Keystore key no longer matches the stored
data — an OS update, a restore, or a ROM whose Keystore is unusable — the stale file
and key alias are discarded and recreated instead of crashing at launch; when the
Keystore cannot work at all, the key is kept in memory for the session and the UI says so.

**Rules honoured** (see `docs/performance-pitfalls.md`): one API client with
priority + in-flight coalescing + batching; a client-side rate governor; event-driven
refresh (no 1s loops — only a local display clock for countdowns); single Room store;
hand-picked endpoint models (lenient decode); short dependency list (each addition is
justified in the PR).

**Status:** v0 feature set implemented (P0 + chaining + hospital/jail quick view).
v1 (on-demand in-app browser + scoped userscript runtime) and v2 (actions) are later.

## Repository
- **Branching:** git flow — see [docs/gitflow.md](docs/gitflow.md)
- **Changes:** only through pull requests. Enforced by `hooks/pre-push` + the CI `Push guard` workflow (GitHub Free cannot require PRs on private repos, so this is the best-effort guard set)
- **Contributor/agent guidelines:** [AGENTS.md](AGENTS.md)
- **CI:** [.github/workflows/ci.yml](.github/workflows/ci.yml) (build gate) and [.github/workflows/push-guard.yml](.github/workflows/push-guard.yml) (direct-push guard)
