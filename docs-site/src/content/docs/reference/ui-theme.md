---
title: 'UI & theme'
description: 'The Torn-inspired palette, type scale, dark-mode behavior, shared components, and how motion respects system settings.'
sidebar:
  label: 'UI & theme'
  order: 4
---

All UI is Jetpack Compose (Material 3) with a fixed, hand-tuned Torn palette — **no Material You dynamic color**, to stay lightweight ([ADR-001 · Scope & UI toolkit](/torn-efficient/project/decisions/adr-001-scope-ui-toolkit/)). The theme is defined in `ui/theme/` and the shell in `ui/AppRoot.kt`.

## Colors (`ui/theme/Color.kt`)

### Schemes

| Role | Dark | Light |
|------|------|-------|
| Primary | `0xFFEF5350` (light crimson) | `0xFFB00020` (Torn crimson) |
| Background | `0xFF10100F` | `0xFFF7F3F2` |
| Surface | `0xFF1B1B1A` | `0xFFFFFFFF` |
| Surface variant | `0xFF2A2A28` | `0xFFF0E7E5` |

Dark mode is **on by default and follows the system** (`isSystemInDarkTheme()`); the app was designed dark-first.

### Status bar colors (the meters)

| Token | Color | Used for |
|-------|-------|----------|
| `EnergyColor` | `0xFFE0A100` (amber) | Energy bar, timer accent |
| `NerveColor` | `0xFF8E44AD` (purple) | Nerve bar |
| `HealthColor` | `0xFF2E7D32` (green) | Health bar |
| `HappyColor` | `0xFFF06292` (pink) | Happy bar |

### Card & category accents

Job `0xFF5C9CE6`, travel `0xFF4DB6AC`, faction `0xFFEF5350`, enemy faction `0xFF42A5F5`, battle `0xFFAB47BC`, bank `0xFF66BB6A`. Event feed categories: combat `0xFFEF5350`, hospital `0xFFF06292`, jail `0xFFA1887F`, system `0xFF9E9E9E`.

## Typography (`ui/theme/Type.kt`)

A small, fixed scale (default font family):

| Style | Size / line height | Weight |
|-------|--------------------|--------|
| `headlineSmall` | 24 sp / 32 sp | SemiBold |
| `titleLarge` | 20 sp / 28 sp | SemiBold |
| `titleMedium` | 16 sp / 24 sp | Medium |
| `bodyLarge` | 16 sp / 24 sp | Normal |
| `bodyMedium` | 14 sp / 20 sp | Normal |
| `labelSmall` | 11 sp / 16 sp | Medium |

## Shared components (`ui/components/`)

| Component | Purpose |
|-----------|---------|
| `StatBar.kt` | The animated status meter (energy/nerve/health/happy) — the visual heart of the app. |
| `SectionCard.kt` | A titled card container for the secondary status cards. |
| `SectionHeader.kt` | Section titles inside screens. |
| `EmptyState.kt` | The standard "nothing here yet" placeholder (no key, empty feed, …). |

## Motion & accessibility

- `ui/RememberAnimationsEnabled.kt` reads the system `ANIMATOR_DURATION_SCALE`; when the user has disabled animations, the war window renders a static bar instead of shimmering.
- `ui/RememberClock.kt` drives a 1 Hz display clock that is active only while its screen is visible — no background ticking.
- The bottom navigation uses hand-built `SocialIcon` / `AuctionsIcon` ImageVectors rather than an icon-font dependency.

## Shell (`ui/AppRoot.kt`)

A private `Tab` enum (STATUS / SOCIAL / AUCTIONS / CHAIN / ACCOUNT) drives a `Scaffold` with a `CenterAlignedTopAppBar` and bottom `NavigationBar`; screen switching is a plain `when(selectedTab)` over the five feature screens, with the selected tab kept in `rememberSaveable`. No navigation library — see [Module map](/torn-efficient/architecture/module-map/) for how this fits together.

---

**Related**
- [Architecture → Module map](/torn-efficient/architecture/module-map/)
- [Reference → Game rules](/torn-efficient/reference/game-rules/)
- [ADR-001 · Scope & UI toolkit](/torn-efficient/project/decisions/adr-001-scope-ui-toolkit/)
