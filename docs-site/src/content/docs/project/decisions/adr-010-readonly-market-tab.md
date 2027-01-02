---
title: 'Read-only Market tab (ADR-010)'
description: Why the Market tab is read-only, uses a hand-written Canvas chart, coil-svg logos, and purely local watchlist/price-alert state.
sidebar: { order: 10, label: 'ADR-010 · Read-only Market tab' }
date: 2026-12-30
status: accepted
---

## Context

Torn has an in-game stock market, and players ask for price visibility in the app. Two constraints
shape any feature here:

- The [read-only API premise](../adr-007-read-only-api-premise/) (ADR-007): the app consumes GET-shaped
  reads only; trading, buying and selling stay on torn.com.
- The lightness rule: no new dependency or framework without a clear justification, and the app must
  stay fluid on minSdk 24.

The relevant endpoints are small and stable: `torn/stocks` (list with market + bonus metadata and SVG
logo URLs), `torn/{id}/stocks?cat=<range>` (one stock with chart history, newest-first) and
`user/stocks` (holdings + purchase transactions, requires a **Limited** key).

## Decision

Ship a **read-only Market tab** with these choices:

- **No trading, in-app or implied.** The tab browses prices/charts/watchlist/alerts; the only path to
  actually trading is opening Torn's stock page in the in-app browser (`GameTarget.StockMarket`),
  whose return refreshes the stock cache.
- **One new dependency: `coil-svg`.** Torn serves the stock logos as SVG from its own image host
  (`www.torn.com/images/v2/stock-market/logos/*.svg`). Coil with the SVG decoder renders them on a
  neutral tile (no monogram inside it — the acronym is already rendered next to the logo); no other
  image library, no vendored SVGs, no bundled logo assets.
- **SVG parser security note.** `coil-svg` decodes with `com.caverock:androidsvg-aar:1.4`, an old,
  effectively unmaintained parser with historical XXE / entity-expansion concerns. Exposure is
  bounded: logo URLs come only from Torn API responses over HTTPS (system trust anchors only,
  cleartext denied in `network_security_config.xml`), never from user input; Coil caps memory (10 %)
  and disk (50 MB) caches, and the image fetcher has explicit connect/read/write/call timeouts; any
  decode failure falls back to a plain placeholder tile. Revisit the decoder if a maintained alternative
  appears or Torn stops serving SVG.
- **Hand-written Compose Canvas chart.** `StockChart` / `StockChartGeometry` draw the area chart
  (line + gradient fill, high/low labels, scrub crosshair) in ~200 lines of pure Kotlin geometry +
  Canvas. No chart library, no candlesticks (Torn exposes no OHLC). Gesture contract: horizontal drag
  scrubs, vertical drag falls through to the page scroll.
- **Watchlist and price alerts are local-only state in Room** (v9 additive tables). Alerts use
  transition-only crossing semantics (fire on false→true, never latch, auto re-arm; creating/editing/
  re-enabling seeds the state so an already-met threshold does not notify) — the same pattern as the
  energy/nerve notifications. Evaluation piggybacks on foreground Market refreshes and the existing
  15-minute WorkManager cadence (one `torn/stocks` call per cadence, only while alerts are enabled);
  there is no new polling loop.
- **Progressive sparkline prefetch.** The list endpoint (`torn/stocks`) carries no history, so rows
  render without change/sparkline until a weekly detail (`cat=week`) is cached; once the list loads,
  missing details are fetched one at a time at `ApiPriority.BACKGROUND` through the rate governor —
  watchlist first, then descending price — so the 30/min budget and user actions are never starved.
- **Portfolio math is an estimate, labelled as such.** Cost basis is the weighted average of purchase
  transactions; the app shows no realized P/L and never claims tax-grade numbers. Holdings need a
  Limited key; without one the Portfolio view degrades to a "Limited key required" state while the
  Market view stays fully usable.
- **Internal deep link for alert taps.** Stock alerts open the in-app detail screen via the
  `AppTarget` contract (`com.torn.efficient.extra.APP_TARGET`, total parsing), mirroring the
  game-target notification contract rather than extending it.

## Consequences

- Positive: the market feature adds no navigation framework, no chart library, no polling loop and no
  new host that sees the API key; every piece of the new state is cache-first and wiped with the rest
  of the local data on key removal.
- Negative/accepted: SVG logos ride the same bounded Coil cache as avatars (10 % memory, 50 MB disk,
  honoring Torn's `Cache-Control` headers), so a logo can stay cached until its header expires; alert
  timing is "as fresh as the last refresh", not exact to the second; the Limited-key requirement is
  surfaced, not worked around.

## Alternatives considered

- **A charting library (e.g. a Compose chart lib)** — rejected: heavier than ~200 lines of geometry,
  fights the app's lightness rule, and no OHLC data means candlesticks are off the table anyway.
- **Trading via the API** — rejected: violates ADR-007; the app stays a read-only consumer.
- **Server-side alert evaluation** — rejected: there is no backend by design; local evaluation on the
  existing refresh cadence is sufficient for a companion app.

## References

- [User guide → Market](/torn-efficient/user-guide/market/)
- [Reference → Endpoints used](/torn-efficient/reference/endpoints/)
- [Reference → Data & storage](/torn-efficient/reference/data-storage/)
- [ADR-007 · Read-only API premise](../adr-007-read-only-api-premise/)