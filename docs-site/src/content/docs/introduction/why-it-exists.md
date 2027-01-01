---
title: 'Why it exists'
description: 'The motivation and design philosophy behind torn-efficient.'
sidebar:
  label: 'Why it exists'
  order: 1
---

## The problem

The official Torn website works on mobile, but it's not *built* for mobile:

- **No offline access** — lose signal, lose your data
- **No native notifications** — energy full, travel arrived, nerve full
- **Cluttered UI** — desktop-first design, tiny tap targets
- **Repeated fetches** — no caching, hits rate limits fast
- **No Compose** — WebView wrappers feel sluggish

## The approach

torn-efficient was built to be the **native companion** you'd expect:

| Principle | Implementation |
|-----------|----------------|
| **Offline-first** | Room database caches every API response; UI reads from local Flow |
| **Respect the API** | `RateGovernor` enforces 30 calls/min with priority classes and coalescing |
| **Battery-conscious** | Fixed 15-min WorkManager + one-shot on return; no polling |
| **Secure by default** | API key in `EncryptedSharedPreferences` + Keystore, self-healing fallback |
| **Native feel** | Material 3, Compose animations, haptics, pull-to-refresh |
| **Read-only premise** | [ADR-007 · Read-only API](/torn-efficient/project/decisions/adr-007-read-only-api-premise/) — the app links, never acts |

## What we deliberately don't do

- ❌ **No automation** — no auto-train, auto-crime, auto-hospital
- ❌ **No DOM reading** — the on-demand browser is a *viewer*, not a scraper. The one scoped exception is the city-map overlay: a local, highlight-only script that reads data Torn's own city page already loaded (its in-page model / mapData response) to mark spawned items. It makes no requests, collects nothing, and no app screen depends on it — every native screen still renders purely from the official API and the Room cache.
- ❌ **No backend** — your data stays on your device
- ❌ **No inventory/bazaar/mail** — scope is intentionally narrow (v0); the one market surface is the read-only **Auctions** tab, which only *browses* the global auction house (never bids, never lists)

## For contributors

The codebase is designed to be **approachable**:
- Single module, manual DI, no Hilt/Koin
- No Navigation-Compose graph (simple `when(selectedTab)`)
- Explicit coroutines, no hidden magic
- 15 unit test files covering the critical paths

---

**Related**

- [What is torn-efficient?](/torn-efficient/introduction/what-is-torn-efficient/)
- [Architecture → Overview](/torn-efficient/architecture/overview/)
- [Project → Decisions (ADR)](/torn-efficient/project/decisions/)