---
title: 'Module map'
description: 'File-by-file map of the Kotlin source tree with a one-line purpose for each package and file.'
sidebar:
  label: 'Module map'
  order: 2
---

The app is a single Gradle module (`app/`) with all Kotlin under `app/src/main/kotlin/com/torn/efficient/`. The layout is by responsibility, not by feature: shared infrastructure lives in `core/*`, each screen's logic in `feature/*`, and the shell plus shared UI in `ui/*`.

> A machine-generated, always-current version of this map (package + top-level declarations per file) is maintained at [Code map](/torn-efficient/reference/code-map/) — refresh it with `npm run gen:code-map`. This page explains *why* each package exists; the code map lists *what's in it*.

## Entry & shell

| File | Purpose |
|------|---------|
| `MainActivity.kt` | Thin activity; hosts the theme and `AppRoot`. No logic. |
| `TornApp.kt` | Root composable: applies the theme, builds the `ServiceContainer`, launches `AppRoot`. |
| `ui/AppRoot.kt` | The shell — a `Tab` enum (STATUS / SOCIAL / AUCTIONS / CHAIN / MARKET / ACCOUNT), a `Scaffold` with top bar + bottom `NavigationBar`, and a plain `when(selectedTab)` to swap screens. No navigation library. Also owns the inline `MarketIcon`/`AuctionsIcon` icons and the pending stock-alert navigation. |
| `ui/AppTarget.kt` | Internal deep-link destinations (stock detail), pure Kotlin with total `fromKey` parsing. |

## `core/api` — the network layer

| File | Purpose |
|------|---------|
| `TornApi.kt` | The single API surface interface used by repositories. |
| `TornApiV2.kt` | Implementation of the game endpoints (status, war, profile, education, events, stocks, key validation). |
| `TornHttp.kt` | Hardened Ktor client factory — User-Agent, timeouts, `expectSuccess = false`. |
| `TornRequester.kt` | Shared request path: auth header, transport, error detection/parsing. Maps HTTP 429 → `RateLimitException`. |
| `TornUrl.kt` | Centralized URL building + `redact()` so the API key never leaks into logs or exceptions. |
| `TornJson.kt` | Lenient kotlinx.serialization config (unknown fields tolerated). |
| `RateGovernor.kt` | Priority queue + in-flight coalescing + token-bucket pacing (~30 calls/min). |
| `ApiException.kt` | Sealed error hierarchy (`InvalidKeyException`, `RateLimitException`, …). |
| `TornApiErrors.kt` | Maps API body error codes to the sealed exceptions. |
| `ErrorMessages.kt` | Centralized, safe UI error strings — no internal detail leaks. |
| `ForumApi.kt` / `ForumApiV2.kt` | Forum API interface + HTTP→DTO mapper (categories, threads, posts, feed). |
| `AuctionApi.kt` / `AuctionApiV2.kt` | Auction house API interface + HTTP→DTO mapper (ongoing/complete listings, cursor paging via the opaque `to` cursor). |
| `FfScouterApi.kt` / `FfScouterApiV1.kt` | Opt-in FFScouter client (battle-stat estimates, key check) with its own error mapping. |
| `FfScouterUrl.kt` | URL building + redaction for the third-party host, so the key never leaks into logs. |
| `model/Models.kt`, `model/ForumModels.kt`, `model/FfScouterModels.kt`, `model/AuctionModels.kt` | API DTOs. |
| `model/WarMappers.kt` | Pure DTO→domain mapping for faction war (unit-testable). |

## `core/data` — persistence & repositories

| File | Purpose |
|------|---------|
| `db/TornDatabase.kt` | The Room database (v9) and its DAOs. Uses `fallbackToDestructiveMigration()`. |
| `db/Entities.kt`, `EventEntity.kt`, `ChainEntities.kt`, `StockEntities.kt` + DAOs | Room entities for status, events, chain, and the read-only stock market (list, holdings, transactions, chart cache, watchlist, alerts). |
| `mapper/Mappers.kt` | Entity ↔ domain mappers; complex columns JSON-encoded, corrupt values degrade to empty. |
| `mapper/StockMappers.kt` | Stock DTO ↔ entity/domain mappers (lenient, degrade to safe defaults). |
| `mapper/AuctionMappers.kt` | Pure DTO→domain mapping for auction listings (unit-testable). |
| `StockAlertEvaluator.kt` | Pure price-alert transition logic (crossing semantics, re-arm, seeding). |
| `PortfolioMath.kt` | Weighted-average cost basis and estimated return from purchase transactions. |
| `prefs/SettingsRepository.kt` | Non-secret settings (key validity flags, the opt-in FFScouter toggle). |
| `prefs/SecureKeyStore.kt` | The API key in EncryptedSharedPreferences with an in-memory fallback. |
| `LocalDataPurger.kt` | Wipes all cached player data on key removal/disconnect. |
| `repo/StatusRepository.kt` | Cache-first status; one combined `user` call + best-effort enrichment. |
| `repo/EventsRepository.kt` | Cursor-based event deltas with upsert dedupe. |
| `repo/FactionWarRepository.kt` | In-memory only while the war window is open (not persisted). |
| `repo/ChainRepository.kt` | Purely local chain targets/position. |
| `repo/FfScouterRepository.kt` | Opt-in batch estimates: process-wide, 4-hour in-memory cache, 205-id chunks. Nothing persisted. |
| `repo/StockRepository.kt` | Cache-first stock market: list, detail charts, holdings, watchlist, alerts; TTLs per cache; alert evaluation entry point. |
| `repo/ForumRepository.kt` | Delegates to the forum API; caching deferred. |
| `repo/AuctionsRepository.kt` | In-memory auction listings — not persisted (Torn server-caches the ongoing side ~15 min, so a Room cache would mostly store stale rows). |

## `core/model` — Android-free domain & game rules

| File | Purpose |
|------|---------|
| `Models.kt`, `Forum.kt`, `WarDetail.kt`, `FfScouter.kt`, `Auction.kt`, `Stock.kt` | Domain types (no Android imports → unit-testable), including the stock models (`Stock`, `StockDetail`, `StockRange`, `PriceAlert`, portfolio summary). |
| `GameRules.kt` | Fallback caps/regen + the fixed donator/free energy pace (5 energy / 10 min vs / 15 min). |
| `WarRules.kt` | Pure faction-war helpers (sorting, score fraction, online counts). |
| `Detention.kt` | Keyword classification of hospital/jail from the status string. |

## `core/notif` & `core/timer` — background work

| File | Purpose |
|------|---------|
| `RefreshScheduler.kt` | WorkManager: 15-min periodic safety net + one-shot immediate refresh. |
| `RefreshWorker.kt` | No-op without a key; else refresh status → evaluate notifications → refresh events → evaluate stock alerts when enabled. |
| `NotificationScheduler.kt` | Transition-only local notifications from cached status (energy/nerve full, travel). |
| `StockAlertNotifier.kt` | Posts the transition-only stock price alerts on the `stock_alerts` channel, deep-linking to the stock detail. |
| `NotificationChannels.kt` | The channels: `status`, `travel`, `chain_watch`, `chain_alerts_v1`, `stock_alerts`. |
| `Notifier.kt` | Shared notification builder with private visibility + public fallback text. |
| `core/timer/TimerService.kt` | Creates system clock-app timers (`AlarmClock.ACTION_SET_TIMER`) for double-tapped bars/travel/cooldowns; falls back to one-shot `AlarmManager.setAlarmClock` alarms when no clock app accepts them. |
| `core/timer/TimerReceiver.kt` | Fallback-only BroadcastReceiver that posts the exact-alarm notification. |

## `core/di`

| File | Purpose |
|------|---------|
| `ServiceContainer.kt` | Manual DI — builds the DB, prefs, key store, Ktor client, rate governor, repositories, and schedulers in one place. The single app-scoped `CoroutineScope` lives here. |

## `feature/*` — one ViewModel + screen per feature

| Package | Files | Purpose |
|---------|-------|---------|
| `feature/status/` | `StatusViewModel.kt`, `StatusScreen.kt`, `FactionWarWindow.kt`, `StatusCards.kt`, `BattleStatsCard.kt`, `FactionWarViewModel.kt` | The status tab: bars, cards, detention quick view, and the floating faction-war window. |
| `feature/events/` | `EventsViewModel.kt`, `EventsScreen.kt`, `EventCard.kt`, `ForumThreadCard.kt`, `ForumThreadReader.kt`, `EventFormatting.kt` | The events feed + paged forum thread reader. |
| `feature/auctions/` | `AuctionsViewModel.kt`, `AuctionsScreen.kt`, `AuctionFilters.kt`, `components/AuctionCard.kt`, `components/FilterBar.kt` | The auctions tab: read-only browse of ongoing/complete listings with client-side filters. |
| `feature/chaining/` | `ChainViewModel.kt`, `ChainScreen.kt` | Local chain targets and current position. |
| `feature/session/` | `SessionViewModel.kt`, `SessionScreen.kt` | API key add/remove/validation. |
| `feature/market/` | `MarketViewModel.kt`, `MarketScreen.kt`, `StockDetailScreen.kt`, `StockChart.kt`, `StockChartGeometry.kt`, `MarketComponents.kt`, `MarketUiState.kt`, `MarketFilters.kt`, `MarketPrefetch.kt`, `MarketFormatting.kt` | The read-only Market tab: list + filters, progressive watchlist/price-ordered sparkline prefetch, detail with the custom Canvas area chart, portfolio view, formatting. |

## `ui/*` — shared UI & theme

| File | Purpose |
|------|---------|
| `theme/Color.kt`, `Theme.kt`, `Type.kt` | The Torn palette, light/dark theme (follows system), and type scale. |
| `components/EmptyState.kt`, `SectionCard.kt`, `SectionHeader.kt`, `StatBar.kt` | Shared UI atoms; `StatBar` drives the animated status meters. |
| `RememberClock.kt` | 1 Hz display clock, active only while visible. |
| `RememberAnimationsEnabled.kt` | Reads the system animator scale so motion can be disabled. |
| `Formatting.kt` | Money/number formatting helpers. |

---

**Related**
- [Architecture → Overview](/torn-efficient/architecture/overview/)
- [Reference → Code map](/torn-efficient/reference/code-map/)
- [Development → Conventions](/torn-efficient/development/conventions/)
