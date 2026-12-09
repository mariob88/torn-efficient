---
title: 'Hoja de ruta y alcance'
description: 'Entregado, siguiente y nunca — la hoja de ruta y límites de alcance del proyecto.'
sidebar:
  label: 'Hoja de ruta y alcance'
  order: 0
---

> **Nota:** Esta página es un marcador de posición. Contenido completo en Fase 3.

## Hoja de ruta

### ✅ Entregado (v0)
- Pestaña Estado: vitales, stats de batalla, hospital/cárcel, cooldowns
- Guerra de facción: barras de puntuación, cadenas, columnas de miembros, explorador
- Eventos y foros: pestañas de categoría, feed, lector de hilos
- Cadena: objetivos, posición, avance/reinicio, persistencia *(rediseño en curso)*
- Cuenta: entrada/validación clave API, Keystore, cerrar sesión
- Notificaciones: energía, nervio, viaje; canales, gating
- Apariencia: oscuro/claro, toggle de animaciones

### 🎯 Siguiente (v1) — Acciones y navegador bajo demanda
- **Datos pulsables** — energía → gimnasio, nervio → crímenes, salud → hospital, etc.
- **WebView precalentado** — foreground-warm, <100ms respuesta tap, <1.5s primer paint
- **Registro de enlaces de juego** — `GameTarget` → `TornUrls` tabla verificada
- **Navegación unidireccional** — sin lectura de DOM, sin POST a torn.com
- **Accesibilidad** — chevron, pulsación larga, affordances de contraste

*Borrador de diseño: [Proyecto → Acciones y navegador (borrador)](/torn-efficient/es/project/actions-browser-draft/)*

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
- [Proyecto → Acciones y navegador (borrador)](/torn-efficient/es/project/actions-browser-draft/)
- [Proyecto → Limitaciones conocidas](/torn-efficient/es/project/limitations/)