---
title: 'Recorrido por el proyecto'
description: 'Mapa de alto nivel de la estructura del repositorio y directorios clave.'
sidebar:
  label: 'Recorrido por el proyecto'
  order: 3
---

## Raíz del repositorio

```
torn-efficient/
├── app/                    # Módulo app Android
├── docs-site/              # Documentación Astro + Starlight (este sitio)
├── docs/                   # Docs legados (migrando a docs-site/)
│   ├── actions-implementation.md
│   ├── gitflow.md
│   └── performance-pitfalls.md
├── hooks/                  # Git hooks (pre-push guard)
├── gradle/                 # Gradle wrapper + catálogos de versiones
├── .github/workflows/      # CI (ci.yml) + Deploy docs (docs.yml)
├── AGENTS.md               # Reglas para agentes (canónico)
├── README.md               # Puntero a docs-site + comandos de build
├── build.gradle.kts        # Script build raíz
├── settings.gradle.kts     # Inclusión de módulos
└── gradle.properties       # Configuración Gradle/JVM
```

## Módulo app (`app/`)

```
app/src/main/
├── kotlin/com/torn/efficient/
│   ├── core/
│   │   ├── api/           # Cliente Ktor, RateGovernor, TornApiService
│   │   ├── data/          # Base de datos Room, DAOs, repositorios
│   │   ├── di/            # ServiceContainer (DI manual)
│   │   ├── model/         # Modelos de dominio, DTOs, mappers
│   │   └── notif/         # WorkManager, canales, notificaciones
│   ├── feature/
│   │   ├── account/       # AccountViewModel, entrada/validación clave
│   │   ├── chain/         # ChainViewModel, objetivos, persistencia
│   │   ├── events/        # ViewModels de eventos/foro
│   │   ├── faction/       # ViewModel de guerra de facción
│   │   ├── status/        # ViewModel de estado (vitales, stats)
│   │   └── appearance/    # Ajustes de tema/animaciones
│   └── ui/
│       ├── theme/         # Compose Color, Type, Shape
│       ├── AppRoot.kt     # Navegación por pestañas (when(selectedTab))
│       ├── MainActivity.kt
│       └── components/    # Componentes Compose compartidos
├── res/
│   ├── values/strings.xml # Solo app_name
│   ├── drawable/          # Iconos, launcher foreground
│   └── xml/               # Reglas de backup, preferencias
└── AndroidManifest.xml
```

## Archivos clave a conocer

| Archivo | Propósito |
|---------|-----------|
| `core/di/ServiceContainer.kt` | DI manual — todos los repositorios, clientes, schedulers |
| `core/api/RateGovernor.kt` | Limitación de tasa, prioridades, coalescing, backoff |
| `core/data/TornDatabase.kt` | Room v4, migración destructiva |
| `core/notif/RefreshScheduler.kt` | WorkManager 15-min periódico + one-shot |
| `ui/AppRoot.kt:104-112` | Selección de pestaña — sin NavHost |
| `feature/*/ViewModel.kt` | StateFlow + collectAsStateWithLifecycle |
| `gradle/libs.versions.toml` | Catálogo de versiones (Kotlin, Compose, Ktor, Room, etc.) |

## Sitio de documentación (`docs-site/`)

```
docs-site/
├── astro.config.mjs         # Config Starlight (site, base, i18n, sidebar)
├── package.json             # Scripts npm (dev, build, check, gen:code-map)
├── src/
│   ├── content/docs/        # Páginas en inglés (locale raíz)
│   ├── content/docs/es/     # Páginas en español (espejo)
│   ├── content/i18n/es.json # Strings UI de Starlight
│   ├── components/          # Hero, NeonCard, Screenshot, AppTab...
│   ├── styles/              # tokens, base, landing, components
│   └── assets/              # capturas, diagramas, logo
├── scripts/                 # check-doc-paths, gen-code-map, optimize-screenshots
├── public/                  # .nojekyll, robots.txt, favicon
└── .github/workflows/docs.yml # Deploy a GitHub Pages
```

## Archivos de configuración

| Archivo | Propósito |
|---------|-----------|
| `AGENTS.md` | Reglas para agentes IA (y humanos) — ramas, commits, verificación |
| `docs/gitflow.md` | Diagrama git flow + reglas de ramas |
| `docs/performance-pitfalls.md` | 10 reglas de rendimiento no negociables |
| `gradle/libs.versions.toml` | Versiones de dependencias centralizadas |
| `hooks/pre-push` | Bloquea push directo a main/develop |

---

**Relacionado**

- [Arquitectura → Mapa de módulos](/torn-efficient/es/architecture/module-map/)
- [Desarrollo → Entorno local](/torn-efficient/es/development/local-setup/)
- [Contribuir → Flujo de ramas](/torn-efficient/es/contributing/git-flow/)