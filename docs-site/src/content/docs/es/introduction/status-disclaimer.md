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
| Cadena | 🔄 Vigilante listo — rediseño de lista y búsqueda pendiente |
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
- Límite de tasa respetado: ≤ 30 llamadas/minuto via `RateGovernor`
- User-Agent identifica la app: `torn-efficient/<version>`
- Sin conexiones concurrentes más allá del pool gobernado

## Soporte

- **Issues**: [GitHub Issues](https://github.com/mariob88/torn-efficient/issues)
- **Discusiones**: [GitHub Discussions](https://github.com/mariob88/torn-efficient/discussions)
- **Seguridad**: Ver [`security.md`](https://github.com/mariob88/torn-efficient/blob/main/security.md) en la raíz del repositorio

## Licencia

torn-efficient es software libre publicado bajo la **GNU General Public License v3.0 o posterior** ([LICENSE](https://github.com/mariob88/torn-efficient/blob/main/LICENSE)). Puedes usarlo, estudiarlo, modificarlo y redistribuirlo — incluso comercialmente — siempre que cualquier obra derivada que distribuyas permanezca bajo la licencia GPL-3.0-or-later (ver [§2](https://www.gnu.org/licenses/gpl-3.0.html#section-2) de la licencia).

---

**Relacionado**

- [¿Qué es torn-efficient?](/torn-efficient/es/introduction/what-is-torn-efficient/)
- [Proyecto → Hoja de ruta y alcance](/torn-efficient/es/project/roadmap/)
- [Arquitectura → Visión general](/torn-efficient/es/architecture/overview/)