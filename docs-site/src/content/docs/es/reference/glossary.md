---
title: 'Glosario'
description: 'Términos del juego Torn y vocabulario específico de la app, para lectores que son nuevos en Torn o en este proyecto.'
sidebar:
  label: 'Glosario'
  order: 6
---

Una referencia rápida de los términos del juego que aparecen a lo largo de la documentación y de la interfaz.

## Recursos del juego y barras

| Término | Significado |
|------|---------|
| **Energía** | El recurso de acción principal; se regenera con el tiempo (respaldo: un punto cada 5 min). Alimenta los trabajos, el viaje y la mayoría de las actividades. |
| **Nervio** | Un recurso secundario usado para ciertas acciones (p. ej. crimen organizado); se regenera mucho más lento (respaldo: un punto cada 30 min). |
| **Salud** | Salud física; llega a cero tras suficiente daño en combate y lleva al hospital. |
| **Felicidad** | Nivel de felicidad; afecta al rendimiento en combate y al sueldo del trabajo. |
| **Tiempo de espera** | Una restricción con duración tras una acción ("puedes hacer X otra vez en Y horas"). La app muestra cuentas atrás de los tiempos de espera a partir de las marcas de tiempo de la API. |

## Ubicaciones y estados

| Término | Significado |
|------|---------|
| **Hospital** | Donde va un jugador tras perder toda su salud (o ser hospitalizado por otro jugador). La app lo detecta desde la cadena de estado y cuenta atrás hasta la salida. |
| **Cárcel / Atrapado** | Detención tras un crimen o combate fallido; "busted" es el término de Torn para ser atrapado en pleno crimen. Se detecta igual que el hospital. |
| **Viaje** | Moverse entre ubicaciones toma tiempo dentro del juego; la API reporta marcas de tiempo de llegada y la app arma un temporizador para ellas (en la app de reloj cuando está disponible, si no una alarma exacta). |

## Combate y facciones

| Término | Significado |
|------|---------|
| **Estadísticas de combate** | Fuerza, defensa, velocidad, agilidad — los cuatro atributos de combate (con modificadores) que determinan el resultado de las batallas. Se muestran en la tarjeta de combate de la pantalla de estado. |
| **Facción** | Un grupo de jugadores; sus miembros pelean **guerras clasificatorias** contra otras facciones. |
| **Guerra de facción / guerra clasificatoria** | Un ataque con puntuación y duración entre dos facciones: cada lado acumula puntos (ataques, defensas) hasta que termina el temporizador o se alcanza la meta. La ventana flotante de guerra de la app muestra las puntuaciones de ambos lados, las cadenas y el estado de los miembros. |
| **Cadena** | En las guerras, acciones consecutivas exitosas de una facción — rachas que suben la puntuación más rápido. La app también tiene una función local de "objetivos de cadena" para seguir tus propias cadenas de acciones. |

## Términos específicos de la app

| Término | Significado |
|------|---------|
| **Clave API** | La credencial de la API de Torn por jugador (v2). Se guarda en EncryptedSharedPreferences y se valida contra el endpoint `user?selections=basic`. Nunca se registra en logs ni se hace copia de seguridad. |
| **Límite de tasa / regulador de tasa** | Torn permite hasta 100 llamadas a la API por minuto y por usuario (rodante, entre todas sus claves). El `RateGovernor` de la app regula todo el tráfico en el cliente (token bucket, 30/min) con clases de prioridad — ver [Cliente API y regulador](/torn-efficient/es/reference/api-client/). |
| **Instantánea** | El conjunto combinado de estado que se obtiene en una sola llamada a `user` (barras, trabajo, dinero, estadísticas de trabajo, tiempos de espera, educación, estadísticas de combate, crimen organizado, facción, guerra, banco, HOF) y se guarda como una única fila de Room. |
| **Enriquecimiento** | Las llamadas opcionales de seguimiento tras la instantánea base (paquete de guerra clasificatoria, nombres de cursos de educación) que son de mejor esfuerzo — un fallo oculta una tarjeta en lugar de fallar el refresco. |
| **Cache-first / stale-while-revalidate** | La regla de flujo de datos: las pantallas se renderizan desde Room al instante; la red solo rellena la caché en segundo plano. Ver [Flujo de datos offline-first](/torn-efficient/es/architecture/offline-first/). |
| **Clave de coalescing** | La cadena que agrupa llamadas API idénticas concurrentes (p. ej. `"status"`) para que se colapsen en una sola ejecución — ver [Cliente API y regulador](/torn-efficient/es/reference/api-client/). |

---

**Relacionado**
- [Referencia → Reglas del juego](/torn-efficient/es/reference/game-rules/)
- [Referencia → Endpoints de Torn usados](/torn-efficient/es/reference/endpoints/)
