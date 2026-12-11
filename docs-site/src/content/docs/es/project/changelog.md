---
title: 'Registro de cambios'
description: 'Qué se entregó en cada release, agrupado por versión y enlazado a los PRs que lo hicieron posible.'
sidebar:
  label: 'Registro de cambios'
  order: 1
---

Curado a mano, del más reciente al más antiguo. Los releases de la app se cortan desde `main` (etiquetados `vX.Y.Z`); cada entrada enlaza los PRs que la entregaron. Los cambios solo de documentación y CI se listan brevemente — ver el [flujo de releases](/torn-efficient/es/development/release-flow/) para cómo se cortan las versiones.

## v0.2.1 — 2026-12-11

Actualización de toolchain y dependencias — sin cambios visibles para el usuario.

- **Toolchain** — Kotlin 2.5.0, AGP 9.4.1, Gradle 9.8.1, KSP 2.3.15 y Room 2.8.5 (obligatorio bajo KSP2) ([#51](https://github.com/mariob88/torn-efficient/pull/51))
- **Dependencias de runtime** — Compose BOM 2026.12.00, ktor 3.6.2, kotlinx-serialization 1.13.0, coroutines 1.11.0 y WorkManager 2.12.0; `compileSdk` 37.2 (`targetSdk` sigue en 35) ([#53](https://github.com/mariob88/torn-efficient/pull/53))
- **CI** — dependabot ahora apunta a `develop`, y los SHAs de las actions están fijados en los workflows ([#52](https://github.com/mariob88/torn-efficient/pull/52))

## v0.2.0 — 2026-12-11

La app v0 completa, liberada a `main` por primera vez. Lo más destacado desde la v0.1.0:

- **Núcleo v0** — pantalla de estado offline-first con barras animadas, tarjetas de un vistazo, ventana de guerra de facción, eventos y foros, cadena, cuenta, notificaciones y temas ([#5](https://github.com/mariob88/torn-efficient/pull/5), [#6](https://github.com/mariob88/torn-efficient/pull/6), [#7](https://github.com/mariob88/torn-efficient/pull/7), [#10](https://github.com/mariob88/torn-efficient/pull/10), [#11](https://github.com/mariob88/torn-efficient/pull/11), [#13](https://github.com/mariob88/torn-efficient/pull/13), [#15](https://github.com/mariob88/torn-efficient/pull/15))
- **Animaciones de tarjetas** — viaje, cooldowns, banco de la ciudad, trabajo y fondo de facción ([#14](https://github.com/mariob88/torn-efficient/pull/14), [#16](https://github.com/mariob88/torn-efficient/pull/16), [#17](https://github.com/mariob88/torn-efficient/pull/17), [#18](https://github.com/mariob88/torn-efficient/pull/18))
- **Temporizadores de doble toque** — tarjetas de energía, nervio, viaje y cooldowns ([#19](https://github.com/mariob88/torn-efficient/pull/19))
- **Endurecimiento de seguridad** — 16 hallazgos resueltos, verificación de cadena de suministro de dependencias ([#21](https://github.com/mariob88/torn-efficient/pull/21), [#22](https://github.com/mariob88/torn-efficient/pull/22))
- **Sitio de documentación** — este sitio: contenido, traducción al español, diagramas, sistema de diseño y gobernanza ([#23](https://github.com/mariob88/torn-efficient/pull/23)–[#35](https://github.com/mariob88/torn-efficient/pull/35))

## v0.1.0 — 2026-11-30

Primer release: el esqueleto de la app y las salvaguardas de contribución.

- **Herramientas de release** — `versionCode`/`versionName` fijados en `0.1.0`, pre-push hook que bloquea pushes directos a ramas protegidas, guard de push en CI ([#1](https://github.com/mariob88/torn-efficient/pull/1))
- **App esqueleto** — proyecto mínimo Kotlin/Compose con CI y documentación de [git flow](/torn-efficient/es/contributing/git-flow/)

> Nota: el conjunto de funciones v0 anterior se desarrolló en `develop` después de esta etiqueta; se libera en el próximo corte desde `main`.

---

**Relacionado**
- [Desarrollo → Flujo de releases](/torn-efficient/es/development/release-flow/)
- [Proyecto → Hoja de ruta y alcance](/torn-efficient/es/project/roadmap/)
