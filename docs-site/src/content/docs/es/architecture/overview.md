---
title: 'Visión general'
description: 'Visión general de la arquitectura: capas, flujo de datos e invariantes clave.'
sidebar:
  label: 'Visión general'
  order: 0
---

> **Nota:** Esta página es un marcador de posición. Contenido completo en Fase 3.

## Visión general de la arquitectura

torn-efficient sigue una arquitectura **offline-first** por capas:

```
UI (Compose) → Feature ViewModels → Repositorios → Base de datos Room
                     ↑                      ↓
              RateGovernor ← Cliente Ktor ← API de Torn
```

### Capas

| Capa | Paquetes | Responsabilidad |
|------|----------|----------------|
| **UI** | `ui/*` | Pantallas Compose, componentes, tema |
| **Feature** | `feature/*` | ViewModels, estado UI, acciones de usuario |
| **Core** | `core/*` | API, datos, DI, modelo, notificaciones |
| **Plataforma** | Room, Ktor, WorkManager | Persistencia, red, planificación |

### Invariantes clave

- **Núcleo nativo** — sin WebView en la ruta crítica
- **Único almacén Room** — una base de datos, esquema v4, migraciones destructivas
- **API de solo lectura** — la app enlaza a Torn, nunca hace POST
- **Decodificación tolerante** — cambios en la API no crashean la app
- **Navegador precalentado** — (v1) WebView mantenido caliente mientras la app es visible

---

**Relacionado**
- [Arquitectura → Flujo offline-first](/torn-efficient/es/architecture/offline-first/)
- [Arquitectura → Mapa de módulos](/torn-efficient/es/architecture/module-map/)
- [Referencia → Cliente API y regulador](/torn-efficient/es/reference/api-client/)