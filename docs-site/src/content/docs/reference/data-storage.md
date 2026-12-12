---
title: 'Data & storage'
description: 'The Room database (v4), its tables and migrations, plain prefs keys, the secure key store, and backup exclusion.'
sidebar:
  label: 'Data & storage'
  order: 2
---

All local state lives in three places: one Room database (`torn.db`), a couple of plain SharedPreferences files for non-secret flags, and an EncryptedSharedPreferences file for the API key. There is no second cache layer — the Room row *is* what the UI renders (see [Offline-first data flow](/torn-efficient/architecture/offline-first/)).

## The Room database (`core/data/db/TornDatabase.kt`)

Version **4**, `exportSchema = true`, four tables:

| Table | Entity / DAO | Contents |
|-------|--------------|----------|
| `status` | `StatusEntity` / `StatusDao` | A singleton row with the whole status snapshot — bars, job, money, work stats, cooldowns, education, battle stats, organized crime, faction, war, bank, HOF. Wide on purpose: one row, one read, instant render. |
| `events` | `EventEntity` / `EventDao` | The event feed, deduped by the v2 stable string id; cursor deltas upsert into it. |
| `chain_targets` | `ChainTargetEntity` / part of `ChainDao` | User-defined chain targets (purely local — never fetched from the API). |
| `chain_state` | `ChainStateEntity` / part of `ChainDao` | The current position in a chain, advanced locally. |

The faction-war window is deliberately **not** persisted: its data lives in memory while the window is open and is refetched on reopen (it changes every few seconds; caching it would only show stale scores).

### Migrations — additive, with a destructive fallback

Explicit `Migration` objects cover v1→v2→v3→v4 (all additive columns on `status`; events and chain tables unchanged since v1), so normal upgrades preserve the cache. On top of that, the builder uses `.fallbackToDestructiveMigration()` **unconditionally** — if a version bump ever lacks an explicit migration, Room drops and recreates the tables instead of crashing at launch.

> ⚠️ **An app update can wipe cached data.** That is a known, accepted trade-off in v0: the cache is disposable (it refetches from the API), so cheap crash-free schema evolution wins over preserving it. See [ADR-005 · Destructive Room migrations](/torn-efficient/project/decisions/adr-005-destructive-room-migrations/).

### Complex columns

`StatusEntity` stores structured values (job, cooldowns, battle stats, war info) as JSON strings; the mappers in `core/data/mapper/Mappers.kt` decode them into domain types and **degrade corrupt or unknown values to empty** rather than throwing — another application of [lenient decoding](/torn-efficient/architecture/invariants/).

## Plain preferences (`core/data/prefs/SettingsRepository.kt`)

| File | Keys | Purpose |
|------|------|---------|
| `torn_settings` | `key_valid` (Boolean), `key_validated_at` (Long) | Last key-validation result. Absent = "never checked". Saving a fresh key *removes* both so an offline save is not mistaken for "rejected by Torn" after a restart. |
| `torn_notif` | `energy_full`, `nerve_full`, `travel_last` | Last-seen notification state, so local notifications fire on **transitions** (bar becoming full, travel starting), not every refresh. |
| `torn_timers` | `armed_labels` | Labels of the timers armed by double-tap (clock-app timers and exact-alarm fallbacks) so removing the key can best-effort dismiss them (see [Notifications & background work](/torn-efficient/reference/notifications-background-work/)). |

## Secure key store (`core/data/prefs/SecureKeyStore.kt`)

The API key lives in `EncryptedSharedPreferences` (file `torn_secure_prefs`, key `torn_api_key`), encrypted with an Android Keystore master key (`AES256_GCM` scheme; keys `AES256_SIV`, values `AES256_GCM`). It is never written to plain prefs, never logged, and never appears in code.

Creation is **self-healing**: a Keystore-backed file can become unreadable after an OS update or backup restore (ciphertext survives, master key does not). In that case the store deletes the stale file *and* the Keystore entry together, then retries; if the Keystore itself is unusable, the app still starts and keeps the key **in memory for the session only** (`isAvailable` reports `false`, so the UI can warn that the key will not survive a restart).

## Backup exclusion

Both `res/xml/backup_rules.xml` (legacy) and `res/xml/data_extraction_rules.xml` (Android 12+) exclude `sharedpref path="torn_secure_prefs.xml"` — an encrypted blob restored onto a different device would be useless (its master key does not travel), so it is simply not backed up.

## Wiping everything (`LocalDataPurger.kt`)

Removing the API key triggers a full local wipe: Room tables, the plain prefs files, and any scheduled work are cleared in one call, so no trace of the previous player's data remains on the device (SEC-11).

---

**Related**
- [Reference → Torn endpoints used](/torn-efficient/reference/endpoints/)
- [Architecture → Offline-first data flow](/torn-efficient/architecture/offline-first/)
- [ADR-005 · Destructive Room migrations](/torn-efficient/project/decisions/adr-005-destructive-room-migrations/)
