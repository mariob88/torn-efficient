---
title: 'Registro de cambios'
description: 'Qué se entregó en cada release, agrupado por versión y enlazado a los PRs que lo hicieron posible.'
sidebar:
  label: 'Registro de cambios'
  order: 1
---

Curado a mano, del más reciente al más antiguo. Los releases de la app se cortan desde `main` (etiquetados `vX.Y.Z`); cada entrada enlaza los PRs que la entregaron. Los cambios solo de documentación y CI se listan brevemente — ver el [flujo de releases](/torn-efficient/es/development/release-flow/) para cómo se cortan las versiones.

## v0.7.0 — 2027-01-01

La pestaña Subastas de solo lectura, endurecimiento de seguridad y una actualización de dependencias parcheada.

- **Pestaña Subastas** — una quinta pestaña inferior navega la casa de subastas global de Torn en solo lectura: En curso, Historial (ventas completadas) y Mis anuncios (clave Limited/con datos sensibles), rareza y bonificaciones de objetos únicos, filtros en cliente (tipo, rareza, bonificaciones, rangos de daño/precisión, ventana de fin, pujas, orden, nombre/vendedor, límites de precio), paginación automática por cursor con pull-to-refresh, y un botón Abrir casa de subastas para pujar o gestionar anuncios en el navegador interno; los anuncios viven solo en memoria, sin caché Room ([#133](https://github.com/mariob88/torn-efficient/pull/133))
- **Historial de precios** — tocar cualquier anuncio de subasta abre una hoja por ítem con el precio medio, mínimo y máximo de hasta las 200 ventas completadas más recientes, un filtro por tirada de bonificación para únicos y la lista de ventas individuales ([#133](https://github.com/mariob88/torn-efficient/pull/133))
- **Endurecimiento de seguridad** — análisis CodeQL para el sitio de docs y subida SARIF de Android Lint a code scanning, stream semanal de Dependabot para npm, escaneo de secretos de todo el árbol en CI, cookies de terceros rechazadas en el WebView principal mientras el popup OAuth conserva su sesión, y documentación explícita de que la clave separada de FFScouter va solo a ffscouter.com ([#137](https://github.com/mariob88/torn-efficient/pull/137))
- **Dependencias de seguridad** — transitivas de build-tooling fijadas y parcheadas (Bouncy Castle 1.87, Guava 33.8.0-jre, commons-lang3 3.22.0, httpclient 4.5.14, jose4j 0.9.7, jdom2 2.0.6.1) para cerrar las alertas abiertas de Dependabot, más actualizaciones de runtime a core-ktx 1.20.0, KSP 2.3.16 y Ktor 3.6.3 ([#131](https://github.com/mariob88/torn-efficient/pull/131), [#139](https://github.com/mariob88/torn-efficient/pull/139))
- **Pestaña Social** — el punto de eventos no vistos es más grande y lleva un anillo blanco para destacar sobre la barra de navegación oscura ([#130](https://github.com/mariob88/torn-efficient/pull/130))
- **Tooling** — pruebas en dispositivo en paralelo con `applicationId` de debug por agente (`-PagentId=<slug>`) y un helper `device-lock` para operaciones compartidas de Waydroid ([#132](https://github.com/mariob88/torn-efficient/pull/132))

## v0.6.0 — 2026-12-18

Pulido de la pestaña Estado, cooldowns en vivo y el punto de eventos no vistos en Social.

- **Cabecera de Estado** — el saldo de TC abre ahora el banco, el saldo de puntos aparece como una línea atenuada con un icono de puntos debajo (un toque abre la Points Store, doble toque el Points Market), el icono del mapa pasa a la esquina superior derecha junto al de refrescar (ahora abajo a la derecha), y las píldoras de viaje/estado abren sus páginas correspondientes de viaje, hospital o cárcel ([#104](https://github.com/mariob88/torn-efficient/pull/116), [#109](https://github.com/mariob88/torn-efficient/pull/112), [#120](https://github.com/mariob88/torn-efficient/pull/120))
- **Adicción a drogas** — una píldora de estado muestra el porcentaje de adicción del icono del cerebro de Torn cuando existe y abre la página de viaje ([#107](https://github.com/mariob88/torn-efficient/pull/118))
- **Tarjetas de cooldowns y trabajo** — los cooldowns de booster y médico aparecen junto a los de droga, educación y crimen organizado; la tarjeta de Cooldowns se mantiene compacta mostrando tres filas con un control **Show more** que amplía la tarjeta con un ligero zoom para revelar el resto; tocar la tarjeta de Trabajo abre jobs.php ([#106](https://github.com/mariob88/torn-efficient/pull/113), [#105](https://github.com/mariob88/torn-efficient/pull/111), [#120](https://github.com/mariob88/torn-efficient/pull/120))
- **Punto de no vistos en Social** — un punto rojo en la pestaña Social y una línea «N unseen events» aparecen cuando Torn informa eventos no vistos, alimentado solo por `user/newevents` (la actividad del foro nunca lo activa) y se borra al quitar la clave ([#120](https://github.com/mariob88/torn-efficient/pull/120))
- **Resaltado en el mapa de la ciudad** — el mapa de la ciudad del navegador interno marca los objetos aparecidos con un overlay local solo de resaltado que lee datos ya cargados por la página y nunca hace peticiones ni recoge nada ([#108](https://github.com/mariob88/torn-efficient/pull/119))
- **Gestión de la clave de FFScouter** — cambia o elimina la clave separada de FFScouter desde la pestaña Cuenta (con confirmación), incluso con los estimates desactivados, sin tocar tu clave de Torn ni tus datos locales ([#103](https://github.com/mariob88/torn-efficient/pull/115))
- **Enlaces de perfil** — tocar tu avatar en las pestañas Estado o Cuenta abre tu perfil de Torn en el navegador interno ([#110](https://github.com/mariob88/torn-efficient/pull/114))

## v0.5.0 — 2026-12-17

Estimates de battle stats de FFScouter (opt-in), avatares de jugador y correcciones de la pestaña de cuenta.

- **Estimates de FFScouter** — estimates de battle stats de un tercero ([ffscouter.com](https://ffscouter.com/), opt-in): una insignia degradada teñida por la ratio de FairFight aparece junto a los miembros de la guerra de facción y a las filas de objetivos de la cadena (ambas listas ordenables por la estimate), y el diálogo de exploración de jugador gana un bloque completo de estimates; la pestaña de cuenta lleva el interruptor, la clave y la línea de estado, todo detrás de un modelo de dos claves — tu clave de Torn nunca se envía a un tercero ([#95](https://github.com/mariob88/torn-efficient/pull/95), [#97](https://github.com/mariob88/torn-efficient/pull/97), [#98](https://github.com/mariob88/torn-efficient/pull/98), [#99](https://github.com/mariob88/torn-efficient/pull/99), [#100](https://github.com/mariob88/torn-efficient/pull/100))
- **Avatares de jugador** — fotos de perfil reales del CDN de imágenes de Torn en las pestañas Estado y Cuenta, con el círculo de letras como fallback permanente ([#94](https://github.com/mariob88/torn-efficient/pull/94))
- **Governor de ritmo del foro** — las peticiones del foro ahora pasan por el governor de ritmo compartido, como cualquier otra llamada de API ([#93](https://github.com/mariob88/torn-efficient/pull/93))
- **Correcciones de la cuenta** — una única fila de identidad sustituye al bloque de cabecera duplicado, y el ritmo de recuperación de energía sigue ahora el estado de donante ([#101](https://github.com/mariob88/torn-efficient/pull/101))
- **Tooling** — Bouncy Castle 1.85 parcheado forzado para las herramientas de lint ([#91](https://github.com/mariob88/torn-efficient/pull/91))

## v0.4.0 — 2026-12-15

El rediseño de la pestaña Cadena: watcher vía API, listas de objetivos y búsqueda avanzada.

- **Chain watcher** — un watcher en servicio en primer plano monitoriza la cadena de tu facción (cadencia por defecto de 15s, 30s en reposo) con alertas confirmadas a 1:30 / 1:00 / 0:30 restantes y al terminar la cadena; las alarmas exactas mantienen las alertas puntuales en Doze ([#80](https://github.com/mariob88/torn-efficient/pull/80), [#87](https://github.com/mariob88/torn-efficient/pull/87))
- **Lista de objetivos** — secciones de Listos/No disponibles alimentadas por tus listas Targets/Enemies de Torn, la lista de una facción (la enemiga en guerra se carga sola), ids/URLs de jugador o la búsqueda avanzada; arrastra para reordenar, toca para atacar, barridos de estado en segundo plano, acciones de eliminar todo y un límite de 50 jugadores mostrado en la cabecera ([#85](https://github.com/mariob88/torn-efficient/pull/85), [#86](https://github.com/mariob88/torn-efficient/pull/86))
- **Búsqueda avanzada** — la gramática completa de filtros de Torn (estado, última acción, género, rangos de nivel/antigüedad, facciones) con paginación consciente de la cuota, Barajar resultados, seleccionar todo y filtros recordados; los estados importados se refrescan en segundo plano en lugar de bloquear la hoja ([#86](https://github.com/mariob88/torn-efficient/pull/86))
- **Correcciones** — gestos de doble toque unificados para que el temporizador de estado se arme de forma fiable ([#81](https://github.com/mariob88/torn-efficient/pull/81)); el navegador interno ya no tarjeta páginas 5xx que se renderizaron ([#82](https://github.com/mariob88/torn-efficient/pull/82)); quitar la clave de API ahora también detiene el chain watcher ([#87](https://github.com/mariob88/torn-efficient/pull/87))
- **Docs y tooling** — flujo de trabajo con worktrees de git documentado ([#78](https://github.com/mariob88/torn-efficient/pull/78)); páginas en español sincronizadas, incluida la traducción completa de la guía de cadena y la captura renovada ([#84](https://github.com/mariob88/torn-efficient/pull/84), [#88](https://github.com/mariob88/torn-efficient/pull/88))

## v0.3.1 — 2026-12-14

Corrección del navegador interno, pie de proyecto e icono de launcher synthwave.

- **Corrección del navegador interno** — el navegador ahora sobrevive a un cambio de app de OAuth/2FA: el prompt de 2FA «tap yes» de Google ya no destruye los WebView, así que el inicio de sesión se completa al volver a la app ([#72](https://github.com/mariob88/torn-efficient/pull/72))
- **Pie de proyecto** — la pestaña de cuenta añade un pie con el icono de GitHub (abre el repo) y un botón de documentación ([#73](https://github.com/mariob88/torn-efficient/pull/73))
- **Icono de launcher synthwave** — el icono provisional se sustituye por un set de iconos adaptativos synthwave hecho a mano derivado de la paleta de marca ([#74](https://github.com/mariob88/torn-efficient/pull/74))
- **Branding** — banner del README y logo en la cabecera del sitio ([#75](https://github.com/mariob88/torn-efficient/pull/75))

## v0.3.0 — 2026-12-14

Las bases de las acciones: navegador interno, deep links de notificaciones y una pasada de seguridad.

- **Navegador interno** — navegador interno acotado y bajo demanda para los enlaces del juego: bases ([#62](https://github.com/mariob88/torn-efficient/pull/62)), enlaces de la pantalla de estado + actualización al volver ([#63](https://github.com/mariob88/torn-efficient/pull/63)), resto de enlaces del juego ([#64](https://github.com/mariob88/torn-efficient/pull/64))
- **Deep links de notificaciones** — tocar una notificación de estado del juego abre la app en la página de Torn correspondiente ([#67](https://github.com/mariob88/torn-efficient/pull/67))
- **Temporizador de doble toque para detención** — el doble toque en el banner de hospital/carcel arma un temporizador del reloj del sistema para tu salida ([#61](https://github.com/mariob88/torn-efficient/pull/61))
- **Endurecimiento de seguridad** — 8 hallazgos de auditoría resueltos ([#70](https://github.com/mariob88/torn-efficient/pull/70))
- **Toolchain y docs** — Gradle wrapper 9.9.4 ([#66](https://github.com/mariob88/torn-efficient/pull/66)); solo docs: Fase 4 marcada como saltada y matriz de aceptación publicada ([#65](https://github.com/mariob88/torn-efficient/pull/65), [#68](https://github.com/mariob88/torn-efficient/pull/68)), páginas en español sincronizadas ([#69](https://github.com/mariob88/torn-efficient/pull/69))

## v0.2.2 — 2026-12-12

Temporizadores en la app de reloj y licencia open source.

- **Temporizadores en la app de reloj** — el doble toque en una tarjeta de energía, nervio, viaje o cooldowns ahora arma un temporizador real en la app de Reloj del sistema (`ACTION_SET_TIMER`), así que aparece en Reloj → Temporizador y suena solo; los dispositivos sin app de reloj conservan el fallback de alarma exacta más notificación ([#59](https://github.com/mariob88/torn-efficient/pull/59))
- **Licencia** — el proyecto pasa a GPL-3.0-or-later, con la licencia y el texto de open source documentados ([#58](https://github.com/mariob88/torn-efficient/pull/58))
- **CI** — el guard de push ahora solo inspecciona los commits de primer padre, así que los back-merges de release ya no lo disparan ([#56](https://github.com/mariob88/torn-efficient/pull/56))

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

> Nota: el conjunto de funciones v0 anterior se desarrolló en `develop` después de esta etiqueta; se publicó en [v0.2.0](#v020--2026-12-11).

---

**Relacionado**
- [Desarrollo → Flujo de releases](/torn-efficient/es/development/release-flow/)
- [Proyecto → Hoja de ruta y alcance](/torn-efficient/es/project/roadmap/)
