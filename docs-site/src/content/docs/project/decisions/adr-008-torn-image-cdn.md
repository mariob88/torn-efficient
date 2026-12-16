---
title: 'Torn image CDN for avatars (ADR-008)'
description: Why the app fetches profile pictures from profileimages.torn.com, and the limits that keep it within Torn's rules.
sidebar: { order: 8, label: 'ADR-008 · Torn image CDN' }
date: 2026-12-16
status: accepted
---

## Context

Torn exposes a player's profile picture URL in the API (`profile.image` on `GET /user` and
`GET /user/{id}/profile`) but serves the bytes from a separate host,
`https://profileimages.torn.com/<uuid>-<userid>.png`. There is **no thumbnail endpoint**:
`_100.png`, `.webp`, `?w=100` and `-100x100.png` all return 404, and source images can be up
to Torn's 5 MB upload limit (sampled pictures ranged from 83 KB / 488×671 to 1.18 MB /
921×1267).

Two constraints shaped the decision:

- The Torn rules forbid additional non-API requests to Torn that are not manually initiated.
  Fetching an image is a request the API itself points at, on a different host.
- The app's network policy and key handling assume a single host (`api.torn.com`) that receives
  the API key. A second host must be declared explicitly and must never see the key.

## Decision

The app renders Torn avatars directly from `profileimages.torn.com`:

- The URL comes **from the API response** and is cached in the `status` Room row
  (`profileImageUrl`); the app never guesses or constructs image URLs.
- Images load **only when a screen renders an avatar the user is looking at**. There is no
  polling, background prefetch, or speculative download.
- The image stack is a dedicated Coil `ImageLoader` with its own OkHttp client. The API key is
  injected only into `api.torn.com` URLs, so there is no path for it to reach the image host.
- `network_security_config.xml` declares both hosts with cleartext disabled and system trust
  anchors only.
- Tor is not part of this decision; the app has no image scraping or `www.torn.com` requests.

Measured cost on the same picture: 122 KB PNG became 20 KB with `Accept: image/webp`. Coil
negotiates WebP, downsamples to the requested `size()` at decode time (56 dp/64 dp avatars),
and keeps encoded bytes for the CDN-stated 31-day `max-age`. The cache is capped at 50 MB and
evicted by LRU.

## Consequences

- Players without a custom picture (`"image": null`) and stale URLs (the UUID changes when a
  player replaces their picture) render the letter circle fallback.
- The app now talks to two hosts; [ADR-002](/torn-efficient/project/decisions/adr-002-native-core-over-webview/)
  is amended accordingly.
- Avatar bytes are third-party, unmoderated user content. Google Play distribution is
  aspirational, not imminent; a blur or opt-out must be revisited before any Play submission.
- Thread-author avatars are deliberately out of scope: they would cost one `user/{id}/profile`
  call per distinct author against the same API budget. Forum posts show their already-parsed
  like/dislike counts instead.

## References

`core/di/ServiceContainer.kt`, `ui/components/PlayerAvatar.kt`, `core/api/model/Models.kt`,
`res/xml/network_security_config.xml`, `docs/performance-pitfalls.md`.
