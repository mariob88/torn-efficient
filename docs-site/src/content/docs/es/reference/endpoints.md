---
title: 'Endpoints de Torn usados'
description: 'Cada endpoint de la API de Torn que llama la app, con su propósito, clase de prioridad y dónde termina los datos.'
sidebar:
  label: 'Endpoints de Torn usados'
  order: 1
---

La app modela solo el puñado de endpoints que realmente usa (regla de rendimiento #6) — DTOs escritos a mano en `core/api/model/`, sin mega-modelo generado. Cada llamada pasa por el [regulador de tasa](/torn-efficient/es/reference/api-client/) con una clase de prioridad y una clave de coalescing explícitas, y cada petición lleva `comment=torn-efficient` como identificador de uso de la API.

## Endpoints del juego (`TornApiV2.kt`)

| Ruta | Propósito | Prioridad | Clave de coalescing | Dónde termina los datos |
|------|---------|----------|----------------|---------------|
| `user?selections=basic,bars,travel,job,money,jobpoints,workstats,cooldowns,education,battlestats,organizedcrimes,faction,hof` | La instantánea combinada de estado — cada selección que la pantalla de estado renderiza, en una sola llamada. | `USER` | `status` | Tabla `status` de Room (fila singleton) |
| `faction?id=&selections=rankedwars,members,chain,basic` | Paquete de guerra de facción fusionado para la propia facción del jugador. Si el formato fusionado alguna vez falla al parsearse, se cae a las llamadas por selección de abajo (con alcance de sesión, registrado una vez). | `COOLDOWN` (propio) / `BACKGROUND` (enemigo) | `faction:own:<id>` / `faction:enemy:<id>` | Solo en memoria, mientras la ventana de guerra está abierta — **no se persiste** |
| `faction/{id}/{basic,members,chain,rankedwars}` | Respaldo por selección para el paquete de arriba. | `BACKGROUND` | `faction:<id>:<selection>` | Igual que arriba |
| `faction?selections=rankedwars` | La próxima guerra clasificatoria de la facción del jugador (llamada de enriquecimiento separada tras la instantánea): filtra las guerras terminadas (`end == 0`) y elige la de inicio más temprano. De mejor esfuerzo — si falla, el refresco de estado sigue teniendo éxito sin la tarjeta de guerra. | `COOLDOWN` | `rankedwar:<id>` | Tabla `status` de Room (campos de guerra de la fila singleton) |
| `user/{id}/profile` | Perfil de exploración del jugador (nivel, estadísticas, ubicación) — usado para buscar jugadores por id. | `USER` | `profile:<id>` | No se cachea — transitorio |
| `torn/education` | Nombres de cursos de educación (mapa id → nombre), obtenido una vez por sesión y memoizado en memoria. | `BACKGROUND` | `education:courses` | Solo memo en memoria |
| `user/newevents?selections=events&striptags=true` | Recuento de eventos no vistos para el punto rojo de la pestaña Social y el contador en línea. | `USER` | `newevents` | No se cachea — transitorio |
| `user?selections=events&limit=&from=&striptags=true` | Feed de eventos con deltas basadas en cursor (`from` = última marca de tiempo vista) y deduplicación por upsert. | `USER` | `events:<from>:<limit>` | Tabla `events` de Room |
| `user?selections=basic` | Validación de clave — una llamada mínima que tiene éxito si y solo si la clave es válida. | `USER` | `validate` | Bandera de validez en prefs planos (`key_valid`) |
| `faction/{id}/chain` | Instantánea actual de la cadena para el vigilante de cadenas. Cuando no hay ninguna cadena activa, Torn sigue respondiendo con un marcador en reposo (`max:10`, `timeout:0`, `end:<request time>`) — `end` **no** es señal de fin. | `COOLDOWN` | `chain:<id>` | No se cachea — transitorio |
| `user/list?cat=Targets\|Enemies` | Las listas de objetivos/enemigos de Torn del jugador — origen de importación para la lista de cadenas. Requiere una clave **Limited**. | `USER` | `userlist:<cat>` | No se cachea — transitorio |
| `faction/{id}/members` | Todos los miembros de la facción con sus estados — origen de importación para la lista de cadenas. | `USER` | `factionmembers:<id>` | No se cachea — transitorio |
| `faction/search?name=` | Búsqueda de facciones por nombre (ayudante de importación). | `USER` | `factionsearch:<name>` | No se cachea — transitorio |
| `user/search?name=&filters=` | Búsqueda avanzada de jugadores. Tope duro de 25 filas por llamada y límite de 20 búsquedas/min por jugador; las filas de búsqueda no llevan objeto de estado — enrquézcalas con `user/{id}/basic`. | `USER` | `usersearch:<filters>:<name>` | No se cachea — transitorio |
| `user/{id}/basic` | Bloque de estado de un solo jugador (enum `status.state`) — la única forma de obtener el estado de un jugador cualquiera. | `USER` | `userbasic:<id>` | No se cachea — transitorio |
| `torn/stocks` | Cada acción de Torn con sus metadatos de mercado (precio, capitalización, acciones, inversores) e información de bonos, más las URLs del logotipo SVG del host de imágenes de Torn. | `USER` | `stocks:all` | Tabla `stocks` de Room |
| `torn/{id}/stocks?cat=<range>` | Una acción con su historial de gráfica para el rango seleccionado (`hour` / `day` / `week` / `month` / `year` / `full`) y sus metadatos de mercado actuales. | `USER` | `stock:<id>:<range>` | Tablas `stocks` + `stock_chart_cache` de Room |
| `user/stocks` | Tus posiciones y transacciones de compra — la base de coste de la vista Portfolio. Necesita una clave **Limited**. | `USER` | `stocks:user` | Tablas `user_stocks` + `stock_transactions` de Room |

## Endpoints del foro (`ForumApiV2.kt`)

| Ruta | Propósito | Dónde termina los datos |
|------|---------|---------------|
| `forum/categories` | Categorías de foro de nivel superior. | No se cachea (caché pospuesta) |
| `forum/threads?limit=&to=` | Hilos más recientes de todo el foro, paginados por cursor (`to` = último tiempo visto). | No se cachea |
| `forum/{categoryIds}/threads?limit=&to=` | Hilos en una o más categorías (ids separados por comas), paginados por cursor. | No se cachea |
| `forum/{id}/thread?stripTags=` | Un hilo único con su primera publicación y encuesta. | No se cachea — el lector pagina bajo demanda |
| `forum/posts?id=&offset=&limit=` | Publicaciones de un hilo, paginadas por offset/límite (límite ≤ 20). | No se cachea |
| `forum?selections=thread,posts&id=&offset=&limit=` | Lote: hilo + primera página de publicaciones en una llamada (usado para abrir un hilo sin dos idas y vueltas). | No se cachea |
| `user?selections=forumsubscribedthreads` | Hilos suscritos del jugador. | No se cachea |
| `user?selections=forumfeed&limit=` | Feed de actividad del foro (menciones, respuestas, publicaciones de amigos). | No se cachea |
| `user?selections=forumthreads&limit=` | Hilos en los que el jugador ha publicado. | No se cachea |
| `user?selections=forumposts&limit=&to=` | Publicaciones hechas por el jugador, paginadas por cursor. | No se cachea |

El foro es solo lectura y completamente paginado: nada se guarda localmente, así que las listas se reconstruyen desde la API cada vez que se abren. Esto mantiene pequeña la superficie de caché (y el radio de acción de las migraciones destructivas).

## Lo que *no* se llama a propósito

- No existen endpoints de escritura en la app — la [premisa de API solo lectura](/torn-efficient/es/project/decisions/adr-007-read-only-api-premise/) significa que el cliente solo emite lecturas con forma de `GET` (la clave API v2 va en la cadena de consulta; no hay POSTs).
- No hay sondeo de endpoints que no cambian con una cuenta atrás — los plazos de viaje, energía y nervio vienen de las propias marcas de tiempo de la API y se cuentan atrás localmente con el temporizador que arma el usuario (un temporizador de la app de reloj, o un respaldo de alarma exacta) ([Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)).

## Archivos de modelo

Los DTOs viven junto al cliente en `core/api/model/` (`Models.kt`, `ForumModels.kt`) con mapeadores puros DTO→dominio en `model/WarMappers.kt` y `core/data/mapper/Mappers.kt`. Ver el [mapa del código](/torn-efficient/es/reference/code-map/) para la lista completa de archivos.

---

**Relacionado**
- [Referencia → Cliente API y regulador](/torn-efficient/es/reference/api-client/)
- [Referencia → Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)
- [Arquitectura → Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/)
