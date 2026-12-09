---
title: '¿Qué es torn-efficient?'
description: 'Visión general de la app Android torn-efficient para el juego de navegador Torn.'
sidebar:
  label: '¿Qué es torn-efficient?'
  order: 0
---

torn-efficient es una **aplicación Android no oficial** para el RPG de navegador [Torn](https://www.torn.com). Proporciona una interfaz nativa, offline-first, a los datos de tu cuenta de Torn usando la API oficial de Torn.

## Características clave

- **Offline-first**: Todos los datos se guardan localmente en una base de datos Room. La app funciona sin conexión tras la sincronización inicial.
- **Cache-friendly**: Planificación inteligente de actualizaciones que respeta los límites de tasa de Torn (15 llamadas/min) y prioriza datos frescos.
- **100% Kotlin + Compose**: Construida con Material 3 y Jetpack Compose, sin layouts XML.
- **Sin backend**: Tu clave API nunca sale de tu dispositivo. Almacenada de forma segura usando `EncryptedSharedPreferences` respaldado por Android Keystore.
- **Ligera**: ~73 archivos Kotlin, módulo Gradle único, minSdk 24.

## Qué puedes hacer

- Ver el **estado** de tu personaje (vitales, stats de batalla, hospital/cárcel, cooldowns)
- Explorar **ventanas de guerra de facción** con barras de puntuación en vivo y seguimiento de cadena
- Leer **eventos y foros** con pestañas de categoría y lector de hilos
- Gestionar **objetivos de cadena** con orden persistente
- Configurar **notificaciones** para energía, nervio y viajes
- Alternar **animaciones** y tema claro/oscuro

## Qué NO es

- ❌ No está afiliada a Torn ni M. M. G.
- ❌ No es un cheat, bot, ni herramienta de automatización
- ❌ Sin gestión de inventario, bazar, ni correo
- ❌ Sin operaciones de escritura — consumidor de API de solo lectura

## Estado

**v0 — núcleo estable**. Las cuatro pestañas principales (Estado, Facción, Eventos, Cadena) son funcionales para uso de solo lectura. **La pantalla de Cadena se está rediseñando** — la implementación actual es un trabajo en progreso. La función de **acciones / navegador bajo demanda** (enlaces pulsables que abren un WebView precalentado) está en fase de diseño — ver [Proyecto → Acciones y navegador (borrador)](/torn-efficient/es/project/actions-browser-draft/).

---

**Relacionado**

- [Por qué existe](/torn-efficient/es/introduction/why-it-exists/)
- [Estado y aviso legal](/torn-efficient/es/introduction/status-disclaimer/)
- [Primeros pasos → Requisitos](/torn-efficient/es/getting-started/requirements/)