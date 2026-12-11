---
title: 'Interfaz y tema'
description: 'La paleta inspirada en Torn, la escala tipográfica, el comportamiento del modo oscuro, los componentes compartidos y cómo el movimiento respeta los ajustes del sistema.'
sidebar:
  label: 'Interfaz y tema'
  order: 4
---

Toda la interfaz es Jetpack Compose (Material 3) con una paleta de Torn fija y ajustada a mano — **sin color dinámico Material You**, para mantenerse ligera ([ADR-001 · Alcance y kit de interfaz](/torn-efficient/es/project/decisions/adr-001-scope-ui-toolkit/)). El tema está definido en `ui/theme/` y el esqueleto en `ui/AppRoot.kt`.

## Colores (`ui/theme/Color.kt`)

### Esquemas

| Rol | Oscuro | Claro |
|------|------|-------|
| Primario | `0xFFEF5350` (carmesí claro) | `0xFFB00020` (carmesí de Torn) |
| Fondo | `0xFF10100F` | `0xFFF7F3F2` |
| Superficie | `0xFF1B1B1A` | `0xFFFFFFFF` |
| Variante de superficie | `0xFF2A2A28` | `0xFFF0E7E5` |

El modo oscuro está **activado por defecto y sigue al sistema** (`isSystemInDarkTheme()`); la app fue diseñada primero para oscuro.

### Colores de barra de estado (los medidores)

| Token | Color | Usado para |
|-------|-------|----------|
| `EnergyColor` | `0xFFE0A100` (ámbar) | Barra de energía, acento del temporizador |
| `NerveColor` | `0xFF8E44AD` (púrpura) | Barra de nervio |
| `HealthColor` | `0xFF2E7D32` (verde) | Barra de salud |
| `HappyColor` | `0xFFF06292` (rosa) | Barra de felicidad |

### Acentos de tarjetas y categorías

Trabajo `0xFF5C9CE6`, viaje `0xFF4DB6AC`, facción `0xFFEF5350`, facción enemiga `0xFF42A5F5`, combate `0xFFAB47BC`, banco `0xFF66BB6A`. Categorías del feed de eventos: combate `0xFFEF5350`, hospital `0xFFF06292`, cárcel `0xFFA1887F`, sistema `0xFF9E9E9E`.

## Tipografía (`ui/theme/Type.kt`)

Una escala pequeña y fija (familia de fuentes predeterminada):

| Estilo | Tamaño / interlineado | Peso |
|-------|--------------------|--------|
| `headlineSmall` | 24 sp / 32 sp | SemiBold |
| `titleLarge` | 20 sp / 28 sp | SemiBold |
| `titleMedium` | 16 sp / 24 sp | Medium |
| `bodyLarge` | 16 sp / 24 sp | Normal |
| `bodyMedium` | 14 sp / 20 sp | Normal |
| `labelSmall` | 11 sp / 16 sp | Medium |

## Componentes compartidos (`ui/components/`)

| Componente | Propósito |
|-----------|---------|
| `StatBar.kt` | El medidor de estado animado (energía/nervio/salud/felicidad) — el corazón visual de la app. |
| `SectionCard.kt` | Un contenedor de tarjeta con título para las tarjetas secundarias de estado. |
| `SectionHeader.kt` | Títulos de sección dentro de las pantallas. |
| `EmptyState.kt` | El marcador estándar de "aquí no hay nada todavía" (sin clave, feed vacío, …). |

## Movimiento y accesibilidad

- `ui/RememberAnimationsEnabled.kt` lee `ANIMATOR_DURATION_SCALE` del sistema; cuando el usuario ha desactivado las animaciones, la ventana de guerra renderiza una barra estática en lugar de brillar.
- `ui/RememberClock.kt` maneja un reloj de pantalla a 1 Hz que solo está activo mientras su pantalla es visible — sin tic-tac en segundo plano.
- La navegación inferior usa un `SocialIcon` ImageVector hecho a mano en lugar de una dependencia de fuente de iconos.

## Esqueleto (`ui/AppRoot.kt`)

Un enum privado `Tab` (STATUS / SOCIAL / CHAIN / ACCOUNT) maneja un `Scaffold` con un `CenterAlignedTopAppBar` y una `NavigationBar` inferior; el cambio de pantalla es un simple `when(selectedTab)` sobre las cuatro pantallas de función, con la pestaña seleccionada guardada en `rememberSaveable`. Sin librería de navegación — ver [Mapa de módulos](/torn-efficient/es/architecture/module-map/) para cómo encaja todo esto.

---

**Relacionado**
- [Arquitectura → Mapa de módulos](/torn-efficient/es/architecture/module-map/)
- [Referencia → Reglas del juego](/torn-efficient/es/reference/game-rules/)
- [ADR-001 · Alcance y kit de interfaz](/torn-efficient/es/project/decisions/adr-001-scope-ui-toolkit/)
