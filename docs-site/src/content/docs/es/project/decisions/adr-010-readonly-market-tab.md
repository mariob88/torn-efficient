---
title: 'Pestaña Market de solo lectura (ADR-010)'
description: Por qué la pestaña Market es de solo lectura, usa una gráfica Canvas escrita a mano, logotipos coil-svg y estado local de watchlist/avisos de precio.
sidebar: { order: 10, label: 'ADR-010 · Pestaña Market de solo lectura' }
date: 2026-12-30
status: accepted
---

## Contexto

Torn tiene un mercado de acciones dentro del juego, y los jugadores piden visibilidad de precios en la app. Dos restricciones dan forma a cualquier feature aquí:

- La [premisa de API de solo lectura](../adr-007-read-only-api-premise/) (ADR-007): la app consume solo lecturas con forma de GET; operar, comprar y vender se quedan en torn.com.
- La regla de ligereza: ninguna dependencia ni framework nuevo sin justificación clara, y la app debe seguir fluida en minSdk 24.

Los endpoints relevantes son pequeños y estables: `torn/stocks` (lista con metadatos de mercado + bonos y URLs de logotipos SVG), `torn/{id}/stocks?cat=<range>` (una acción con su historial de gráfica, de más reciente a más antiguo) y `user/stocks` (posiciones + transacciones de compra, requiere una clave **Limited**).

## Decisión

Entregar una **pestaña Market de solo lectura** con estas elecciones:

- **Sin trading, dentro de la app ni implícito.** La pestaña navega precios/gráficas/watchlist/avisos; el único camino para operar de verdad es abrir la página de acciones de Torn en el navegador integrado (`GameTarget.StockMarket`), cuyo retorno refresca la caché de acciones.
- **Una dependencia nueva: `coil-svg`.** Torn sirve los logotipos de las acciones como SVG desde su propio host de imágenes (`www.torn.com/images/v2/stock-market/logos/*.svg`). Coil con el decodificador SVG los renderiza sobre un recuadro neutro (sin monograma dentro — la abreviatura ya se muestra junto al logotipo); ninguna otra librería de imágenes, ningún SVG vendorizado, ningún asset de logotipo empaquetado.
- **Nota de seguridad del parser SVG.** `coil-svg` decodifica con `com.caverock:androidsvg-aar:1.4`, un parser antiguo y prácticamente sin mantenimiento con problemas históricos de XXE / expansión de entidades. La exposición está acotada: las URLs de logotipo vienen solo de respuestas de la API de Torn por HTTPS (solo anclas de confianza del sistema, texto claro denegado en `network_security_config.xml`), nunca de entrada del usuario; Coil limita las cachés de memoria (10 %) y disco (50 MB), y el fetcher de imágenes tiene timeouts explícitos de conexión/lectura/escritura/llamada; cualquier fallo de decodificación cae a un recuadro de marcador de posición vacío. Revisar el decodificador si aparece una alternativa mantenida o Torn deja de servir SVG.
- **Gráfica Canvas de Compose escrita a mano.** `StockChart` / `StockChartGeometry` dibujan la gráfica de área (línea + relleno degradado, etiquetas de máximo/mínimo, cruz de scrubber) en ~200 líneas de geometría Kotlin pura + Canvas. Sin librería de gráficas, sin velas (Torn no expone OHLC). Contrato de gestos: el arrastre horizontal hace scrub, el vertical cae al desplazamiento de la página.
- **Watchlist y avisos de precio son estado solo local en Room** (tablas aditivas de v9). Los avisos usan semántica de cruce solo por transición (dispara en falso→verdadero, nunca se queda fijado, rearme automático; crear/editar/reactivar siembra el estado para que un umbral ya cumplido no notifique) — el mismo patrón que las notificaciones de energía/nervio. La evaluación se monta sobre los refrescos en primer plano de Market y la cadencia existente de 15 minutos de WorkManager (una llamada a `torn/stocks` por cadencia, solo mientras hay avisos activados); no hay bucle de sondeo nuevo.
- **Precarga progresiva de sparklines.** El endpoint de lista (`torn/stocks`) no lleva historial, así que las filas se muestran sin variación ni sparkline hasta que se cachea un detalle semanal (`cat=week`); una vez cargada la lista, los detalles que faltan se descargan uno a uno con `ApiPriority.BACKGROUND` a través del gobernador de tasa — primero la watchlist, luego por precio descendente — para no agotar el presupuesto de 30/min ni bloquear las acciones del usuario.
- **La matemática de Portfolio es una estimación, etiquetada como tal.** El coste medio es la media ponderada de las transacciones de compra; la app no muestra P/L realizado y nunca afirma cifras de calidad fiscal. Las posiciones necesitan una clave Limited; sin ella, la vista Portfolio degrada a un estado "se requiere clave Limited" mientras la vista Market sigue siendo totalmente utilizable.
- **Enlace profundo interno para tocar avisos.** Los avisos de acciones abren la pantalla de detalle de la app mediante el contrato `AppTarget` (`com.torn.efficient.extra.APP_TARGET`, parseo total), imitando el contrato de notificaciones de objetivos de juego en lugar de extenderlo.

## Consecuencias

- Positivo: la función de mercado no añade ningún framework de navegación, ninguna librería de gráficas, ningún bucle de sondeo y ningún host nuevo que vea la clave API; cada pieza del estado nuevo es cache-first y se borra con el resto de los datos locales al quitar la clave.
- Negativo/aceptado: los logotipos SVG comparten la misma caché acotada de Coil que los avatares (10 % de memoria, 50 MB de disco, respetando las cabeceras `Cache-Control` de Torn), así que un logotipo puede quedarse cacheado hasta que expire su cabecera; el timing de los avisos es "tan fresco como el último refresco", no exacto al segundo; el requisito de clave Limited se muestra, no se sortea.

## Alternativas consideradas

- **Una librería de gráficas (p. ej. una librería Compose de gráficas)** — rechazada: más pesada que ~200 líneas de geometría, choca con la regla de ligereza de la app, y la ausencia de datos OHLC descarta las velas de todos modos.
- **Operar a través de la API** — rechazado: viola el ADR-007; la app sigue siendo un consumidor de solo lectura.
- **Evaluación de avisos en el servidor** — rechazada: no hay backend por diseño; la evaluación local en la cadencia de refresco existente es suficiente para una app complementaria.

## Referencias

- [Guía de usuario → Mercado](/torn-efficient/es/user-guide/market/)
- [Referencia → Endpoints usados](/torn-efficient/es/reference/endpoints/)
- [Referencia → Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)
- [ADR-007 · Premisa de API de solo lectura](../adr-007-read-only-api-premise/)