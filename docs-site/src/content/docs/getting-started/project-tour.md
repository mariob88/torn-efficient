---
title: 'Project tour'
description: 'High-level map of the repository structure and key directories.'
sidebar:
  label: 'Project tour'
  order: 3
---

## Repository root

```
torn-efficient/
├── app/                    # Android app module (single module)
├── docs-site/              # Astro + Starlight documentation (this site)
├── docs/                   # Legacy docs (migrating to docs-site/)
│   ├── distribution.md
│   ├── gitflow.md
│   ├── performance-pitfalls.md
│   ├── release-signing.md
│   └── supply-chain.md
├── hooks/                  # Git hooks (pre-push guard)
├── gradle/                 # Gradle wrapper + version catalog (libs.versions.toml)
├── tools/                  # asset generators (app-icon: launcher icon set)
├── .github/workflows/      # ci.yml, docs.yml, push-guard.yml, release.yml
├── security.md             # Security assessment (root)
├── AGENTS.md               # Agent rules (canonical)
├── README.md               # Pointer to docs-site + build commands
├── build.gradle.kts        # Root build script
├── settings.gradle.kts     # Module inclusion
└── gradle.properties       # Gradle/JVM settings
```

## App module (`app/`)

```
app/src/main/
├── kotlin/com/torn/efficient/
│   ├── MainActivity.kt    # ComponentActivity — edge-to-edge, content root
│   ├── TornApp.kt         # Application subclass
│   ├── core/
│   │   ├── api/           # Ktor client (TornHttp), RateGovernor, TornApiV2, ForumApiV2
│   │   ├── data/          # Room database, DAOs, repositories, mappers, SecureKeyStore
│   │   ├── di/            # ServiceContainer (manual DI)
│   │   ├── model/         # Domain models, DTOs, game rules
│   │   ├── notif/         # WorkManager refresh, channels, notifications
│   │   └── timer/         # Double-tap timers: clock-app timer + alarm fallback
│   ├── feature/
│   │   ├── chaining/      # ChainScreen + ViewModel (targets, persistence)
│   │   ├── events/        # Events/forum screens, cards, thread reader
│   │   ├── session/       # SessionScreen + ViewModel (key entry/validation)
│   │   └── status/        # Status screen, vitals, faction war window
│   └── ui/
│       ├── AppRoot.kt     # Tab navigation (when(selectedTab)) — no NavHost
│       ├── Formatting.kt  # Shared formatting helpers
│       ├── RememberAnimationsEnabled.kt / RememberClock.kt
│       ├── theme/         # Compose Color, Type, Shape
│       └── components/    # Shared Compose components (SectionCard, StatBar…)
├── res/
│   ├── values/            # strings.xml (app_name), colors.xml, themes.xml
│   ├── values-night/      # Dark theme values
│   ├── drawable/          # Launcher foreground + icons
│   ├── mipmap-*/          # Launcher icons
│   └── xml/               # Backup rules, network security config
└── AndroidManifest.xml
```

## Key files to know

| File | Purpose |
|------|---------|
| `core/di/ServiceContainer.kt` | Manual DI — all repositories, clients, schedulers |
| `core/api/RateGovernor.kt` | Rate limiting (30/min), priorities, in-flight coalescing |
| `core/data/TornDatabase.kt` | Room v4, destructive migration on schema change |
| `core/notif/RefreshScheduler.kt` | 15-min periodic + one-shot WorkManager |
| `ui/AppRoot.kt:103-114` | Tab selection — no NavHost |
| `feature/*/ViewModel.kt` | StateFlow + collectAsStateWithLifecycle |
| `gradle/libs.versions.toml` | Version catalog (Kotlin, Compose, Ktor, Room, etc.) |

## Documentation site (`docs-site/`)

```
docs-site/
├── astro.config.mjs         # Starlight config (site, base, i18n, sidebar)
├── package.json             # npm scripts (dev, build, check, gen:code-map)
├── src/
│   ├── content/docs/        # English pages (root locale)
│   ├── content/docs/es/     # Spanish pages (mirrored)
│   ├── content/i18n/es.json # Starlight UI strings
│   ├── components/          # Hero, NeonCard, Screenshot, AppTab...
│   ├── styles/              # tokens, base, landing, components
│   └── assets/              # screenshots, diagrams, logo
├── scripts/                 # check-doc-paths, gen-code-map, optimize-screenshots
└── public/                  # robots.txt, favicon.svg

# (deploy workflow lives at the repo root: .github/workflows/docs.yml)
```

## Configuration files

| File | Purpose |
|------|---------|
| `AGENTS.md` | Rules for AI agents (and humans) — branching, commits, verification |
| `docs/gitflow.md` | Git flow diagram + branch rules |
| `docs/performance-pitfalls.md` | 10 non-negotiable performance rules |
| `gradle/libs.versions.toml` | Centralized dependency versions |
| `hooks/pre-push` | Blocks direct push to main/develop |

---

**Related**

- [Architecture → Module map](/torn-efficient/architecture/module-map/)
- [Development → Local setup](/torn-efficient/development/local-setup/)
- [Contributing → Git flow](/torn-efficient/contributing/git-flow/)