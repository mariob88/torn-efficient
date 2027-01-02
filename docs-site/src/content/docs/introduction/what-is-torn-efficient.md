---
title: 'What is torn-efficient?'
description: 'Overview of the torn-efficient Android app for the Torn browser game.'
sidebar:
  label: 'What is torn-efficient?'
  order: 0
---

torn-efficient is an **unofficial Android application** for the [Torn](https://www.torn.com) browser-based RPG. It provides a native, offline-first interface to your Torn account data using the official Torn API.

## Key characteristics

- **Offline-first**: All data is cached locally in a Room database. The app works without a network connection after the initial sync.
- **Cache-friendly**: Smart refresh scheduling respects Torn's rate limits (30 calls/minute) and prioritizes fresh data.
- **100% Kotlin + Compose**: Built with Material 3 and Jetpack Compose, no XML layouts.
- **No backend**: Your API key never leaves your device. Stored securely using `EncryptedSharedPreferences` backed by Android Keystore.
- **Lightweight**: 140 Kotlin files, single Gradle module, minSdk 24.

## What you can do

- View your character **status** (vitals, battle stats, hospital/jail, cooldowns)
- Browse **faction war** windows with live score bars and chain tracking
- Read **events & forums** with category tabs and thread reader
- Browse the **auction house** — ongoing and completed global listings with client-side filters (read-only)
- Manage **chain** targets with persistent ordering
- Browse the **stock market** read-only — prices, charts, a local watchlist and price alerts
- Configure **notifications** for energy, nerve, and travel
- Follow the system **dark/light theme** (the app has no in-app appearance toggle yet)

## What this is not

- ❌ Not affiliated with Torn or M. M. G.
- ❌ Not a cheat, bot, or automation tool
- ❌ No inventory management, no bazaar, no mail
- ❌ No write operations — read-only API consumer

## Status

**v0 — stable core**. The six main tabs (Status, Social, Auctions, Chain, Market, Account) are functional for read-only use. **Chain has been redesigned** — watcher, target list and advanced search are complete. The **actions / on-demand browser** feature (tappable links opening a warmed WebView) is in design phase — see [Project → Roadmap](/torn-efficient/project/roadmap/).

---

**Related**

- [Why it exists](/torn-efficient/introduction/why-it-exists/)
- [Status & disclaimer](/torn-efficient/introduction/status-disclaimer/)
- [Getting started → Requirements](/torn-efficient/getting-started/requirements/)