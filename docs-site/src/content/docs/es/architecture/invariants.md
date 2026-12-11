---
title: 'Invariantes'
description: 'Los invariantes arquitectónicos que se mantienen durante toda la vida del proyecto, cada uno enlazado a la decisión que lo justifica.'
sidebar:
  label: 'Invariantes'
  order: 6
---

Un invariante es una restricción sobre la que la arquitectura se apoya permanentemente. Romperlo no es un refactor — requiere una nueva decisión que supere a la anterior. Cada invariante de abajo enlaza al ADR (bajo [Proyecto → Decisiones](/torn-efficient/es/project/decisions/)) que lo ratificó, para que el *porqué* esté siempre a un clic de distancia.

## Núcleo nativo — sin WebView en la ruta crítica

Cada pantalla es Compose nativo renderizado desde datos locales; no hay ningún WebView en v0. Esto es lo que hace que el primer pintado sea instantáneo y mantiene la memoria del proceso de render fuera del presupuesto.
→ [ADR-002 · Núcleo nativo frente a WebView](/torn-efficient/es/project/decisions/adr-002-native-core-over-webview/) (y ADR-001, que ratificó Compose como toolkit).

## La API de solo lectura como premisa — la app enlaza, nunca actúa

La app asume que la API de Torn es de solo lectura: lee el estado y puede enlazar al usuario a una página de Torn, pero **no realiza ninguna acción dentro del juego**. Verificado contra OpenAPI 6.23.0 (249 rutas, 0 operaciones de escritura). Cualquier feature de acciones futura deberá primero re-verificar esta premisa y registrar una decisión.
→ [ADR-007 · Premisa de API de solo lectura](/torn-efficient/es/project/decisions/adr-007-read-only-api-premise/)

## Sin backend propio

La app solo habla con Torn (y, como máximo, con APIs públicas conocidas de datos del juego). No hay servidor, no hay funciones en la nube, no hay ningún servicio de terceros entre el usuario y el juego.
→ Justificado por [ADR-001 · Alcance de v0](/torn-efficient/es/project/decisions/adr-001-scope-ui-toolkit/) y la regla de rendimiento #8 ([Reglas de rendimiento](/torn-efficient/es/architecture/performance-rules/)).

## Un único almacén Room, con migraciones destructivas

Hay una única base de datos local (`TornDatabase`, v4) — no hay segunda capa de caché. Los cambios de esquema en v0 usan `fallbackToDestructiveMigration()`: ante un aumento de versión sin migrar, las tablas se eliminan y recrean en lugar de migrarse fila a fila. Los datos en caché son descartables (se vuelven a obtener), así que esto cambia una posible limpieza de la caché por una evolución de esquema barata y libre de crashes.
→ [ADR-005 · Migraciones destructivas de Room](/torn-efficient/es/project/decisions/adr-005-destructive-room-migrations/)

## Inyección de dependencias manual en v0

Los servicios se cablean a mano en `ServiceContainer`, no mediante un framework de DI. El grafo de objetos es lo bastante pequeño como para leerse de una sentada; la generación de código y las dependencias de un framework aún no están justificadas.
→ [ADR-003 · Inyección de dependencias manual](/torn-efficient/es/project/decisions/adr-003-manual-di/)

## Cadencia de refresco fija — sin bucles de polling a intervalo fijo

El refresco en segundo plano es una única red de seguridad de WorkManager cada 15 minutos más refrescos guiados por eventos (pull del usuario, apertura de pantalla, plazo límite). No hay bucles de polling constantes; la única excepción (el poll de guerra con ámbito de ventana) es adaptativo y documentado.
→ [ADR-004 · Cadencia de refresco fija](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/)

## Decodificación tolerante

Los modelos de la API toleran campos desconocidos y ponen por defecto los ausentes (`core/api/TornJson.kt`), de modo que un cambio silencioso en el lado de Torn degrada con gracia en lugar de crashear una decodificación. Combinado con cadenas de error seguras centralizadas (`ErrorMessages.kt`), la app nunca filtra detalle interno a la UI.
→ Deriva de la premisa de solo lectura ([ADR-007](/torn-efficient/es/project/decisions/adr-007-read-only-api-premise/)) y la regla de rendimiento #6.

## Conjunto de features cerrado

La lista de features de v0 está fijada por decisión del propietario (estado rápido, guerra de facción, eventos y foros, cadena, objetivos de encadenado, vista rápida de hospital/cárcel). Las nuevas features solo se añaden mediante una decisión explícita del propietario registrada en la página [Hoja de ruta y alcance](/torn-efficient/es/project/roadmap/).
→ [ADR-001 · Alcance de v0 y Jetpack Compose](/torn-efficient/es/project/decisions/adr-001-scope-ui-toolkit/)

## Ningún PR fusionado sin revisión del propietario

Un invariante de gobernanza: cada cambio se admite únicamente a través de una pull request revisada, y no hay fusión sin el consentimiento explícito del propietario.
→ [ADR-006 · Ningún PR fusionado sin revisión del propietario](/torn-efficient/es/project/decisions/adr-006-owner-review-required/)

---

**Relacionado**
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)
- [Arquitectura → Reglas de rendimiento](/torn-efficient/es/architecture/performance-rules/)
- [Proyecto → Decisiones (ADR)](/torn-efficient/es/project/decisions/)
