---
title: 'Reglas del juego'
description: 'Las constantes de reglas del juego y las funciones auxiliares puras que usa la app — máximos de respaldo de barras, estimaciones de regeneración, clasificación de detención y matemáticas de la guerra de facción.'
sidebar:
  label: 'Reglas del juego'
  order: 5
enUpdated: '2026-12-17'
---

import TranslationNotice from '../../../../components/TranslationNotice.astro';

<TranslationNotice enUpdated="2026-12-17" />

Todo lo que hay en `core/model/` es **independiente de Android** (sin importaciones de Android ni Compose), así que cada regla aquí se ejecuta en pruebas unitarias JVM puras. Lo primero que hay que entender: la app **no** implementa la lógica del juego de Torn — la API reporta los valores autoritativos, y el código de abajo solo rellena huecos y formatea resultados.

## Máximos de barras y regeneración (`GameRules.kt`) — solo respaldos

> ⚠️ **La API es la fuente de verdad.** Los máximos reales de las barras dependen del nivel, del estado de donante, de propiedades y de modificadores por barra; Torn los reporta en `bars.*.maximum` con la regeneración en `interval/increment`. Las constantes de abajo se usan **solo cuando la API omite una barra**, para que la interfaz tenga algo que renderizar (las cuentas atrás calculadas localmente = cero gasto extra de API).

| Constante / función | Valor | Significado |
|---------------------|-------|---------|
| `MAX_HEALTH` | 100 | Salud máxima de respaldo. |
| `MAX_HAPPY` | 100 | Felicidad máxima de respaldo. |
| `BASE_MAX_NERVE` | 10 | Nervio máximo de respaldo. |
| `ENERGY_REGEN_SECONDS` | 300 | Segundos por punto de energía de respaldo (5 min). |
| `NERVE_REGEN_SECONDS` | 1800 | Segundos por punto de nervio de respaldo (30 min). |
| `maxEnergy(level)` | `level.coerceAtLeast(1)` | Energía máxima de respaldo — sigue aproximadamente el nivel. |
| `maxNerve(level)` | 10 | Nervio máximo de respaldo (independiente del nivel). |

**Ejemplo.** Un jugador de nivel 5 cuya respuesta de la API omite la barra de energía renderiza un medidor con máximo 5 y una cuenta atrás de regeneración de 5 minutos por punto; si la API *sí* reporta `bars.energy.maximum = 6` (p. ej. de una propiedad), ese valor gana. El equilibrio de Torn cambia — estos números están aislados en un solo objeto para que el ajuste sea un cambio de una línea.

## Hospital y cárcel (`Detention.kt`)

La cadena de estado de Torn es de formato libre ("Hospitalized by X", "Jailed", "Busted", "OK"), así que la app la clasifica por palabra clave:

- contiene `hospital` → **HOSPITAL**
- contiene `jail`, `jailed` o `busted` → **JAIL**
- en otro caso → ninguno.

Esto alimenta la insignia de vista rápida de la pantalla de estado. **No hay cálculo de duración en el repositorio**: los tiempos de salida vienen de las marcas de tiempo de la API y se cuentan atrás localmente con el temporizador que arma el usuario (un temporizador de la app de reloj, o un respaldo de alarma exacta) ([Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)).

## Guerra de facción (`WarRules.kt`)

Funciones auxiliares puras para la ventana de guerra, sin tipos de Android:

- **Clasificación de miembros** — `statusKind()` mapea el estado de un miembro a `ONLINE / IDLE / OFFLINE / HOSPITAL / JAIL / TRAVELING / OTHER`. Hospital/cárcel/viaje y los estados sin facción (awoken/dormant/fallen) tienen prioridad sobre el estado de la última acción.
- **Orden de visualización** — `warSorted()`: primero los miembros Okay (en línea → inactivo → fuera de línea), luego hospital (primero el de salida más próxima), viaje, cárcel, otros; los empates se rompen por nivel (desc) y luego por nombre.
- **Progreso de puntuación** — `scoreFraction(score, target)` = `score / target` acotado a 0…1; 0 cuando la meta falta o es ≤ 0. Esto maneja la barra de puntuación de guerra y el intervalo de sondeo adaptativo (30 s una vez que un lado alcanza ≥90% de su meta).
- **Recuento en línea** — `onlineCount()` cuenta los miembros Okay cuya última acción está en línea.

## Viaje

La API reporta el viaje como marcas de tiempo de inicio/llegada; la app deriva la cuenta atrás localmente y arma un temporizador para la llegada (temporizador de la app de reloj, o respaldo de alarma exacta) — sin sondeo, sin fórmulas de tiempo de viaje en el repositorio (ver [Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)).

---

**Relacionado**
- [Referencia → Interfaz y tema](/torn-efficient/es/reference/ui-theme/)
- [Referencia → Endpoints de Torn usados](/torn-efficient/es/reference/endpoints/)
- [Desarrollo → Pruebas](/torn-efficient/es/development/testing/)
