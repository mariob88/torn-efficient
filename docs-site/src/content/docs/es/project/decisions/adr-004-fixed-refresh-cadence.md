---
title: 'Cadencia fija de refresco (ADR-004)'
description: Cómo se programa el refresco en background — una única red de seguridad WorkManager de 15 minutos, no temporizadores fijos.
sidebar: { order: 4, label: 'ADR-004 · Cadencia fija de refresco' }
date: 2026-11-30
status: accepted
---

## Contexto

La lentitud de Torn PDA viene en parte de bucles de polling constantes que mantienen la app ocupada y queman presupuesto de API. Las reglas de rendimiento prohíben bucles en background a intervalo fijo, así que el refresco debe ser orientado a eventos con una red de seguridad — pero la red de seguridad aún necesita una cadencia concreta y un único mecanismo.

## Decisión

El refresco en background es **un único trabajo periódico de WorkManager con intervalo mínimo de 15 minutos** (el suelo de la plataforma), más un one-shot opcional "refrescar ahora" para momentos oportunos (tras guardar la clave, al abrir la app). No hay bucles de 1 segundo ni temporizadores por feature en la ruta de background.

## Consecuencias

- El worker se autolimita con "¿tiene clave API?", así que es un no-op hasta el inicio de sesión.
- El refresco sigue siendo orientado a eventos en primer plano (pull-to-refresh, abrir pantalla, expiración de cuenta atrás); WorkManager solo rellena mientras está inactivo.
- Un único trabajo nombrado (`torn_periodic_refresh`) significa que hay exactamente una cosa sobre la que razonar al ajustar cadencia o impacto en batería.

## Referencias

`core/notif/RefreshScheduler.kt`, `core/api/RateGovernor.kt`, Reglas de rendimiento.
