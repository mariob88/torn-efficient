---
title: 'Estado y aviso legal'
description: 'Estado actual del proyecto, aviso legal y información de soporte.'
sidebar:
  label: 'Estado y aviso legal'
  order: 2
---

## Estado del proyecto

**Versión**: 0.x (pre-1.0)
**Estado**: Núcleo estable — cuatro pestañas funcionando, consumo de API de solo lectura
**Próximo hito**: Acciones y navegador bajo demanda (v1)

| Área | Estado |
|------|--------|
| Pestaña Estado | ✅ Completa |
| Guerra de facción | ✅ Completa |
| Eventos y foros | ✅ Completa |
| Cadena | 🔄 Rediseño en curso |
| Cuenta y seguridad | ✅ Completa |
| Notificaciones | ✅ Completa |
| Apariencia | ✅ Sigue el tema del sistema (aún sin interruptor en la app) |
| Acciones / navegador | 📋 Borrador de diseño |
| Runtime de userscripts | 📋 Planificado (post-v1) |

## Aviso legal

> **torn-efficient es un proyecto de fans no oficial.**
>
> No está afiliado, respaldado ni conectado con **Torn** ni **M. M. G. (Multiplayer Massive Gaming)**.
>
> - **"Torn"** y marcas relacionadas son propiedad de sus respectivos dueños.
> - Esta app usa la **API oficial de Torn** bajo sus [Términos de Servicio](https://api.torn.com/tos/).
> - Tu **clave API nunca sale de tu dispositivo**. Se almacena en `EncryptedSharedPreferences` respaldado por Android Keystore.
> - Sin analíticas, sin reportes de crashes, sin backend, sin recopilación de datos de terceros.

## Cumplimiento de la API

- Consumidor de solo lectura (0 endpoints de escritura en OpenAPI 6.23.0)
- Límite de tasa respetado: ≤ 15 llamadas/minuto via `RateGovernor`
- User-Agent identifica la app: `torn-efficient/<version>`
- Sin conexiones concurrentes más allá del pool gobernado

## Soporte

- **Issues**: [GitHub Issues](https://github.com/mariob88/torn-efficient/issues)
- **Discusiones**: [GitHub Discussions](https://github.com/mariob88/torn-efficient/discussions)
- **Seguridad**: Ver [`security.md`](https://github.com/mariob88/torn-efficient/blob/main/security.md) en la raíz del repositorio

## Licencia

Actualmente no hay archivo de licencia en el repositorio. El código es visible para transparencia y contribución, pero no concede derechos de redistribución hasta que se elija una licencia.

---

**Relacionado**

- [¿Qué es torn-efficient?](/torn-efficient/es/introduction/what-is-torn-efficient/)
- [Proyecto → Hoja de ruta y alcance](/torn-efficient/es/project/roadmap/)
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)