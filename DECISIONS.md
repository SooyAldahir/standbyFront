# DECISIONS.md

Registro de decisiones técnicas. Formato: contexto → decisión → alternativas descartadas.

## D-001 · Activación automática mediante `DreamService` — 2026-11-22 (aprobada)

- **Contexto:** Android 10+ impide abrir actividades desde segundo plano, `ACTION_POWER_CONNECTED` no llega a receivers del manifest, y detectar la orientación en segundo plano exige un servicio en primer plano permanente.
- **Decisión:** usar el salvapantallas del sistema ("mientras se carga") como vía principal. `StandbyActivity` cubre la activación manual y la automática con la app en primer plano.
- **Descartado:** servicio en primer plano permanente (batería, restricciones de Android 12+, contradice la especificación); full-screen intent (restringido en Android 14+). `SYSTEM_ALERT_WINDOW` queda como plan B si el fabricante oculta el salvapantallas.

## D-002 · Módulo único y DI manual — 2026-11-22 (propuesta)

- **Decisión:** un módulo `:app` con capas por paquete y un `AppContainer` en `Application`.
- **Descartado:** multi-módulo y Hilt. Para ~40 archivos añaden tiempo de build y complejidad sin beneficio.

## D-003 · APIs de plataforma para multimedia, sin Media3 — 2026-11-22 (propuesta)

- **Decisión:** `MediaSessionManager` + `android.media.session.MediaController`.
- **Descartado:** Media3. Su valor está en crear sesiones propias, no en controlar las de otras apps.

## D-004 · Sin Navigation Compose — 2026-11-22 (propuesta)

- **Decisión:** `MainActivity` (ajustes) y `StandbyActivity` separadas. Las vistas Standby van en un `HorizontalPager`.
- **Revisar** si los ajustes llegan a necesitar subpantallas.

## D-005 · Letras: interfaz `LyricsProvider` y ningún proveedor en la v1 — 2026-11-22 (propuesta)

- **Decisión:** la v1 trae `NoLyricsProvider`. En el Sprint 4.2 se evaluará LRCLIB como opción desactivada por defecto, lo que exige el permiso `INTERNET`.
- **Descartado:** scraping y lectura de datos de otras apps (lo prohíbe la especificación).

## D-006 · Iconos y fuentes incluidos en el APK — 2026-11-22 (propuesta)

- **Decisión:** iconos como vectores XML copiados y 2 o 3 fuentes OFL en `res/font`.
- **Descartado:** `material-icons-extended` (por tamaño) y fuentes descargables (dependen de la red y de Google Play Services).

## D-007 · Paquete `dev.standby` — 2026-11-22 (aprobada)

- `namespace` y `applicationId` = `dev.standby`.

## D-008 · Versiones de toolchain — 2026-11-22

- **Decisión:** AGP 9.5.2 (Kotlin integrado), Kotlin 2.4.21, Gradle 9.9.2, Compose BOM 2026.11.01. `compileSdk 37.2`, porque `core-ktx 1.19` y Compose 1.13 lo exigen. `targetSdk 36`, para no adoptar todavía los cambios de comportamiento de Android 17.
- Se compila con el JBR de Android Studio. Corrección del 2026-11-22: tras actualizar Studio a 2026.2.2, el JBR es 25 y compila sin problemas. La afirmación anterior de que "JDK 25 no está soportado" era incorrecta.
- **Revisar** `targetSdk 37` en la Fase 5, tras probar en el dispositivo.

## D-009 · `StandbyActivity` en `sensorLandscape` — 2026-11-22

- **Decisión:** la experiencia Standby es horizontal, así que la Activity se fija en horizontal (cualquiera de los dos sentidos).
- Lint avisa de que Android 16+ ignora las orientaciones fijas en pantallas grandes (≥600dp). En teléfonos como el S25 Ultra sigue aplicándose; en tablets, el layout debe funcionar igualmente en cualquier orientación.
- La salida automática al girar a vertical (Fase 2) usará el sensor (`OrientationMonitor`), no la configuración.

## D-010 · Datos de muestra temporales en el Sprint 1.2 — 2026-11-22

- **Contexto:** el README pide que el Sprint 1.2 muestre Music, Calendar y Notifications View "con datos simulados", y que la experiencia se pueda navegar en el dispositivo. AGENTS.md limita los mocks a `@Preview` y tests.
- **Decisión:** se permite un único archivo `presentation/standby/sample/SampleModuleData.kt`, marcado como TEMPORAL, que alimenta esas tres vistas mientras no existan sus integraciones. Cada sprint de la Fase 3 (3.1 notificaciones, 3.2 música, 3.3 calendario) tiene como criterio de aceptación eliminar la parte correspondiente. Al cerrar la Fase 3, el archivo no debe existir.
- Los modelos de dominio no dependen de Android. Portadas e iconos (`ImageBitmap`) viajan en el estado de UI, no en el dominio.

## D-011 · Comportamiento del salvapantallas (Sprint 2.1) — 2026-11-22

- **Contenido según orientación:** el dream muestra la experiencia completa (pager) solo si `StandbyConditionEvaluator` está activo (cargando + horizontal según el sensor, con debounce) **y** la configuración de la ventana es horizontal. En cualquier otro caso muestra solo el reloj. No se fuerza la orientación de la ventana del dream: si la rotación automática está bloqueada, se verá solo el reloj (limitación documentada).
- **Orientación por sensor de gravedad**, clasificada con histéresis (entra en horizontal con más de 60° de inclinación lateral y sale con menos de 30°). Con el teléfono plano sobre la mesa se conserva el último estado. El sensor solo está activo mientras el dream está en `STARTED`.
- **Debounce:** activar tras 1,5 s estable; desactivar por orientación tras 1 s; desactivar al desconectar el cargador de forma inmediata.
- **`autoActivation`:** el dream lo controla el ajuste del sistema (el usuario elige "Standby" como salvapantallas). El ajuste de la app gobierna la entrada automática dentro de la app (Sprint 2.2). La guía y su relación con el sistema se resuelven en el Sprint 2.2.
- **Sin ajustes nuevos** en este sprint.

## D-012 · Sprint 2.2: contenido rotado en el dream y alcance de `autoActivation` — 2026-11-22

- **Contexto (prueba en el dispositivo):** en el S25 Ultra (Android 17, One UI 9) la rotación automática estaba desactivada (`accelerometer_rotation=0`). Por eso la vista previa del dream se quedaba en vertical, tal como indica D-011. Exigir la rotación automática es mala experiencia para un modo de mesita.
- **Decisión (sustituye la parte de D-011 sobre la rotación bloqueada):** si `StandbyConditionEvaluator` está activo (el sensor indica horizontal) pero la ventana del dream está en vertical, la experiencia completa se dibuja rotada ±90° según el lado hacia el que esté girado el teléfono, ocupando toda la pantalla y con los gestos correctamente orientados. Si la ventana ya está en horizontal (rotación automática activada), no se rota nada. `StandbyActivity` no lo necesita, porque su `sensorLandscape` ya fuerza la horizontal.
- **`autoActivation`** gobierna el paso automático a la experiencia completa en todos los contextos. Si está activado: entrada y salida automáticas con la app abierta, y experiencia completa en el dream cuando se cumplen las condiciones. Si está desactivado: no hay entrada automática en la app, y el dream muestra solo el reloj.
- **Re-armado:** si el usuario sale a mano de un Standby que se abrió solo, no se vuelve a abrir automáticamente hasta que la condición haya pasado antes a inactiva.
- **Plan B (`SYSTEM_ALERT_WINDOW`): descartado.** El dream funciona en el dispositivo de referencia.
- **Protección de batería de Samsung (carga hasta el 80 %):** el estado pasa a `NOT_CHARGING` aunque el cable siga conectado. `PowerMonitor` usa `EXTRA_PLUGGED`, así que se sigue considerando "conectado". Es el comportamiento deseado.

## D-013 · Activación inmediata al conectar el cargador (Sprint 2.3) — 2026-11-22 (aprobada por el usuario)

- **Contexto:** en el S25 Ultra, con la app cerrada, el dream solo arranca cuando la pantalla se apaga por inactividad (timeout del usuario: 10 min). Con el botón de encendido, Samsung muestra su AOD (`DozeService`). El usuario espera la activación al conectar el cargador, como en iOS. Una app cerrada no recibe `ACTION_POWER_CONNECTED` (Android 8+) ni puede abrir Activities desde segundo plano (Android 10+).
- **Decisión (revierte en parte D-001, que descartaba el full-screen intent):**
  1. **Disparador:** un job de `JobScheduler` con `setRequiresCharging(true)`, persistente. Comprobado en el dispositivo: JobScheduler considera que está cargando aunque la protección de batería al 80 % esté activa.
  2. **Arranque:** el job publica una notificación con **full-screen intent** que abre una Activity trampolín invisible. Esta lanza el dream del sistema mediante `com.android.systemui/.Somnambulator` (intent `MAIN` + `DESK_DOCK`; comprobado que se resuelve en One UI 9). Si no se resuelve, abre `StandbyActivity`. Con la pantalla apagada o bloqueada se abre sola; con el teléfono en uso aparece como notificación emergente que se toca para iniciar.
  3. Se dispara **como máximo una vez por sesión de carga** y se re-arma al desconectar.
  4. Lo gobierna `autoActivation` (D-012): si está desactivado, el job se cancela.
- **Permisos nuevos:** `POST_NOTIFICATIONS` (runtime, se pide al activar `autoActivation`), `USE_FULL_SCREEN_INTENT` (en Android 14+ lo concede el usuario en Ajustes) y `RECEIVE_BOOT_COMPLETED` (job persistente). No se usan servicios en primer plano ni `SYSTEM_ALERT_WINDOW`.
- **Riesgo:** la latencia del job (de segundos a minutos) depende del sistema. Si en la prueba en el dispositivo resulta inaceptable, se vuelve a la alternativa de solo dream con un timeout corto.
