---
title: 'Convenciones'
description: 'Las reglas de trabajo del código de este repo: solo Kotlin, sin nuevas dependencias sin motivo, pantallas pequeñas, estado repartido.'
sidebar:
  label: 'Convenciones'
  order: 4
---

Estas son las reglas permanentes de AGENTS.md §4 más los hábitos estructurales que sigue el código. Existen para mantener la app **fluida y ligera** — un v0 que siga siendo fácil de revisar en una sola sesión.

## Reglas estrictas (AGENTS.md)

- **Solo Kotlin** para código nuevo. Nada de Java.
- **Sin nuevas dependencias, plugins o frameworks** sin una justificación clara declarada en la descripción de la PR. La lista de dependencias es corta a propósito — ver [Entorno local](/torn-efficient/es/development/local-setup/) para el catálogo actual.
- `minSdk = 24`, `targetSdk = 35`, `compileSdk = 37.2`. No subir las versiones del SDK ni de la toolchain sin una decisión explícita registrada en la PR.
- **Sin secretos, tokens o keystores** en el repo.

## Hábitos estructurales

- **Pantallas pequeñas, estado repartido.** Un composable de pantalla debe caber en una pantalla de código; su estado vive en una data class `UiState` que mantiene el ViewModel, no disperso por el composable. Si una pantalla crece, se divide en sub-composables antes de que siga creciendo.
- **Un módulo, DI manual.** No hay Hilt/Koin — los servicios se cablean a mano en `core/di/ServiceContainer.kt`. Añadir un servicio significa editar ese único archivo (ver [Arquitectura → Inyección de dependencias](/torn-efficient/es/architecture/di/)).
- **Sin grafo de Navigation-Compose.** El cambio de pestañas es un enum `Tab` más un `when (selectedTab)` en `ui/AppRoot.kt`. Mantenerlo así salvo que una decisión registre lo contrario.
- **Lecturas offline-first.** Las pantallas se renderizan desde Room; la red solo rellena. Ver [Arquitectura → Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/).
- **Decodificación tolerante.** Los modelos de la API ponen valor por defecto en cada campo, para que un cambio silencioso de Torn nunca haga fallar una decodificación (`core/api/TornJson.kt`).

## Reglas de rendimiento

Las diez reglas innegociables de `docs/performance-pitfalls.md` son vinculantes para cada feature — ver [Arquitectura → Reglas de rendimiento](/torn-efficient/es/architecture/performance-rules/) para la lista completa con el antipatrón que cada una previene.

---

**Relacionado**
- [Desarrollo → Pruebas](/torn-efficient/es/development/testing/)
- [Contribuir → Checklist de PR](/torn-efficient/es/contributing/pr-checklist/)
- [Arquitectura → Invariantes](/torn-efficient/es/architecture/invariants/)
