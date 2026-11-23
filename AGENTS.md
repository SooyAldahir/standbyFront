# AGENTS.md — Standby (Android)

Instrucciones para cualquier agente de código (Claude Code, Codex, etc.) que trabaje en este repositorio.
La especificación completa del producto está en `README.md`. La arquitectura y el análisis técnico, en `docs/ARCHITECTURE.md`.

## Qué es este proyecto

App Android nativa que replica la experiencia StandBy de iOS: con el teléfono cargando y en horizontal, la pantalla se convierte en un reloj/mesita inteligente (reloj, música, calendario, notificaciones). Uso personal. **Sencilla, elegante, ligera.** La calidad importa más que la cantidad de funciones.

## Stack (fijo, no añadir sin justificar en DECISIONS.md)

- Kotlin + Jetpack Compose + Material 3 (personalizado, oscuro/AMOLED).
- Coroutines + Flow, AndroidX ViewModel, DataStore Preferences.
- APIs de plataforma: `DreamService`, `NotificationListenerService`, `MediaSessionManager`/`MediaController`, `CalendarContract`.
- `minSdk 29` (Android 10), `compileSdk 37.2` (lo exigen AndroidX actuales), `targetSdk 36`. Versiones en `gradle/libs.versions.toml`.
- AGP 9.5 con Kotlin integrado: **no** aplicar `org.jetbrains.kotlin.android`; solo `org.jetbrains.kotlin.plugin.compose`.
- Dispositivo de referencia: Samsung Galaxy S25 Ultra (SM-S938B, One UI).
- Un único módulo Gradle (`:app`) con catálogo de versiones `gradle/libs.versions.toml`.
- **Prohibido sin decisión previa registrada:** Hilt/Dagger, Room, Retrofit/OkHttp, Coil/Glide, Media3, Navigation Compose, Accompanist, cualquier backend o analítica.

## Arquitectura

Paquete raíz: `dev.standby` (centralizado; ver `docs/ARCHITECTURE.md`). Capas por paquete, no por módulo:

- `presentation/` — Compose, ViewModels, estado de UI. Sin llamadas directas a APIs de Android salvo lo inevitable de UI.
- `domain/` — modelos inmutables y lógica pura (p. ej. evaluador de condiciones). Sin dependencias de Android → testeable con JUnit.
- `data/` — repositorios que exponen `Flow`. Única puerta de entrada de la UI a los datos.
- `platform/` — servicios, receivers y wrappers del SDK de Android.

Reglas:
- Inyección manual con `AppContainer` en la clase `Application`. Nada de frameworks de DI.
- Sin capa de "use cases" salvo que la lógica la justifique.
- `StandbyScreen` es un composable compartido entre `StandbyActivity` y `StandbyDreamService`; no debe depender de `Activity`.
- El nombre de la app vive solo en `strings.xml` (`app_name`) y en `AppConfig`.

## Reglas de trabajo (obligatorias)

1. Analiza la estructura existente antes de modificar archivos; no sobrescribas código funcional sin entenderlo.
2. No crees archivos innecesarios ni funcionalidades fuera del alcance del `README.md`.
3. No uses datos simulados en funciones que ya deban leer del sistema. Los mocks solo viven en `@Preview` o tests.
4. Una función no está "terminada" si solo tiene UI.
5. Nada de `catch` vacíos. Gestiona explícitamente permisos denegados, `null` y excepciones (`SecurityException` en especial).
6. Código legible y modular; no abstraigas lo simple.
7. Privacidad: el contenido de las notificaciones se guarda **solo en memoria**. Nunca se persiste ni sale del dispositivo.
8. Ningún servicio activo permanentemente sin necesidad. Libera sensores, observers y callbacks al salir de Standby.
9. Si algo no es viable en Android, explica por qué y propone la alternativa más sencilla.
10. No avances de fase con errores críticos abiertos.

## Flujo por sprint

ANALIZAR → PLANIFICAR → IMPLEMENTAR → PROBAR → REVISAR → DOCUMENTAR.

- Al empezar: qué se construye, archivos a tocar, criterios de aceptación.
- Al terminar: resumen, pruebas ejecutadas (con resultado real), errores encontrados, actualizar `PROGRESS.md` (y `DECISIONS.md` si hubo decisiones técnicas).
- **Esperar autorización del usuario antes del siguiente sprint.**
- No pedir confirmación por detalles menores de implementación.

## Comandos

```bash
./gradlew assembleDebug          # compilar APK debug
./gradlew testDebugUnitTest      # tests unitarios (JVM)
./gradlew lintDebug              # lint de Android
./gradlew installDebug           # instalar en dispositivo conectado
```

Gradle se ejecuta con el JBR de Android Studio (hoy JBR 25, en Android Studio 2026.2.2):
`export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.
SDK en `~/Library/Android/sdk` (definir `sdk.dir` en `local.properties`, que no se versiona).
Si Android Studio se actualiza y aparece `Failed to exec spawn helper`, quedan daemons usando el JBR anterior: ejecutar `./gradlew --stop` (o cerrar los procesos `GradleDaemon`/`KotlinCompileDaemon`) y reintentar.

Antes de cerrar un sprint deben pasar `assembleDebug`, `testDebugUnitTest` y `lintDebug` sin errores.

## Documentos vivos

- `PROGRESS.md` — roadmap y estado de cada sprint (completado / pendiente / problemas).
- `DECISIONS.md` — decisiones técnicas con fecha, contexto y alternativas descartadas.
- `docs/ARCHITECTURE.md` — arquitectura, permisos, limitaciones y riesgos.
