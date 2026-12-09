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
├── app/                    # Android app module
├── docs-site/              # Astro + Starlight documentation (this site)
├── docs/                   # Legacy docs (migrating to docs-site/)
│   ├── actions-implementation.md
│   ├── gitflow.md
│   └── performance-pitfalls.md
├── hooks/                  # Git hooks (pre-push guard)
├── gradle/                 # Gradle wrapper + version catalogs
├── .github/workflows/      # CI (ci.yml) + Docs deploy (docs.yml)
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
│   ├── core/
│   │   ├── api/           # Ktor client, RateGovernor, TornApiService
│   │   ├── data/          # Room database, DAOs, repositories
│   │   ├── di/            # ServiceContainer (manual DI)
│   │   ├── model/         # Domain models, DTOs, mappers
│   │   └── notif/         # WorkManager, channels, notifications
│   ├── feature/
│   │   ├── account/       # AccountViewModel, key entry/validation
│   │   ├── chain/         # ChainViewModel, targets, persistence
│   │   ├── events/        # Events/forum ViewModels
│   │   ├── faction/       # Faction war ViewModel
│   │   ├── status/        # Status ViewModel (vitals, stats)
│   │   └── appearance/    # Theme/animation settings
│   └── ui/
│       ├── theme/         # Compose Color, Type, Shape
│       ├── AppRoot.kt     # Tab navigation (when(selectedTab))
│       ├── MainActivity.kt
│       └── components/    # Shared Compose components
├── res/
│   ├── values/strings.xml # Only app_name
│   ├── drawable/          # Icons, launcher foreground
│   └── xml/               # Backup rules, preferences
└── AndroidManifest.xml
```

## Key files to know

| File | Purpose |
|------|---------|
| `core/di/ServiceContainer.kt` | Manual DI — all repositories, clients, schedulers |
| `core/api/RateGovernor.kt` | Rate limiting, priorities, coalescing, backoff |
| `core/data/TornDatabase.kt` | Room v4, destructive migration |
| `core/notif/RefreshScheduler.kt` | 15-min periodic + one-shot WorkManager |
| `ui/AppRoot.kt:104-112` | Tab selection — no NavHost |
| `feature/*/ViewModel.kt` | StateFlow + collectAsStateWithLifecycle |
| `gradle/libs.versions.toml` | Version catalog (Kotlin, Compose, Ktor, Room, etc.) |

## Documentation site (`docs-site/`)

```
docs-site/
├── astro.config.mjs         # Starlight config (site, base, i18n, sidebar)
├── package.json             # npm scripts (dev, build, check, gen:code-map)
├── src/
│   ├── content/docs/en/     # English pages
│   ├── content/docs/es/     # Spanish pages (mirrored)
│   ├── content/i18n/es.json # Starlight UI strings
│   ├── components/          # Hero, NeonCard, Screenshot, AppTab...
│   ├── styles/              # tokens, base, landing, components
│   └── assets/              # screenshots, diagrams, logo
├── scripts/                 # check-doc-paths, gen-code-map, optimize-screenshots
├── public/                  # .nojekyll, robots.txt, favicon
└── .github/workflows/docs.yml # Deploy to GitHub Pages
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