---
title: 'Pruebas'
description: 'Qué cubre la suite de unit tests, cómo Ktor MockEngine y los fakes la mantienen sin emulador, y cómo añadir una prueba.'
sidebar:
  label: 'Pruebas'
  order: 1
---

Todas las pruebas son **unit tests JVM puros** bajo `app/src/test/` (JUnit 4 + coroutines-test). No hay directorio `androidTest` ni Robolectric — la arquitectura está construida para que todo lo que merece ser probado se ejecute en la JVM sin emulador, y por eso la CI no necesita un parque de dispositivos.

## La suite (15 archivos)

| Archivo | Cubre |
|------|--------|
| `core/api/TornApiV2Test.kt` | El cliente de endpoints de juego: construcción de peticiones, cadenas de selección, mapeo DTO→dominio, la fusión del bundle de facción + el fallback por selección, y la exposición de errores. |
| `core/api/ForumApiV2Test.kt` | Parámetros de los endpoints del foro (cursors, límites de paginación) y mapeo de DTOs. |
| `core/api/RateGovernorTest.kt` | Orden de prioridad (USER salta BACKGROUND), coalescencia y ritmo — con un reloj falso para determinismo. |
| `core/api/TornApiErrorsTest.kt` | Mapeo código de error en el cuerpo → excepción (clave inválida, límite de tasa, nivel de acceso, límite diario). |
| `core/api/TornHttpTest.kt` | Endurecimiento de la fábrica del cliente: User-Agent, timeouts, `expectSuccess = false`. |
| `core/api/TornUrlTest.kt` | Construcción de URLs y — críticamente — que la clave API **nunca** aparece en mensajes de excepción ni en logs (SEC-01), incluso a través de las rutas de timeout. |
| `core/data/LocalDataPurgerTest.kt` | Que el purgado vacía cada tabla y cancela el trabajo en segundo plano, en el orden correcto. |
| `core/data/mapper/MappersTest.kt` | Ida y vuelta entidad ↔ dominio; un JSON corrupto degrada a vacío en lugar de lanzar. |
| `core/data/repo/ForumRepositoryTest.kt` | Delegación del repository hacia la API del foro (MockEngine). |
| `core/model/DetentionTest.kt` | Clasificación por palabras clave de hospital/cárcel, incluidas cadenas de estado en formato libre. |
| `core/model/GameRulesTest.kt` | Fórmulas de tope/regeneración de fallback. |
| `core/model/WarRulesTest.kt` | Clasificación/ordenación de miembros, fracción de puntuación, conteos en línea. |
| `core/timer/TimerServiceTest.kt` | Matemática pura de plazos: horas de llenado, proyección, duración del temporizador e ids de notificación. La programación en sí se verifica en dispositivo. |
| `feature/events/EventFormattingTest.kt` | Limpieza/formato del texto de eventos (HTML → plano). |
| `ui/FormattingTest.kt` | Helpers de formato de dinero/números. |

## Cómo se mantiene sin emulador

- **Ktor `MockEngine`** — las pruebas HTTP construyen un cliente cuyo motor devuelve respuestas pregrabadas o lanza excepciones, así que la ruta completa de petición (construcción de URL, mapeo de errores, decodificación) corre sin red.
- **Fakes en las costuras** — los colaboradores se inyectan donde importa: `RateGovernor` recibe una lambda `clock`; las pruebas de repositories inyectan un cliente respaldado por MockEngine. Por eso las clases puramente lógicas de `core/model/` y `core/api/` no tienen ninguna importación de Android.
- **Sin arnés de prueba para Room** — el código de base de datos se cubre indirectamente a través de sus mappers (ida y vuelta + corrupción) y del purgador, en lugar de levantar una instancia de Room en memoria. Si un cambio futuro hace la lógica de esquema lo bastante compleja como para necesitarlo, esa es una decisión que hay que registrar en la PR.

## Cómo añadir una prueba

1. Coloca el archivo en el árbol `app/src/test`, reflejando el paquete de la clase bajo prueba.
2. Usa `runTest { }` para todo lo que involucre coroutines; pasa un reloj falso donde el tiempo importe (ver `RateGovernorTest`).
3. Para HTTP, construye el cliente con `HttpClient(MockEngine) { ... }` y aserciona sobre la URL/parámetros de la petición además del resultado decodificado.
4. Mantén la clase bajo prueba libre de Android — si te encuentras necesitando un tipo `android.*` en una prueba, es señal de que el código de producción tiene primero una costura que extraer.

Ejecutar localmente con:

```
./gradlew testDebugUnitTest
```

La CI ejecuta exactamente esto (más `lintDebug`) en cada PR — ver [CI y protección de push](/torn-efficient/es/development/ci-push-guard/).

---

**Relacionado**
- [Desarrollo → Convenciones](/torn-efficient/es/development/conventions/)
- [Referencia → Reglas del juego](/torn-efficient/es/reference/game-rules/)
- [Arquitectura → Mapa de módulos](/torn-efficient/es/architecture/module-map/)
