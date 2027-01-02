---
title: 'Mapa de módulos'
description: 'Mapa archivo por archivo del árbol de fuentes Kotlin con un propósito de una línea para cada paquete y archivo.'
sidebar:
  label: 'Mapa de módulos'
  order: 2
---

La app es un único módulo Gradle (`app/`) con todo el Kotlin bajo `app/src/main/kotlin/com/torn/efficient/`. El layout es por responsabilidad, no por feature: la infraestructura compartida vive en `core/*`, la lógica de cada pantalla en `feature/*`, y el shell más la UI compartida en `ui/*`.

> Una versión generada por máquina y siempre actualizada de este mapa (paquete + declaraciones de nivel superior por archivo) se mantiene en [Mapa de código](/torn-efficient/es/reference/code-map/) — refrescala con `npm run gen:code-map`. Esta página explica *por qué* existe cada paquete; el mapa de código lista *qué contiene*.

## Entrada y shell

| Archivo | Propósito |
|------|---------|
| `MainActivity.kt` | Actividad delgada; aloja el tema y `AppRoot`. Sin lógica. |
| `TornApp.kt` | Composable raíz: aplica el tema, construye el `ServiceContainer`, lanza `AppRoot`. |
| `ui/AppRoot.kt` | El shell — un enum `Tab` (STATUS / SOCIAL / CHAIN / MARKET / ACCOUNT), un `Scaffold` con barra superior + `NavigationBar` inferior, y un simple `when(selectedTab)` para cambiar de pantalla. Sin librería de navegación. También aloja el `MarketIcon` en línea y la navegación pendiente a un aviso de acciones. |
| `ui/AppTarget.kt` | Destinos internos de enlace profundo (detalle de acción), Kotlin puro con parseo total de `fromKey`. |

## `core/api` — la capa de red

| Archivo | Propósito |
|------|---------|
| `TornApi.kt` | La única interfaz de superficie API usada por los repositorios. |
| `TornApiV2.kt` | Implementación de los endpoints del juego (estado, guerra, perfil, educación, eventos, acciones, validación de clave). |
| `TornHttp.kt` | Fábrica reforzada de cliente Ktor — User-Agent, timeouts, `expectSuccess = false`. |
| `TornRequester.kt` | Ruta de petición compartida: cabecera de autenticación, transporte, detección/análisis de errores. Mapea HTTP 429 → `RateLimitException`. |
| `TornUrl.kt` | Construcción centralizada de URLs + `redact()` para que la clave API nunca filtre a logs o excepciones. |
| `TornJson.kt` | Configuración tolerante de kotlinx.serialization (se toleran campos desconocidos). |
| `RateGovernor.kt` | Cola de prioridades + coalescencia de peticiones en vuelo + regulación por token-bucket (~30 llamadas/min). |
| `ApiException.kt` | Jerarquía sellada de errores (`InvalidKeyException`, `RateLimitException`, …). |
| `TornApiErrors.kt` | Mapea los códigos de error del cuerpo API a las excepciones selladas. |
| `ErrorMessages.kt` | Cadenas de error de UI centralizadas y seguras — sin filtrado de detalle interno. |
| `ForumApi.kt` / `ForumApiV2.kt` | Interfaz de la API de foros + mapeador HTTP→DTO (categorías, hilos, publicaciones, feed). |
| `model/Models.kt`, `model/ForumModels.kt` | DTOs de la API. |
| `model/WarMappers.kt` | Mapeo puro DTO→dominio para la guerra de facción (pruebas unitarias posibles). |

## `core/data` — persistencia y repositorios

| Archivo | Propósito |
|------|---------|
| `db/TornDatabase.kt` | La base de datos Room (v9) y sus DAOs. Usa `fallbackToDestructiveMigration()`. |
| `db/Entities.kt`, `EventEntity.kt`, `ChainEntities.kt`, `StockEntities.kt` + DAOs | Entidades Room para estado, eventos, cadena y el mercado de acciones de solo lectura (lista, posiciones, transacciones, caché de gráficas, watchlist, avisos). |
| `mapper/Mappers.kt` | Mapeadores entidad ↔ dominio; columnas complejas codificadas en JSON, valores corruptos degradan a vacío. |
| `mapper/StockMappers.kt` | Mapeadores DTO de acciones ↔ entidad/dominio (tolerantes, degradan a valores por defecto seguros). |
| `StockAlertEvaluator.kt` | Lógica pura de transición de avisos de precio (semántica de cruce, rearme, siembra). |
| `PortfolioMath.kt` | Coste medio ponderado y retorno estimado a partir de transacciones de compra. |
| `prefs/SettingsRepository.kt` | Ajustes no secretos (banderas de validez de clave). |
| `prefs/SecureKeyStore.kt` | La clave API en EncryptedSharedPreferences con un respaldo en memoria. |
| `LocalDataPurger.kt` | Borra todos los datos del jugador en caché al eliminar la clave/desconectar. |
| `repo/StatusRepository.kt` | Estado cache-first; una llamada combinada `user` + enriquecimiento a mejor esfuerzo. |
| `repo/EventsRepository.kt` | Deltas de eventos basados en cursor con deduplicación por upsert. |
| `repo/FactionWarRepository.kt` | Solo en memoria mientras la ventana de guerra está abierta (no se persiste). |
| `repo/ChainRepository.kt` | Objetivos/posición de cadena puramente locales. |
| `repo/StockRepository.kt` | Mercado de acciones cache-first: lista, gráficas de detalle, posiciones, watchlist, avisos; TTL por caché; punto de entrada de evaluación de avisos. |
| `repo/ForumRepository.kt` | Delega a la API de foros; la caché queda aplazada. |

## `core/model` — dominio y reglas del juego sin Android

| Archivo | Propósito |
|------|---------|
| `Models.kt`, `Forum.kt`, `WarDetail.kt`, `Stock.kt` | Tipos de dominio (sin imports de Android → pruebas unitarias posibles), incluidos los modelos de acciones (`Stock`, `StockDetail`, `StockRange`, `PriceAlert`, resumen de cartera). |
| `GameRules.kt` | Límites/regeneración de respaldo usados solo cuando la API omite una barra. |
| `WarRules.kt` | Ayudas puras de guerra de facción (ordenación, fracción de puntuación, recuentos en línea). |
| `Detention.kt` | Clasificación por palabras clave de hospital/cárcel desde la cadena de estado. |

## `core/notif` y `core/timer` — trabajo en segundo plano

| Archivo | Propósito |
|------|---------|
| `RefreshScheduler.kt` | WorkManager: red de seguridad periódica cada 15 min + refresco inmediato único. |
| `RefreshWorker.kt` | Sin efecto sin clave; si no, refrescar estado → evaluar notificaciones → refrescar eventos → evaluar avisos de acciones cuando está activado. |
| `NotificationScheduler.kt` | Notificaciones locales solo de transición desde el estado en caché (energía/nervio al máximo, viaje). |
| `StockAlertNotifier.kt` | Publica los avisos de precio de acciones solo por transición en el canal `stock_alerts`, con enlace profundo al detalle de la acción. |
| `NotificationChannels.kt` | Los canales: `status`, `travel`, `chain_watch`, `chain_alerts_v1`, `stock_alerts`. |
| `Notifier.kt` | Constructor compartido de notificaciones con visibilidad privada + texto público de respaldo. |
| `core/timer/TimerService.kt` | Crea temporizadores en la app de reloj del sistema (`AlarmClock.ACTION_SET_TIMER`) para barras/viajes/tiempos de espera pulsados dos veces; recurre a alarmas únicas de `AlarmManager.setAlarmClock` cuando ninguna app de reloj los acepta. |
| `core/timer/TimerReceiver.kt` | BroadcastReceiver solo de respaldo que publica la notificación de alarma exacta. |

## `core/di`

| Archivo | Propósito |
|------|---------|
| `ServiceContainer.kt` | DI manual — construye la BD, prefs, almacén de clave, cliente Ktor, regulador de tasa, repositorios y planificadores en un solo lugar. El único `CoroutineScope` con ámbito de app vive aquí. |

## `feature/*` — un ViewModel + pantalla por feature

| Paquete | Archivos | Propósito |
|---------|-------|---------|
| `feature/status/` | `StatusViewModel.kt`, `StatusScreen.kt`, `FactionWarWindow.kt`, `StatusCards.kt`, `BattleStatsCard.kt`, `FactionWarViewModel.kt` | La pestaña de estado: barras, tarjetas, vista rápida de detención y la ventana flotante de guerra de facción. |
| `feature/events/` | `EventsViewModel.kt`, `EventsScreen.kt`, `EventCard.kt`, `ForumThreadCard.kt`, `ForumThreadReader.kt`, `EventFormatting.kt` | El feed de eventos + lector de hilos de foro paginado. |
| `feature/chaining/` | `ChainViewModel.kt`, `ChainScreen.kt` | Objetivos de cadena locales y posición actual. |
| `feature/session/` | `SessionViewModel.kt`, `SessionScreen.kt` | Añadir/eliminar/validar la clave API. |
| `feature/market/` | `MarketViewModel.kt`, `MarketScreen.kt`, `StockDetailScreen.kt`, `StockChart.kt`, `StockChartGeometry.kt`, `MarketComponents.kt`, `MarketUiState.kt`, `MarketFilters.kt`, `MarketPrefetch.kt`, `MarketFormatting.kt` | La pestaña Market de solo lectura: lista + filtros, precarga progresiva de sparklines (watchlist/precio), detalle con la gráfica de área Canvas personalizada, vista de cartera, formateo. |

## `ui/*` — UI y tema compartidos

| Archivo | Propósito |
|------|---------|
| `theme/Color.kt`, `Theme.kt`, `Type.kt` | La paleta de Torn, tema claro/oscuro (sigue al sistema) y escala tipográfica. |
| `components/EmptyState.kt`, `SectionCard.kt`, `SectionHeader.kt`, `StatBar.kt` | Átomos de UI compartidos; `StatBar` impulsa los medidores animados de estado. |
| `RememberClock.kt` | Reloj de pantalla a 1 Hz, activo solo mientras es visible. |
| `RememberAnimationsEnabled.kt` | Lee la escala de animador del sistema para poder deshabilitar el movimiento. |
| `Formatting.kt` | Ayudas de formato de dinero/números. |

---

**Relacionado**
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)
- [Referencia → Mapa de código](/torn-efficient/es/reference/code-map/)
- [Desarrollo → Convenciones](/torn-efficient/es/development/conventions/)
