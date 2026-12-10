---
title: 'First launch & API key'
description: 'Setting up your Torn API key on first launch and understanding key storage.'
sidebar:
  label: 'First launch & API key'
  order: 2
---

## First launch flow

1. **Open the app** — you land on the Status tab; if no key is set, the Account tab shows a connect screen instead of your data
2. **Go to the Account tab** (bottom-right) — it shows an **API key** field and a connect button
3. **Paste your Torn API key** — get it from [Torn Preferences → API](https://www.torn.com/preferences.php#tab=api)
4. **Tap "Save key"** — the app validates the key (calls `user/?selections=basic`) and starts the initial sync

## Getting your API key

1. Log in to [Torn.com](https://www.torn.com)
2. Go to **Preferences** → **API** tab
3. Generate a new key (or use existing)
4. **Copy the key** — you can view it anytime in Preferences → API
5. **Select scope**: Choose `public`, `minimal`, `limited`, or `full` (the app needs at least `minimal`)

> ⚠️ **Never share your API key.** Anyone with it has full read access to your Torn account data.

## How the key is stored

| Layer | Implementation |
|-------|----------------|
| **Primary** | `EncryptedSharedPreferences` + Android Keystore (AES-256-GCM) |
| **Fallback** | In-memory only (if Keystore unavailable/unusable) |
| **Self-healing** | On Keystore corruption, app wipes encrypted store and falls back to memory |

The key **never touches disk in plaintext**. Even a rooted device cannot easily extract it from the Keystore-backed encryption.

## Key validation

On save, the app calls `user/?selections=basic` to verify:
- Key is valid (not revoked)
- Key has required scopes
- Network is reachable

If validation fails, you'll see an error. Common causes:
- Typo in the key
- Key revoked/regenerated on Torn
- No internet connection
- Rate limited (wait a minute)

## Signing out

Account screen → **Sign out** → confirms deletion of:
- Encrypted API key
- All cached Room data
- Preferences

The app returns to the empty Account screen.

---

**Related**

- [Account & security](/torn-efficient/user-guide/account-security/)
- [Reference → Data & storage](/torn-efficient/reference/data-storage/)
- [Architecture → Invariants](/torn-efficient/architecture/invariants/)