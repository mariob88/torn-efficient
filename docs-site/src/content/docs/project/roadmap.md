---
title: 'Roadmap & scope'
description: 'Shipped, next, and never — the project roadmap and scope boundaries.'
sidebar:
  label: 'Roadmap & scope'
  order: 0
---

## Roadmap

### ✅ Shipped (v0.2.0)
- Status tab: vitals, battle stats, hospital/jail, cooldowns
- Faction war: score bars, chains, member columns, scout
- Events & forums: category tabs, feed, thread reader
- Auctions: read-only browse of ongoing/complete global auction-house listings, client-side filters, cursor paging
- Chain: Ready/Unavailable target list imported from your Torn lists, factions, advanced player search or player ids (tap to attack, drag to reorder), plus the API-backed chain watcher with threshold alerts
- Market: read-only stock list with SVG logos, search/sort/watchlist filter, detail chart with range pills and scrub, local watchlist, transition-only price alerts, Portfolio view with estimated cost basis (Limited key) — see [ADR-010](/torn-efficient/project/decisions/adr-010-readonly-market-tab/)
- Account: API key entry/validation, Keystore, sign-out
- Notifications: energy, nerve, travel; channels, gating
- Appearance: dark/light, animations toggle

### 🎯 Next (v1) — Actions & on-demand browser
- **Tappable data** — energy → gym, nerve → crimes, health → hospital, etc.
- **Warmed WebView** — foreground-warm (kept across an in-app sign-in hand-off, e.g. Google's "tap yes" 2FA), <100ms tap response, <1.5s first paint
- **Game links registry** — `GameTarget` → `TornUrls` verified table
- **One-way navigation** — no DOM reading, no POST to torn.com
- **Accessibility** — chevron, long-press, contrast affordances

*Design draft: the Actions & on-demand browser page ships together with the actions feature (v1) — see [Decisions (ADR)](/torn-efficient/project/decisions/) for what is already ratified.*

*Implementation plan: the phase-by-phase plan (and live status of what is implemented) is kept in the repo at [`docs/actions-implementation.md`](https://github.com/mariob88/torn-efficient/blob/develop/docs/actions-implementation.md) — §5 holds the verified `GameTarget` → Torn URL table.*

### 🔮 Later — Userscript runtime
- Sandboxed JS execution for user scripts
- Triggered by Torn page events
- **No automation**, **no DOM scraping** — read-only premise holds

### 🚫 Never
- ❌ Tab-stack browser (multi-tab WebView)
- ❌ Script manager / userscript marketplace
- ❌ Backend / cloud sync / Firebase
- ❌ Full inventory / bazaar / mail
- ❌ **Automation** (auto-train, auto-crime, auto-hospital)
- ❌ **DOM reading / scraping** — verified premise: API is read-only

---

**Related**
- [Project → Decisions (ADR)](/torn-efficient/project/decisions/)