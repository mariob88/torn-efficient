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
├── app/                    # Módulo app Android (módulo único)
├── docs-site/              # Documentación Astro + Starlight (este sitio)
├── docs/                   # Docs legados (migrando a docs-site/)
│   ├── distribution.md
│   ├── gitflow.md
│   ├── performance-pitfalls.md
│   ├── release-signing.md
│   └── supply-chain.md
├── hooks/                  # Git hooks (pre-push guard)
├── gradle/                 # Gradle wrapper + catálogo de versiones (libs.versions.toml)
├── tools/                  # Generadores de assets (app-icon: set de iconos del launcher)
├── .github/workflows/      # ci.yml, docs.yml, push-guard.yml, release.yml
├── security.md             # Evaluación de seguridad (raíz)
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
│   ├── MainActivity.kt    # ComponentActivity — edge-to-edge, raíz del contenido
│   ├── TornApp.kt         # Subclase de Application
│   ├── core/
│   │   ├── api/           # Cliente Ktor (TornHttp), RateGovernor, TornApiV2, ForumApiV2
│   │   ├── data/          # Base de datos Room, DAOs, repositorios, mappers, SecureKeyStore
│   │   ├── di/            # ServiceContainer (DI manual)
│   │   ├── model/         # Modelos de dominio, DTOs, reglas de juego
│   │   ├── notif/         # Refresco WorkManager, canales, notificaciones
│   │   └── timer/         # Temporizadores de doble toque: reloj + respaldo de alarma
│   ├── feature/
│   │   ├── chaining/      # ChainScreen + ViewModel (objetivos, persistencia)
│   │   ├── events/        # Pantallas de eventos/foro, cards, lector de hilos
│   │   ├── session/       # SessionScreen + ViewModel (entrada/validación clave)
│   │   └── status/        # Pantalla de estado, vitales, ventana de guerra de facción
│   └── ui/
│       ├── AppRoot.kt     # Navegación por pestañas (when(selectedTab)) — sin NavHost
│       ├── Formatting.kt  # Helpers de formato compartidos
│       ├── RememberAnimationsEnabled.kt / RememberClock.kt
│       ├── theme/         # Compose Color, Type, Shape
│       └── components/    # Componentes Compose compartidos (SectionCard, StatBar…)
├── res/
│   ├── values/            # strings.xml (app_name), colors.xml, themes.xml
│   ├── values-night/      # Valores del tema oscuro
│   ├── drawable/          # Launcher foreground + iconos
│   ├── mipmap-*/          # Iconos del launcher
│   └── xml/               # Reglas de backup, config de seguridad de red
└── AndroidManifest.xml
```

## Archivos clave a conocer

| Archivo | Propósito |
|---------|-----------|
| `core/di/ServiceContainer.kt` | DI manual — todos los repositorios, clientes, schedulers |
| `core/api/RateGovernor.kt` | Limitación de tasa (15/min), prioridades, coalescing de peticiones en curso |
| `core/data/TornDatabase.kt` | Room v4, migración destructiva al cambiar el esquema |
| `core/notif/RefreshScheduler.kt` | WorkManager 15-min periódico + one-shot |
| `ui/AppRoot.kt:103-114` | Selección de pestaña — sin NavHost |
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
└── public/                  # robots.txt, favicon.svg

# (el workflow de deploy está en la raíz del repo: .github/workflows/docs.yml)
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