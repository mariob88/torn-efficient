---
title: 'Por qué existe'
description: 'La motivación y filosofía de diseño detrás de torn-efficient.'
sidebar:
  label: 'Por qué existe'
  order: 1
---

## El problema

El sitio web oficial de Torn funciona en móvil, pero no está *pensado* para móvil:

- **Sin acceso offline** — pierdes señal, pierdes tus datos
- **Sin notificaciones nativas** — energía llena, viaje llegado, nervio lleno
- **UI recargada** — diseño desktop-first, zonas de toque diminutas
- **Peticiones repetidas** — sin caché, alcanza los límites de tasa rápido
- **Sin Compose** — wrappers WebView se sienten lentos

## El enfoque

torn-efficient se construyó para ser el **compañero nativo** que esperarías:

| Principio | Implementación |
|-----------|----------------|
| **Offline-first** | Base de datos Room cachea cada respuesta de la API; la UI lee desde Flow local |
| **Respeta la API** | `RateGovernor` impone 15 llamadas/min con clases de prioridad y coalescing |
| **Consciente de batería** | WorkManager fijo 15-min + one-shot al volver; sin polling |
| **Seguro por defecto** | API key en `EncryptedSharedPreferences` + Keystore, fallback auto-reparable |
| **Sensación nativa** | Material 3, animaciones Compose, hápticos, pull-to-refresh |
| **Premisa de solo lectura** | [ADR-007 · API de solo lectura](/torn-efficient/es/project/decisions/adr-007-read-only-api-premise/) — la app enlaza, nunca actúa |

## Qué decidimos NO hacer

- ❌ **Sin automatización** — no auto-entrenar, auto-crimen, auto-hospital
- ❌ **Sin lectura de DOM** — el navegador bajo demanda es un *visor*, no un scraper
- ❌ **Sin backend** — tus datos se quedan en tu dispositivo
- ❌ **Sin inventario/bazar/correo** — alcance intencionadamente estrecho (v0)

## Para contribuyentes

La base de código está diseñada para ser **accesible**:
- Módulo único, DI manual, sin Hilt/Koin
- Sin grafo Navigation-Compose (`when(selectedTab)` simple)
- Corrutinas explícitas, sin magia oculta
- 15 archivos de pruebas unitarias cubriendo las rutas críticas

---

**Relacionado**

- [¿Qué es torn-efficient?](/torn-efficient/es/introduction/what-is-torn-efficient/)
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)
- [Proyecto → Decisiones (ADR)](/torn-efficient/es/project/decisions/)