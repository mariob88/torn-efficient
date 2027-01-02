---
title: 'Endpoints used'
description: 'Every API endpoint the app calls — Torn plus the opt-in FFScouter estimates — with its purpose, rate policy, and where the data lands.'
sidebar:
  label: 'Endpoints used'
  order: 1
---

The app models only the handful of endpoints it actually uses (performance rule #6) — hand-written DTOs in `core/api/model/`, no generated mega-model. Every **Torn** call goes through the [rate governor](/torn-efficient/reference/api-client/) with an explicit priority class and coalescing key, and every request carries `comment=torn-efficient` as its API usage identifier. The single **third-party** client (FFScouter, opt-in) has its own batching and cache rules, documented below.

## Game endpoints (`TornApiV2.kt`)

| Path | Purpose | Priority | Coalescing key | Data lands in |
|------|---------|----------|----------------|---------------|
| `user?selections=basic,bars,travel,job,money,jobpoints,workstats,cooldowns,education,battlestats,organizedcrimes,faction,hof,profile,icons` | The combined status snapshot — every selection the status screen renders, in one call. `profile` rides along at zero extra cost and supplies the avatar URL (`profile.image`); `icons` supplies the drug-addiction percentage from the brain icon's tooltip text. | `USER` | `status` | Room `status` table (singleton row) |
| `faction?id=&selections=rankedwars,members,chain,basic` | Merged faction-war bundle for the player's own faction. If the merged shape ever fails to parse, falls back to per-selection calls below (session-scoped, logged once). | `COOLDOWN` (own) / `BACKGROUND` (enemy) | `faction:own:<id>` / `faction:enemy:<id>` | In-memory only, while the war window is open — **not persisted** |
| `faction/{id}/{basic,members,chain,rankedwars}` | Per-selection fallback for the bundle above. | `BACKGROUND` | `faction:<id>:<selection>` | Same as above |
| `faction?selections=rankedwars` | The next ranked war for the player's faction (separate enrichment call after the snapshot): filters out finished wars (`end == 0`) and picks the one with the earliest start. Best-effort — on failure the status refresh still succeeds without the war card. | `COOLDOWN` | `rankedwar:<id>` | Room `status` table (war fields of the singleton row) |
| `user/{id}/profile` | Player scout profile (level, stats, location) — used to look up players by id. | `USER` | `profile:<id>` | Not cached — transient |
| `torn/education` | Education course names (id → name map), fetched once per session and memoized in memory. | `BACKGROUND` | `education:courses` | In-memory memo only |
| `user/newevents?selections=events&striptags=true` | Unseen-event count for the Social tab's red-dot badge and inline count. | `USER` | `newevents` | Not cached — transient |
| `user?selections=events&limit=&from=&striptags=true` | Event feed with cursor-based deltas (`from` = last-seen timestamp) and upsert dedupe. | `USER` | `events:<from>:<limit>` | Room `events` table |
| `user?selections=basic` | Key validation — a minimal call that succeeds iff the key is valid. | `USER` | `validate` | Validity flag in plain prefs (`key_valid`) |
| `faction/{id}/chain` | Current chain snapshot for the chain watcher. When no chain is running Torn still answers with an idle placeholder (`max:10`, `timeout:0`, `end:<request time>`) — `end` is **not** an end signal. | `COOLDOWN` | `chain:<id>` | Not cached — transient |
| `user/list?cat=Targets\|Enemies` | The player's Torn target/enemy lists — import source for the chain list. Needs a **Limited** key. | `USER` | `userlist:<cat>` | Not cached — transient |
| `faction/{id}/members` | All faction members with statuses — import source for the chain list. | `USER` | `factionmembers:<id>` | Not cached — transient |
| `faction/search?name=` | Faction lookup by name (import helper). | `USER` | `factionsearch:<name>` | Not cached — transient |
| `user/search?name=&filters=` | Advanced player search. Hard-capped at 25 rows per call and throttled to 20 searches/min per player; search rows carry no status object — enrich via `user/{id}/basic`. | `USER` | `usersearch:<filters>:<name>` | Not cached — transient |
| `user/{id}/basic` | Single-player status block (`status.state` enum) — the only way to get a status object for an arbitrary player. | `USER` | `userbasic:<id>` | Not cached — transient |
| `torn/stocks` | Every Torn stock with market metadata (price, cap, shares, investors) and bonus info, plus the SVG logo URLs from Torn's image host. | `USER` | `stocks:all` | Room `stocks` table |
| `torn/{id}/stocks?cat=<range>` | One stock with its chart history for the selected range (`hour` / `day` / `week` / `month` / `year` / `full`) and current market metadata. | `USER` | `stock:<id>:<range>` | Room `stocks` + `stock_chart_cache` tables |
| `user/stocks` | Your holdings and purchase transactions — the Portfolio view's cost basis. Needs a **Limited** key. | `USER` | `stocks:user` | Room `user_stocks` + `stock_transactions` tables |

## Forum endpoints (`ForumApiV2.kt`)

| Path | Purpose | Data lands in |
|------|---------|---------------|
| `forum/categories` | Top-level forum categories. | Not cached (caching deferred) |
| `forum/threads?limit=&to=` | Latest threads across the whole forum, cursor-paged (`to` = last-seen time). | Not cached |
| `forum/{categoryIds}/threads?limit=&to=` | Threads in one or more categories (comma-separated ids), cursor-paged. | Not cached |
| `forum/{id}/thread?stripTags=` | A single thread with its first post and poll. | Not cached — the reader pages on demand |
| `forum/posts?id=&offset=&limit=` | Posts in a thread, offset/limit paged (limit ≤ 20). | Not cached |
| `forum?selections=thread,posts&id=&offset=&limit=` | Batch: thread + first page of posts in one call (used to open a thread without two round-trips). | Not cached |
| `user?selections=forumsubscribedthreads` | The player's subscribed threads. | Not cached |
| `user?selections=forumfeed&limit=` | Forum activity feed (mentions, replies, posts by friends). | Not cached |
| `user?selections=forumthreads&limit=` | Threads the player has posted in. | Not cached |
| `user?selections=forumposts&limit=&to=` | Posts the player has made, cursor-paged. | Not cached |

Forum traffic uses the same governor as every other endpoint: user-initiated reads (opening a category, a thread, or the next page of posts) run at `USER` priority with coalescing keys (`forum:thread:<id>`, `forum:posts:<id>:<offset>`), while ambient feeds (latest threads, subscribed threads, forum feed, own threads/posts) run at `BACKGROUND`.

The forum is read-only and fully paged: nothing is stored locally, so lists are rebuilt from the API each time they are opened. This keeps the cache surface (and the destructive-migration blast radius) small.

## Auction house endpoints (`AuctionApiV2.kt`)

| Path | Purpose | Priority | Coalescing key | Data lands in |
|------|---------|----------|----------------|---------------|
| `market/auctionhouse?cat=ongoing\|complete&limit=&from=\|to=` | The global auction house — ongoing (still-open) or complete (sold) listings. Cursor-paged with an opaque timestamp: `from=` on `_metadata.links.next` to page forward (ongoing), `to=` on `_metadata.links.prev` to page back (complete). `limit` is clamped to 1–100. | `USER` | `auctions:<cat>:<cursor>` | In-memory only, while the Auctions tab is open — **not persisted** (Torn server-caches the ongoing side for ~15 min, so a local cache would mostly store stale rows) |
| `market/{itemId}/auctionhouse?cat=complete&limit=&to=` | One item's recorded completed sales, newest first — powers the price-history sheet (up to 2 pages = 200 sales). Older sales page back with `to=` on `_metadata.links.prev`; `limit` is clamped to 1–100. The sheet's bonus-roll filter (bonus id + value) runs client-side over this loaded window. | `USER` | `auctions:item:<itemId>:<cursor>` | In-memory only, for the lifetime of the open sheet |
| `user/auctionhouse?cat=ongoing\|complete&limit=&sort=ASC\|DESC&from=\|to=` | Your own sell-side listings — powers the **My listings** tab. Requires a Limited/Full/Custom key with sensitive data (codes 7/16 → `AccessLevelException`, shown as a "needs access" state). Sends an explicit `sort` (`ASC` ongoing → `from=` on `links.next`, `DESC` complete → `to=` on `links.prev`); responses omit `seller`; `limit` is clamped to 1–100. | `USER` | `auctions:mine:<cat>:<cursor>` | In-memory only, while the Auctions tab is open — **not persisted** |

All filtering (type, rarity, bonus titles, damage/accuracy ranges, end window, bids, price bounds, name/seller search) and sorting runs **client-side** over the pages already loaded — the only server-side parameters are which market side you are viewing and, on `user/auctionhouse`, the status (`ongoing` / `complete`) and sort direction.

## FFScouter endpoints (`FfScouterApiV1.kt`)

FFScouter is an **optional third-party** source of battle-stat estimates — the war window and the chain list show its numbers next to the players Torn's API cannot score. It is **off by default** and gated by the `ffscouter_enabled` preference; while the gate is off the client makes no request at all ([ADR-009](/torn-efficient/project/decisions/adr-009-third-party-estimates/)).

Its calls deliberately **bypass the Torn rate governor**: FFScouter has separate limits and asks for aggressive caching, and folding them into the 15/min Torn budget would only add latency. The key is a **separate FFScouter key** the user registers at ffscouter.com (two-key model — the Torn key is never sent to a third party); the app never ships or shares one.

| Path | Purpose | Limit | Data lands in |
|------|---------|-------|---------------|
| `GET /api/v1/get-stats?targets=<ids>` | Battle-stat estimates (`fair_fight`, `bs_estimate_human`, source, and the premium distribution when present) for up to **205** player ids per request — one call covers both war rosters or a whole chain list. | 120/min per IP | In-memory only, **4-hour** TTL — not persisted |
| `GET /api/v1/check-key` | Whether the stored key is registered at ffscouter.com and whether it is premium; drives the setup card instead of an error. | 20/min per IP | Not cached — read on the setup action |

Rules this client must keep:

- **Batch, never per player.** Callers hand over every id they have; `FfScouterRepository` chunks at 205 and coalesces concurrent callers onto one request.
- **Four-hour cache.** FFScouter's guidance asks for at least one hour; battle stats move slowly enough that four hours stays accurate while cutting traffic further. There is no manual bypass yet.
- **`premium_insights_available` is not a gate.** Verified live: a free key receives `true` there while `distribution` is `null`. Render premium fields only when the value itself is non-null.
- **Failures are additive.** `KeyNotRegisteredException` (code 6) shows "register your key at ffscouter.com"; a rate limit (code 21) exposes `retry_after_seconds`; anything else hides the numbers and leaves the Torn data untouched.
- **Attribution.** Surfaces that show the data link to FFScouter's data policy, as Torn's rules and FFScouter's guidance require.

Spec version built against: **1.26.0** (2026-12-15), pinned in `FfScouterApiV1Test` so a later drift is visible.

## What is deliberately *not* called

- No write endpoints exist in the app — the [read-only API premise](/torn-efficient/project/decisions/adr-007-read-only-api-premise/) means the client only ever issues `GET`-shaped reads (the v2 API key goes in the query string; there are no POSTs).
- No polling of endpoints that don't change on a countdown — travel, energy and nerve deadlines come from the API's own timestamps and are counted down locally by the timer the user arms (a system clock timer, or an exact-alarm fallback) ([Notifications & background work](/torn-efficient/reference/notifications-background-work/)).

## Model files

DTOs live next to the client in `core/api/model/` (`Models.kt`, `ForumModels.kt`, `FfScouterModels.kt`, `AuctionModels.kt`) with pure DTO→domain mappers in `model/WarMappers.kt`, `core/api/FfScouterApiV1.kt` and `core/data/mapper/Mappers.kt`, `core/data/mapper/AuctionMappers.kt`. See the [code map](/torn-efficient/reference/code-map/) for the full file list.

---

**Related**
- [Reference → API client & rate governor](/torn-efficient/reference/api-client/)
- [Reference → Data & storage](/torn-efficient/reference/data-storage/)
- [Architecture → Offline-first data flow](/torn-efficient/architecture/offline-first/)
