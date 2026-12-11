---
title: 'Ningún PR fusionado sin revisión del propietario (ADR-006)'
description: La regla de gobernanza según la cual todo cambio se admite solo a través de un pull request revisado.
sidebar: { order: 6, label: 'ADR-006 · Ningún PR fusionado sin revisión del propietario' }
date: 2026-11-30
status: accepted
---

## Contexto

Este repositorio se desarrolla con agentes de IA en el bucle, lo que hace fácil aterrizar un gran número de cambios rápidamente. El propietario necesita una única puerta inequívoca para que ningún cambio llegue a `main` o `develop` sin ser visto por un humano que pueda hacerse responsable de él.

## Decisión

**Todo cambio entra solo a través de un pull request**, y ningún PR se fusiona sin el consentimiento explícito o la revisión del propietario (o un delegado nombrado). Los pushes directos a `main`/`develop` se bloquean localmente con el hook `pre-push` y en CI con el workflow push-guard.

## Consecuencias

- El historial de merges en las ramas protegidas es un registro de decisiones revisadas e intencionadas — un agente nunca puede aterrizar trabajo en silencio.
- Los agentes pueden abrir PRs y ejecutar CI, pero se detienen en "listo para revisión"; fusionar es una acción humana.
- Esta regla está registrada en `AGENTS.md` (reglas extra del propietario) y se aplica con el mejor esfuerzo mediante tooling en GitHub Free.

## Referencias

`AGENTS.md`, `docs/gitflow.md`, `.github/workflows/push-guard.yml`.
