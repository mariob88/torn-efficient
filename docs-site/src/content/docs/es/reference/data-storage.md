---
title: 'Datos y almacenamiento'
description: 'La base de datos Room (v4), sus tablas y migraciones, las claves de prefs planos, el almacén seguro de la clave y la exclusión de copia de seguridad.'
sidebar:
  label: 'Datos y almacenamiento'
  order: 2
---

Todo el estado local vive en tres sitios: una base de datos Room (`torn.db`), un par de archivos de SharedPreferences planos para banderas no secretas, y un archivo EncryptedSharedPreferences para la clave API. No hay segunda capa de caché — la fila de Room *es* lo que la interfaz renderiza (ver [Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/)).

## La base de datos Room (`core/data/db/TornDatabase.kt`)

Versión **4**, `exportSchema = true`, cuatro tablas:

| Tabla | Entidad / DAO | Contenido |
|-------|--------------|----------|
| `status` | `StatusEntity` / `StatusDao` | Una fila singleton con toda la instantánea de estado — barras, trabajo, dinero, estadísticas de trabajo, tiempos de espera, educación, estadísticas de combate, crimen organizado, facción, guerra, banco, HOF. Ancha a propósito: una fila, una lectura, renderizado al instante. |
| `events` | `EventEntity` / `EventDao` | El feed de eventos, deduplicado por el id de cadena estable de v2; los deltas por cursor hacen upsert en ella. |
| `chain_targets` | `ChainTargetEntity` / parte de `ChainDao` | Objetivos de cadena definidos por el usuario (puramente locales — nunca se obtienen de la API). |
| `chain_state` | `ChainStateEntity` / parte de `ChainDao` | La posición actual en una cadena, avanzada localmente. |

La ventana de guerra de facción **no** se persiste a propósito: sus datos viven en memoria mientras la ventana está abierta y se vuelven a obtener al reabrirla (cambia cada pocos segundos; cachearla solo mostraría puntuaciones caducadas).

### Migraciones — aditivas, con un respaldo destructivo

Objetos `Migration` explícitos cubren v1→v2→v3→v4 (todas columnas aditivas en `status`; las tablas de eventos y cadena sin cambios desde v1), así que las actualizaciones normales preservan la caché. Por encima de eso, el builder usa `.fallbackToDestructiveMigration()` **incondicionalmente** — si alguna vez un salto de versión carece de migración explícita, Room borra y recrea las tablas en lugar de fallar al arrancar.

> ⚠️ **Una actualización de la app puede borrar los datos cacheados.** Es un compromiso conocido y aceptado en v0: la caché es desechable (se vuelve a obtener de la API), así que una evolución de esquema barata y sin caídas gana sobre preservarla. Ver [ADR-005 · Migraciones destructivas de Room](/torn-efficient/es/project/decisions/adr-005-destructive-room-migrations/).

### Columnas complejas

`StatusEntity` guarda valores estructurados (trabajo, tiempos de espera, estadísticas de combate, información de guerra) como cadenas JSON; los mapeadores en `core/data/mapper/Mappers.kt` los decodifican a tipos de dominio y **degradan valores corruptos o desconocidos a vacío** en lugar de lanzar — otra aplicación de la [decodificación tolerante](/torn-efficient/es/architecture/invariants/).

## Preferencias planas (`core/data/prefs/SettingsRepository.kt`)

| Archivo | Claves | Propósito |
|------|------|---------|
| `torn_settings` | `key_valid` (Boolean), `key_validated_at` (Long) | Último resultado de validación de clave. Ausente = "nunca comprobado". Guardar una clave nueva *elimina* ambas para que un guardado sin conexión no se confunda con "rechazada por Torn" tras un reinicio. |
| `torn_notif` | `energy_full`, `nerve_full`, `travel_last` | Último estado visto de notificaciones, para que las notificaciones locales disparen en **transiciones** (barra que se llena, viaje que empieza), no en cada refresco. |
| `torn_timers` | `armed_labels` | Etiquetas de los temporizadores armados con doble toque (temporizadores de la app de reloj y respaldos de alarma exacta) para que quitar la clave pueda descartarlos en la medida de lo posible (ver [Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)). |

## Almacén seguro de la clave (`core/data/prefs/SecureKeyStore.kt`)

La clave API vive en `EncryptedSharedPreferences` (archivo `torn_secure_prefs`, clave `torn_api_key`), cifrada con una clave maestra de Android Keystore (esquema `AES256_GCM`; claves `AES256_SIV`, valores `AES256_GCM`). Nunca se escribe en prefs planos, nunca se registra en logs y nunca aparece en el código.

La creación es **autocurativa**: un archivo respaldado por Keystore puede volverse ilegible tras una actualización del sistema o la restauración de una copia de seguridad (el texto cifrado sobrevive, la clave maestra no). En ese caso el almacén elimina el archivo obsoleto *y* la entrada de Keystore juntos, y reintenta; si el propio Keystore es inutilizable, la app igual arranca y conserva la clave **en memoria solo para la sesión** (`isAvailable` reporta `false`, así que la interfaz puede advertir que la clave no sobrevivirá a un reinicio).

## Exclusión de copia de seguridad

Tanto `res/xml/backup_rules.xml` (legacy) como `res/xml/data_extraction_rules.xml` (Android 12+) excluyen `sharedpref path="torn_secure_prefs.xml"` — un bloque cifrado restaurado en otro dispositivo sería inútil (su clave maestra no viaja), así que simplemente no se hace copia de seguridad.

## Borrarlo todo (`LocalDataPurger.kt`)

Eliminar la clave API desencadena una limpieza local completa: las tablas de Room, los archivos de prefs planos y cualquier trabajo programado se limpian en una sola llamada, para que no quede rastro de los datos del jugador anterior en el dispositivo (SEC-11).

---

**Relacionado**
- [Referencia → Endpoints de Torn usados](/torn-efficient/es/reference/endpoints/)
- [Arquitectura → Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/)
- [ADR-005 · Migraciones destructivas de Room](/torn-efficient/es/project/decisions/adr-005-destructive-room-migrations/)
