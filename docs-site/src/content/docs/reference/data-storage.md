---
title: 'Data & storage'
description: 'The Room database (v9), its tables and migrations, plain prefs keys, the secure key store, the avatar cache, and backup exclusion.'
sidebar:
  label: 'Data & storage'
  order: 2
---

All local state lives in three places: one Room database (`torn.db`), a couple of plain SharedPreferences files for non-secret flags, and an EncryptedSharedPreferences file for the API key. There is no second *data* cache layer — the Room row *is* what the UI renders (see [Offline-first data flow](/torn-efficient/architecture/offline-first/)). Avatar images are the one addition: an encoded-image cache owned by Coil (see [Avatar image cache](#avatar-image-cache)).

## The Room database (`core/data/db/TornDatabase.kt`)

Version **9**, `exportSchema = true`, ten tables:

| Table | Entity / DAO | Contents |
|-------|--------------|----------|
| `status` | `StatusEntity` / `StatusDao` | A singleton row with the whole status snapshot — identity (including the avatar URL), bars, job, money, points balance, work stats, drug-addiction percentage (nullable; null = no brain icon), cooldowns, education, battle stats, organized crime, faction, war, bank, HOF. Wide on purpose: one row, one read, instant render. |
| `events` | `EventEntity` / `EventDao` | The event feed, deduped by the v2 stable string id; cursor deltas upsert into it. |
| `chain_targets` | `ChainTargetEntity` / part of `ChainDao` | Chain targets. The local fields (name, notes, position, active) are purely local; the watcher adds nullable enrichment columns (`playerId`, `level`, `factionId`, `state`, `statusDescription`, `statusDetails`, `statusUntil`, `lastActionStatus`, `lastActionAt`, `origin`, `originRef`, `lastCheckedAt`) so linked rows can show live status. |
| `chain_state` | `ChainStateEntity` / part of `ChainDao` | The current position in a chain, advanced locally, plus the chain watcher's snapshot columns (`factionId`, `chainId`, `current`, `max`, `timeout`, `modifier`, `cooldown`, `start`, `end`, `fetchedAtElapsed`, `lastChainId`, `lastDroppedChainId`) — the latest API chain snapshot and the state the alert machine resumes from after a restart. |
| `stocks` | `StockEntity` / `StockDao` | The cached stock list / latest snapshot per stock (price, cap, shares, investors, bonus metadata, logo URLs) — the Market view renders it cache-first. |
| `user_stocks` | `UserStockEntity` / part of `StockDao` | Your holdings (`/user/stocks`; needs a Limited key). |
| `stock_transactions` | `StockTransactionEntity` / part of `StockDao` | Purchase transactions, keyed `(stockId, transactionId)` — the source of the Portfolio view's weighted-average cost basis. |
| `stock_chart_cache` | `StockChartCacheEntity` / part of `StockDao` | Per `(stockId, range)` chart history + performance, so rows can show change % / sparklines and the detail screen reopens instantly. |
| `stock_watchlist` | `StockWatchlistEntity` / part of `StockDao` | Purely local starred stocks. |
| `stock_alerts` | `PriceAlertEntity` / part of `StockDao` | Local price alerts (direction, threshold, enabled, last crossed state) evaluated by the transition-only evaluator. |

The faction-war window is deliberately **not** persisted: its data lives in memory while the window is open and is refetched on reopen (it changes every few seconds; caching it would only show stale scores).

### Migrations — additive, with a destructive fallback

Explicit `Migration` objects cover v1→v2→v3→v4→v5→v6→v7→v8→v9 (v5 adds the nullable chain watcher columns to `chain_targets` / `chain_state`; v6 adds `status.profileImageUrl`; v7 adds the nullable `status.addictionPercent`; v8 adds `status.points`; v9 adds the six read-only stock-market tables; all other migrations are additive columns on `status`; events unchanged since v1), so normal upgrades preserve the cache. On top of that, the builder uses `.fallbackToDestructiveMigration()` **unconditionally** — if a version bump ever lacks an explicit migration, Room drops and recreates the tables instead of crashing at launch.

> ⚠️ **An app update can wipe cached data.** That is a known, accepted trade-off in v0: the cache is disposable (it refetches from the API), so cheap crash-free schema evolution wins over preserving it. See [ADR-005 · Destructive Room migrations](/torn-efficient/project/decisions/adr-005-destructive-room-migrations/).

### Complex columns

`StatusEntity` stores structured values (job, cooldowns, battle stats, war info) as JSON strings; the mappers in `core/data/mapper/Mappers.kt` decode them into domain types and **degrade corrupt or unknown values to empty** rather than throwing — another application of [lenient decoding](/torn-efficient/architecture/invariants/).

## Avatar image cache

Profile pictures are **not** stored in Room — only their public URL is (`status.profileImageUrl`). The bytes live in Coil's encoded-image cache under `cacheDir/avatar_cache`, capped at **50 MB**, with a memory cache sized at 10 % of available memory. The Torn CDN sends `Cache-Control: public, max-age=2678400, immutable`, which Coil's `CacheControlCacheStrategy` honours; since URLs are content-addressed (a new UUID when a player changes their picture), a cached entry is valid for as long as it exists. Removing the key clears this cache together with the Room rows; otherwise entries are evicted by LRU at the 50 MB cap. See [ADR-008 · Torn image CDN](/torn-efficient/project/decisions/adr-008-torn-image-cdn/).

## Plain preferences (`core/data/prefs/SettingsRepository.kt`)

| File | Keys | Purpose |
|------|------|---------|
| `torn_settings` | `key_valid` (Boolean), `key_validated_at` (Long) | Last key-validation result. Absent = "never checked". Saving a fresh key *removes* both so an offline save is not mistaken for "rejected by Torn" after a restart. |
| `torn_settings` | `stock_alert_permission_asked` (Boolean) | One-shot gate for the Android 13+ `POST_NOTIFICATIONS` request when the first stock price alert is created; the request happens once, not on every save. |
| `torn_settings` | `chain_watch_faction_id` (Long), `chain_watch_interval_ms` (Long), `chain_watch_alert_fired` (Int bitmask), `chain_watch_last_chain_id` (Long) | Chain watcher settings: which faction to watch (0 = my faction), the poll interval, the fired-threshold bitmask, and the last chain id — so a restart mid-chain resumes the alert machine without double-alerting. Wiped by `clearKey()` (SEC-11). |
| `torn_settings` | `ffscouter_enabled` (Boolean, default `false`), `ffscouter_checked_at` (Long, epoch ms; 0 = never) | Explicit opt-in for the third-party battle-stat estimates ([ADR-009](/torn-efficient/project/decisions/adr-009-third-party-estimates/)); read on every call, so flipping it takes effect immediately. `ffscouter_checked_at` timestamps the last successful check-key behind the Account tab's status line. Both are wiped by `clearKey()` (SEC-11). Explicit **Remove key** clears the FFScouter secure entry, removes `ffscouter_checked_at`, and drops cached estimates while leaving `ffscouter_enabled` and the Torn key/data intact. |
| `torn_notif` | `energy_full`, `nerve_full`, `travel_last` | Last-seen notification state, so local notifications fire on **transitions** (bar becoming full, travel starting), not every refresh. |
| `torn_timers` | `armed_labels` | Labels of the timers armed by double-tap (clock-app timers and exact-alarm fallbacks) so removing the key can best-effort dismiss them (see [Notifications & background work](/torn-efficient/reference/notifications-background-work/)). |

## Secure key store (`core/data/prefs/SecureKeyStore.kt`)

The API keys live in `EncryptedSharedPreferences` (file `torn_secure_prefs`; entries `torn_api_key` and `ffscouter_api_key`), encrypted with an Android Keystore master key (`AES256_GCM` scheme; keys `AES256_SIV`, values `AES256_GCM`). They are never written to plain prefs, never logged, and never appear in code. The two entries are independent: the FFScouter key is a **different credential** registered at ffscouter.com (two-key model, [ADR-009](/torn-efficient/project/decisions/adr-009-third-party-estimates/)); removing the Torn key clears the whole file, wiping both.

Creation is **self-healing**: a Keystore-backed file can become unreadable after an OS update or backup restore (ciphertext survives, master key does not). In that case the store deletes the stale file *and* the Keystore entry together, then retries; if the Keystore itself is unusable, the app still starts and keeps the key **in memory for the session only** (`isAvailable` reports `false`, so the UI can warn that the key will not survive a restart).

## Backup exclusion

Both `res/xml/backup_rules.xml` (legacy) and `res/xml/data_extraction_rules.xml` (Android 12+) exclude `sharedpref path="torn_secure_prefs.xml"` — an encrypted blob restored onto a different device would be useless (its master key does not travel), so it is simply not backed up.

## Wiping everything (`LocalDataPurger.kt`)

Removing the API key triggers a full local wipe: Room tables, the plain prefs files, the in-memory FFScouter estimates, and any scheduled work are cleared in one call, so no trace of the previous player's data remains on the device (SEC-11).

## In-memory caches (nothing persisted)

Two caches live only for the process lifetime and are deliberately **not** in Room, so they add no data at rest and no migration:

| Cache | File | TTL | Why not persisted |
|-------|------|-----|-------------------|
| Faction-war detail + player scouts | `core/data/repo/FactionWarRepository.kt` | 5 min (scouts) | Only exists while the war window is open. |
| FFScouter battle-stat estimates | `core/data/repo/FfScouterRepository.kt` | **4 h** | Third-party data (ADR-009); estimates move on a scale of days. Removing the key clears it through `LocalDataPurger`. |

---

**Related**
- [Reference → Endpoints used](/torn-efficient/reference/endpoints/)
- [Architecture → Offline-first data flow](/torn-efficient/architecture/offline-first/)
- [ADR-005 · Destructive Room migrations](/torn-efficient/project/decisions/adr-005-destructive-room-migrations/)
- [ADR-008 · Torn image CDN](/torn-efficient/project/decisions/adr-008-torn-image-cdn/)
