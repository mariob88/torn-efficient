---
title: 'Primer arranque y clave API'
description: 'Configuración de tu clave API de Torn en el primer arranque y entendiendo el almacenamiento de la clave.'
sidebar:
  label: 'Primer arranque y clave API'
  order: 2
---

## Flujo del primer arranque

1. **Abre la app** — verás la pantalla de Cuenta (sin datos aún)
2. **Pulsa "Introducir clave API"** — abre el diálogo de entrada de clave
3. **Pega tu clave API de Torn** — consíguela en [Preferencias de Torn → API](https://www.torn.com/preferences.php#tab=api)
4. **Pulsa "Guardar"** — la app valida la clave y empieza la sincronización inicial

## Obtener tu clave API

1. Inicia sesión en [Torn.com](https://www.torn.com)
2. Ve a **Preferencias** → pestaña **API**
3. Genera una clave nueva (o usa una existente)
4. **Copia la clave** — puedes verla en cualquier momento en Preferencias → API
5. **Selecciona ámbito**: Elige `public`, `minimal`, `limited` o `full` (la app necesita al menos `minimal`)

> ⚠️ **Nunca compartas tu clave API.** Cualquiera con ella tiene acceso de lectura completo a tus datos de Torn.

## Cómo se almacena la clave

| Capa | Implementación |
|------|----------------|
| **Primaria** | `EncryptedSharedPreferences` + Android Keystore (AES-256-GCM) |
| **Fallback** | Solo en memoria (si Keystore no disponible/inutilizable) |
| **Auto-reparable** | En corrupción de Keystore, la app limpia el almacenamiento cifrado y cae a memoria |

La clave **nunca toca disco en texto plano**. Incluso un dispositivo rooteado no puede extraerla fácilmente del cifrado respaldado por Keystore.

## Validación de la clave

Al guardar, la app llama a `user/?selections=basic` para verificar:
- Clave válida (no revocada)
- Clave tiene ámbitos requeridos
- Red alcanzable

Si la validación falla, verás un error. Causas comunes:
- Error tipográfico en la clave
- Clave revocada/regenerada en Torn
- Sin conexión a Internet
- Rate limited (espera un minuto)

## Cerrar sesión

Pantalla Cuenta → **Cerrar sesión** → confirma borrado de:
- Clave API cifrada
- Todos los datos cacheados en Room
- Preferencias

La app vuelve a la pantalla de Cuenta vacía.

---

**Relacionado**

- [Cuenta y seguridad](/torn-efficient/es/user-guide/account-security/)
- [Referencia → Datos y almacenamiento](/torn-efficient/es/reference/data-storage/)
- [Arquitectura → Invariantes](/torn-efficient/es/architecture/invariants/)