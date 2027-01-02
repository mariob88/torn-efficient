---
title: 'Datos y almacenamiento'
description: 'La base de datos Room (v9), sus tablas y migraciones, las claves de prefs planos, el almacén seguro de la clave, la caché de imágenes de avatar y la exclusión de copia de seguridad.'
sidebar:
  label: 'Datos y almacenamiento'
  order: 2
---

Todo el estado local vive en tres sitios: una base de datos Room (`torn.db`), un par de archivos de SharedPreferences planos para banderas no secretas, y un archivo EncryptedSharedPreferences para la clave API. No hay segunda capa de caché *de datos* — la fila de Room *es* lo que la interfaz renderiza (ver [Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/)). Las imágenes de avatar son la única adición: una caché de imágenes codificadas propiedad de Coil (ver [Caché de imágenes de avatar](#caché-de-imágenes-de-avatar)).

## La base de datos Room (`core/data/db/TornDatabase.kt`)

Versión **9**, `exportSchema = true`, diez tablas:

| Tabla | Entidad / DAO | Contenido |
|-------|--------------|----------|
| `status` | `StatusEntity` / `StatusDao` | Una fila singleton con toda la instantánea de estado — identidad (incluida la URL del avatar), barras, trabajo, dinero, saldo de puntos, estadísticas de trabajo, porcentaje de adicción a drogas (anulable; null = sin icono de cerebro), tiempos de espera, educación, estadísticas de combate, crimen organizado, facción, guerra, banco, HOF. Ancha a propósito: una fila, una lectura, renderizado al instante. |
| `events` | `EventEntity` / `EventDao` | El feed de eventos, deduplicado por el id de cadena estable de v2; los deltas por cursor hacen upsert en ella. |
| `chain_targets` | `ChainTargetEntity` / parte de `ChainDao` | Objetivos de cadena. Los campos locales (nombre, notas, posición, activo) son puramente locales; el watcher añade columnas anulables de enriquecimiento (`playerId`, `level`, `factionId`, `state`, `statusDescription`, `statusDetails`, `statusUntil`, `lastActionStatus`, `lastActionAt`, `origin`, `originRef`, `lastCheckedAt`) para que las filas vinculadas puedan mostrar estado en curso. |
| `chain_state` | `ChainStateEntity` / parte de `ChainDao` | La posición actual en una cadena, avanzada localmente, más las columnas de instantánea del chain watcher (`factionId`, `chainId`, `current`, `max`, `timeout`, `modifier`, `cooldown`, `start`, `end`, `fetchedAtElapsed`, `lastChainId`, `lastDroppedChainId`) — la instantánea más reciente de la cadena según la API y el estado desde el que la máquina de alertas se reanuda tras un reinicio. |
| `stocks` | `StockEntity` / `StockDao` | La lista de acciones cacheada / última instantánea por acción (precio, capitalización, acciones, inversores, metadatos de bonos, URLs de logotipos) — la vista Market la renderiza cache-first. |
| `user_stocks` | `UserStockEntity` / parte de `StockDao` | Tus posiciones (`/user/stocks`; necesita una clave Limited). |
| `stock_transactions` | `StockTransactionEntity` / parte de `StockDao` | Transacciones de compra, con clave `(stockId, transactionId)` — la fuente del coste medio ponderado de la vista Portfolio. |
| `stock_chart_cache` | `StockChartCacheEntity` / parte de `StockDao` | Historial de gráfica + rendimiento por `(stockId, range)`, para que las filas puedan mostrar variación % / sparklines y la pantalla de detalle se reabra al instante. |
| `stock_watchlist` | `StockWatchlistEntity` / parte de `StockDao` | Acciones marcadas puramente locales. |
| `stock_alerts` | `PriceAlertEntity` / parte de `StockDao` | Avisos de precio locales (dirección, umbral, activado, último estado cruzado) evaluados por el evaluador solo por transición. |

La ventana de guerra de facción **no** se persiste a propósito: sus datos viven en memoria mientras la ventana está abierta y se vuelven a obtener al reabrirla (cambia cada pocos segundos; cachearla solo mostraría puntuaciones caducadas).

### Migraciones — aditivas, con un respaldo destructivo

Objetos `Migration` explícitos cubren v1→v2→v3→v4→v5→v6→v7→v8→v9 (v5 añade las columnas anulables del chain watcher a `chain_targets` / `chain_state`; v6 añade `status.profileImageUrl`; v7 añade la `status.addictionPercent` anulable; v8 añade `status.points`; v9 añade las seis tablas de solo lectura del mercado de acciones; todas las demás migraciones son columnas aditivas en `status`; eventos sin cambios desde v1), así que las actualizaciones normales preservan la caché. Por encima de eso, el builder usa `.fallbackToDestructiveMigration()` **incondicionalmente** — si alguna vez un salto de versión carece de migración explícita, Room borra y recrea las tablas en lugar de fallar al arrancar.

> ⚠️ **Una actualización de la app puede borrar los datos cacheados.** Es un compromiso conocido y aceptado en v0: la caché es desechable (se vuelve a obtener de la API), así que una evolución de esquema barata y sin caídas gana sobre preservarla. Ver [ADR-005 · Migraciones destructivas de Room](/torn-efficient/es/project/decisions/adr-005-destructive-room-migrations/).

### Columnas complejas

`StatusEntity` guarda valores estructurados (trabajo, tiempos de espera, estadísticas de combate, información de guerra) como cadenas JSON; los mapeadores en `core/data/mapper/Mappers.kt` los decodifican a tipos de dominio y **degradan valores corruptos o desconocidos a vacío** en lugar de lanzar — otra aplicación de la [decodificación tolerante](/torn-efficient/es/architecture/invariants/).

## Caché de imágenes de avatar

Las imágenes de perfil **no** se guardan en Room — solo se guarda su URL pública (`status.profileImageUrl`). Los bytes viven en la caché de imágenes codificadas de Coil bajo `cacheDir/avatar_cache`, con un tope de **50 MB**, más una caché en memoria dimensionada al 10 % de la memoria disponible. El CDN de Torn envía `Cache-Control: public, max-age=2678400, immutable`, que la `CacheControlCacheStrategy` de Coil respeta; como las URLs están direccionadas por contenido (un UUID nuevo cuando un jugador cambia su foto), una entrada cacheada es válida mientras exista. Quitar la clave borra esta caché junto con las filas de Room; en otro caso las entradas se desalojan por LRU al alcanzar el tope de 50 MB. Ver [ADR-008 · CDN de imágenes de Torn](/torn-efficient/es/project/decisions/adr-008-torn-image-cdn/).

## Preferencias planas (`core/data/prefs/SettingsRepository.kt`)

| Archivo | Claves | Propósito |
|------|------|---------|
| `torn_settings` | `key_valid` (Boolean), `key_validated_at` (Long) | Último resultado de validación de clave. Ausente = "nunca comprobado". Guardar una clave nueva *elimina* ambas para que un guardado sin conexión no se confunda con "rechazada por Torn" tras un reinicio. |
| `torn_settings` | `stock_alert_permission_asked` (Boolean) | Puerta de un solo uso para la petición de `POST_NOTIFICATIONS` en Android 13+ al crear el primer aviso de precio de acciones; la petición se hace una vez, no en cada guardado. |
| `torn_settings` | `chain_watch_faction_id` (Long), `chain_watch_interval_ms` (Long), `chain_watch_alert_fired` (bitmask Int), `chain_watch_last_chain_id` (Long) | Ajustes del chain watcher: qué facción vigilar (0 = mi facción), el intervalo de polling, el bitmask de umbrales disparados y el último id de cadena — para que un reinicio a mitad de cadena reanude la máquina de alertas sin doble alerta. Borrado por `clearKey()` (SEC-11). |
| `torn_settings` | `ffscouter_enabled` (Boolean, por defecto `false`), `ffscouter_checked_at` (Long, epoch ms; 0 = nunca) | Opt-in explícito para las estimaciones de estadísticas de combate de terceros ([ADR-009](/torn-efficient/es/project/decisions/adr-009-third-party-estimates/)); se lee en cada llamada, así que cambiarlo surte efecto de inmediato. `ffscouter_checked_at` marca la última comprobación de clave exitosa tras la línea de estado de la pestaña Cuenta. Ambas se borran por `clearKey()` (SEC-11). **Quitar clave** explícitamente borra la entrada segura de FFScouter, elimina `ffscouter_checked_at` y descarta las estimaciones cacheadas, dejando intactos `ffscouter_enabled` y la clave/datos de Torn. |
| `torn_notif` | `energy_full`, `nerve_full`, `travel_last` | Último estado visto de notificaciones, para que las notificaciones locales disparen en **transiciones** (barra que se llena, viaje que empieza), no en cada refresco. |
| `torn_timers` | `armed_labels` | Etiquetas de los temporizadores armados con doble toque (temporizadores de la app de reloj y respaldos de alarma exacta) para que quitar la clave pueda descartarlos en la medida de lo posible (ver [Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)). |

## Almacén seguro de la clave (`core/data/prefs/SecureKeyStore.kt`)

Las claves API viven en `EncryptedSharedPreferences` (archivo `torn_secure_prefs`; entradas `torn_api_key` y `ffscouter_api_key`), cifradas con una clave maestra de Android Keystore (esquema `AES256_GCM`; claves `AES256_SIV`, valores `AES256_GCM`). Nunca se escriben en prefs planos, nunca se registran en logs y nunca aparecen en el código. Las dos entradas son independientes: la clave de FFScouter es una **credencial distinta** registrada en ffscouter.com (modelo de dos claves, [ADR-009](/torn-efficient/es/project/decisions/adr-009-third-party-estimates/)); quitar la clave de Torn borra el archivo completo, eliminando ambas.

La creación es **autocurativa**: un archivo respaldado por Keystore puede volverse ilegible tras una actualización del sistema o la restauración de una copia de seguridad (el texto cifrado sobrevive, la clave maestra no). En ese caso el almacén elimina el archivo obsoleto *y* la entrada de Keystore juntos, y reintenta; si el propio Keystore es inutilizable, la app igual arranca y conserva la clave **en memoria solo para la sesión** (`isAvailable` reporta `false`, así que la interfaz puede advertir que la clave no sobrevivirá a un reinicio).

## Exclusión de copia de seguridad

Tanto `res/xml/backup_rules.xml` (legacy) como `res/xml/data_extraction_rules.xml` (Android 12+) excluyen `sharedpref path="torn_secure_prefs.xml"` — un bloque cifrado restaurado en otro dispositivo sería inútil (su clave maestra no viaja), así que simplemente no se hace copia de seguridad.

## Borrarlo todo (`LocalDataPurger.kt`)

Eliminar la clave API desencadena una limpieza local completa: las tablas de Room, los archivos de prefs planos, las estimaciones en memoria de FFScouter y cualquier trabajo programado se limpian en una sola llamada, para que no quede rastro de los datos del jugador anterior en el dispositivo (SEC-11).

## Cachés en memoria (nada persistido)

Dos cachés viven solo durante la vida del proceso y **no** están en Room a propósito, así que no añaden datos en reposo ni migración:

| Caché | Archivo | TTL | Por qué no se persiste |
|-------|---------|-----|----------------------|
| Detalle de guerra de facción + exploraciones de jugadores | `core/data/repo/FactionWarRepository.kt` | 5 min (exploraciones) | Solo existe mientras la ventana de guerra está abierta. |
| Estimaciones de estadísticas de combate de FFScouter | `core/data/repo/FfScouterRepository.kt` | **4 h** | Dato de terceros (ADR-009); las estimaciones se mueven a escala de días. Quitar la clave la limpia a través de `LocalDataPurger`. |

---

**Relacionado**
- [Referencia → Endpoints de Torn usados](/torn-efficient/es/reference/endpoints/)
- [Arquitectura → Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/)
- [ADR-005 · Migraciones destructivas de Room](/torn-efficient/es/project/decisions/adr-005-destructive-room-migrations/)
- [ADR-008 · CDN de imágenes de Torn](/torn-efficient/es/project/decisions/adr-008-torn-image-cdn/)