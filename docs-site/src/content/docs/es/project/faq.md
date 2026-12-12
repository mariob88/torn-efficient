---
title: 'Preguntas y solución de problemas'
description: 'Respuestas a las preguntas de soporte más comunes — clave API, límites de tasa, notificaciones, datos en caché y pantallas vacías.'
sidebar:
  label: 'Preguntas y solución de problemas'
  order: 2
---

Las preguntas de soporte más frecuentes, respondidas sin leer código. Todo aquí describe el comportamiento actual del conjunto v0 en `develop`; si encuentras una discrepancia entre esta página y la app, es un bug de documentación — repórtalo y corrige la página en el mismo PR.

## Añadí mi clave API pero no aparece ningún dato

La clave se guarda en la pestaña Cuenta; los datos llegan en la siguiente sincronización. Al guardar la clave se dispara un refresco inmediato, así que en pocos segundos la pantalla de Estado debería mostrar a tu jugador. Si sigue diciendo **"Sin datos aún — espera a la primera sincronización o refresca manualmente"**, toca **Refrescar** y revisa:

- **Validez de la clave** — usa *Re-validar* en la pestaña Cuenta. La clave API de Torn es por cuenta y sensible a mayúsculas; un error tipográfico aparece como error de clave inválida, no como "sin datos".
- **Red** — si estás sin conexión, la pantalla muestra **"Fallo de sincronización"** con el texto del error. Corrige la conectividad y refresca; no se pierde nada.
- **Límite de tasa** — si acabas de golpear la API (por ejemplo, guardando la clave varias veces seguidas), Torn responde con un error de límite y la app muestra *"Demasiadas peticiones. Espera un momento."* Espera ~1 minuto e inténtalo de nuevo.

## ¿Qué pasa con mis datos cuando quito la clave API?

Cuenta → **Quitar clave y datos locales** borra todo: la clave cifrada, todas las preferencias, cada pantalla en caché (estado, eventos, cadena), temporizadores pendientes y notificaciones. El diálogo de confirmación está ahí porque no es reversible — vuelve a añadir la clave para empezar de cero.

## ¿Por qué veo "Demasiadas peticiones"?

Existen dos límites, y solo uno depende de ti:

- **Ritmo del cliente** — la app se limita a sí misma a ~15 llamadas/minuto con una cola de prioridades ([Cliente API y regulador de tasa](/torn-efficient/es/reference/api-client/)). Normalmente nunca lo alcanzamos.
- **Límite del servidor de Torn** — cuando Torn rechaza una llamada (HTTP 429 o código de error 5), la pantalla muestra *"Demasiadas peticiones. Espera un momento."* y se omite el refresco; la app **no** reintenta en bucle, así que esperar ~1 minuto y refrescar es la solución.

También existe un límite diario de lecturas (código 14) — si lo ves, vuelve mañana; ningún reintento sirve de ayuda.

## ¿Por qué mis notificaciones no llegan a tiempo?

Tres cosas a comprobar, en orden:

1. **Permiso** — en Android 13+ la app pide el permiso de notificaciones al primer arranque. Si se denegó, las alertas se omiten en silencio. Actívalo en *Ajustes → Aplicaciones → torn-efficient → Notificaciones*.
2. **Cadencia** — las alertas de barra llena y llegada de viaje se evalúan con un refresco en segundo plano que corre **cada 15 minutos** (y Doze/optimización de batería puede retrasarlo más). Una recarga en el minuto 0 se anuncia en la siguiente pasada, así que espera hasta ~15 min de retraso. Es un compromiso deliberado por batería — ver [ADR-004 · Cadencia fija de refresco](/torn-efficient/es/project/decisions/adr-004-fixed-refresh-cadence/).
3. **Temporizadores** — los temporizadores de doble toque (los que tú armas) se crean en la app de Reloj de tu teléfono cuando acepta `ACTION_SET_TIMER`; esos suenan por su cuenta y no dependen de los ajustes de notificaciones de la app. En dispositivos sin esa app de reloj, la app recurre a una alarma exacta, que necesita *Alarmas y recordatorios*; si se revocó, al armar un temporizador aparece *"Las alarmas exactas están desactivadas"* y se abre la página de ajustes correspondiente.

La salida de detención **no** se notifica intencionalmente en v0 — el estado de hospital/cárcel se muestra en la pantalla de Estado.

## Mi caché desapareció tras una actualización

La app usa [migraciones destructivas de Room](/torn-efficient/es/project/decisions/adr-005-destructive-room-migrations/): cuando el esquema de la base de datos cambia de un modo que la migración no cubre, Room borra y recrea la base. Los datos de juego en caché (estado, eventos, cadena) se pierden; **tu clave API sobrevive** porque vive en preferencias cifradas, no en la base. Re-sincronizar repuebla todo en un ciclo de refresco.

## La pantalla dice "Mostrando datos en caché" — ¿algo falla?

No. Cuando un refresco en segundo plano falla (sin red, límite de tasa), la app sigue mostrando los últimos datos válidos y anota *"No se pudo llegar a Torn. Mostrando datos en caché."* en el lugar del error. Las barras y cuenta atrás siguen avanzando localmente desde la instantánea en caché, así que la pantalla sigue siendo útil sin conexión. La cabecera muestra la antigüedad de los datos (*"Actualizado …"*); ese es tu indicador de obsolescencia.

## "El almacenamiento seguro no está disponible en este dispositivo" — ¿qué significa?

La clave API se guarda en preferencias cifradas respaldadas por Android Keystore. En ocasiones raras (actualizaciones de sistema, ciclos de copia de seguridad/restauración) la clave maestra del keystore puede volverse ilegible. La app se autocorrige: borra el archivo corrupto y lo vuelve a crear, o — como último recurso — mantiene la clave **solo en memoria** durante la sesión actual y te avisa en la pestaña Cuenta. Vuelve a introducir la clave una vez; si la advertencia persiste tras reinstalar, repórtala con tu modelo de dispositivo y versión de Android.

## ¿Qué pantallas funcionan sin conexión?

Todas, desde caché: Estado (barras, viaje, cooldowns), Eventos y foros, Cadena, la ventana de guerra de facción y Cuenta. Lo que *no* funciona sin conexión es lo que necesita una respuesta fresca de Torn: validar o re-guardar la clave, y obtener datos de una cuenta nueva (aún no hay nada en caché — verás *"Sin datos aún"* hasta la primera sincronización exitosa).

---

**Relacionado**
- [Referencia → Cliente API y regulador de tasa](/torn-efficient/es/reference/api-client/)
- [Referencia → Notificaciones y trabajo en segundo plano](/torn-efficient/es/reference/notifications-background-work/)
- [Proyecto → Hoja de ruta y alcance](/torn-efficient/es/project/roadmap/)
