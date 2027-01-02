---
title: 'Hoja de ruta y alcance'
description: 'Entregado, siguiente y nunca — la hoja de ruta y límites de alcance del proyecto.'
sidebar:
  label: 'Hoja de ruta y alcance'
  order: 0
---

## Hoja de ruta

### ✅ Entregado (v0.2.0)
- Pestaña Estado: vitales, stats de batalla, hospital/cárcel, cooldowns
- Guerra de facción: barras de puntuación, cadenas, columnas de miembros, explorador
- Eventos y foros: pestañas de categoría, feed, lector de hilos
- Cadena: lista de objetivos Listos/No disponibles importada desde tus listas de Torn, facciones, búsqueda avanzada de jugadores o ids (tocar para atacar, arrastrar para reordenar), más el chain watcher vía API con alertas de umbral
- Cuenta: entrada/validación clave API, Keystore, cerrar sesión
- Notificaciones: energía, nervio, viaje; canales, gating
- Apariencia: oscuro/claro, toggle de animaciones

### ✅ Entregado (v0.7.0)
- Pestaña Mercado (solo lectura): lista de acciones con logotipos SVG, búsqueda/ordenación/filtro de watchlist, gráfica de detalle con píldoras de rango y desplazamiento, watchlist local, avisos de precio solo por transición, vista Portfolio con coste medio estimado (clave Limited) — ver [ADR-010](/torn-efficient/es/project/decisions/adr-010-readonly-market-tab/)

### 🎯 Siguiente (v1) — Acciones y navegador bajo demanda
- **Datos pulsables** — energía → gimnasio, nervio → crímenes, salud → hospital, etc.
- **WebView precalentado** — foreground-warm, <100ms respuesta tap, <1.5s primer paint
- **Registro de enlaces de juego** — `GameTarget` → `TornUrls` tabla verificada
- **Navegación unidireccional** — sin lectura de DOM, sin POST a torn.com
- **Accesibilidad** — chevron, pulsación larga, affordances de contraste

*Borrador de diseño: la página de Acciones y navegador bajo demanda se publica junto con la funcionalidad de acciones (v1) — ver [Decisiones (ADR)](/torn-efficient/es/project/decisions/) para lo que ya está ratificado.*

*Plan de implementación: el plan por fases (y el estado en vivo de lo que está implementado) se mantiene en el repo en [`docs/actions-implementation.md`](https://github.com/mariob88/torn-efficient/blob/develop/docs/actions-implementation.md) — §5 contiene la tabla verificada `GameTarget` → URL de Torn.*

### 🔮 Después — Runtime de userscripts
- Ejecución JS sandboxed para scripts de usuario
- Disparado por eventos de páginas de Torn
- **Sin automatización**, **sin scraping de DOM** — premisa de solo lectura se mantiene

### 🚫 Nunca
- ❌ Navegador multi-pestaña (WebView multi-tab)
- ❌ Gestor de scripts / marketplace de userscripts
- ❌ Backend / cloud sync / Firebase
- ❌ Inventario completo / bazar / correo
- ❌ **Automatización** (auto-entrenar, auto-crimen, auto-hospital)
- ❌ **Lectura de DOM / scraping** — premisa verificada: API es de solo lectura

---

**Relacionado**
- [Proyecto → Decisiones (ADR)](/torn-efficient/es/project/decisions/)