# PROGRESS.md

**Fase actual:** 7 — Sprint 7.2 implementado y verificado localmente (pendiente prueba en dispositivo de 7.1 y 7.2). Fases 0–6 integradas en `main` (87422f8); release con R8 probado por el usuario en el S25 Ultra.
**Siguiente paso:** probar los Sprints 7.1 y 7.2 en el S25 Ultra y esperar autorización antes del Sprint 7.3. Siguen pendientes la matriz manual (5.1) y el perfilado (5.2).

**Dispositivo (2026-11-22):** el S25 Ultra tiene el menú *Salvapantallas*, así que D-001 es viable. "Standby" aparecerá en la lista cuando exista `StandbyDreamService` (Sprint 2.1).

Leyenda: `[x]` hecho · `[ ]` pendiente · `[~]` en curso

---

## Fase 0 — Planificación y arquitectura

### Sprint 0.1 · Análisis técnico
- [x] Análisis de requisitos y viabilidad → `docs/ARCHITECTURE.md` §2
- [x] Limitaciones de Android → §6
- [x] Arquitectura y estructura de paquetes → §3–4
- [x] Dependencias → §5
- [x] Permisos → §7
- [x] Riesgos → §8
- [x] `AGENTS.md`, `CLAUDE.md`, `DECISIONS.md`
- [x] Aprobación del usuario: D-001 (Dream) y D-007 (`dev.standby`). Dispositivo: Galaxy S25 Ultra (SM-S938B)
- [x] D-005 aprobada por el usuario (2026-12-15); LRCLIB opt-in desactivado por defecto, ver decisión registrada

---

## Roadmap

Cambios respecto al plan del `README.md`, con su motivo:
1. **DataStore se adelanta al Sprint 1.1.** La Fase 2 ya necesita el ajuste "activación automática".
2. **En la Fase 3, Notificaciones va antes que Música.** Música necesita el `NotificationListenerService`, así que se construye primero.
3. **El Sprint 2.1 empieza con un prototipo del `DreamService` en el dispositivo real**, para eliminar cuanto antes el riesgo principal.

### Fase 1 — Base y diseño
**Sprint 1.1 · Configuración inicial**
- [x] Proyecto Gradle (Kotlin DSL, `libs.versions.toml`, wrapper 9.9.2, minSdk 29, compileSdk 37.2, targetSdk 36), `.gitignore`
- [x] `StandbyApp` + `AppContainer`, `AppConfig`
- [x] Tema: paleta AMOLED, 4 acentos, rojo nocturno, Inter (variable) + DM Serif Display (OFL, licencias en `docs/licenses/`)
- [x] `SettingsRepository` (DataStore) con el modelo `UserSettings` (los 10 ajustes del README §7 + fecha y día)
- [x] `MainActivity` con ajustes funcionales y persistentes; `StandbyActivity` en pantalla completa, inmersiva y horizontal, con un reloj real que respeta formato, estilo nocturno y color
- [x] Componentes reutilizables: `SettingsSection`, `SwitchRow`, `OptionRow`, `ActionRow`
- [x] Icono adaptativo (también monocromo)
- Pruebas (2026-11-22): `assembleDebug` ✅ · `testDebugUnitTest` ✅ 6/6 (persistencia, reset, valores por defecto, enum desconocido, formato 12/24 h) · `lintDebug` ✅ 0 errores, 3 avisos aceptados (`allowBackup`, orientación fija, `targetSdk` no es el último; ver D-008 y D-009)
- [x] Revisión de Codex (2026-11-22). Corrigió 4 defectos: inmersivo al reanudar o recuperar foco (`StandbyActivity`), errores de escritura de DataStore registrados en lugar de cerrar la app (`SettingsViewModel`), ticker con precisión de minuto (`StandbyScreen`) y tests deterministas con cobertura de los 10 ajustes. El Tech Lead verificó todo después: `assembleDebug` ✅ · tests 6/6 ✅ · lint 0 errores, 3 avisos aceptados
- [ ] **Pendiente:** verificación manual en el S25 Ultra (abre la app, el ajuste persiste tras cerrarla, Standby a pantalla completa)
- Aceptación: `assembleDebug`, `testDebugUnitTest` y `lintDebug` en verde; la app abre en el dispositivo; un ajuste persiste tras reiniciar.

**Sprint 1.2 · Diseño de la experiencia Standby**
- [x] `StandbyScreen` con `HorizontalPager` (páginas según los ajustes de módulos) e indicador que se desvanece a los 3 s
- [x] Clock View: los 5 estilos, 12/24 h con a. m./p. m. localizado, fecha y día, tamaño adaptable y crossfade
- [x] Hora reactiva (`TimeTickSource` + `rememberCurrentDateTime`): reacciona a cambios de hora y zona horaria, compartida por Clock y Calendar y activa solo con la página visible
- [x] Modelos de dominio definitivos (`MediaInfo`, `CalendarEvent`, `StandbyNotification`), sin Android
- [x] Music, Calendar y Notifications View con estados vacíos; datos de muestra solo en `SampleModuleData.kt` (D-010)
- [x] Iconos vectoriales (5) y `@Preview` en 16:9 y 19.5:9
- Implementado por Codex en 3 rondas. Ronda 1: no compilaba (`minOf` con `TextUnit`) y Calendar no era reactivo a la hora. Ronda 2: lint con 4 errores `NonObservableLocale` y un test tautológico
- Verificación del Tech Lead (2026-11-22): `assembleDebug` ✅ sin avisos de Kotlin · tests 11/11 ✅ · `lintDebug` ✅ 0 errores, 3 avisos aceptados · alcance respetado
- [x] Prueba de navegación en el S25 Ultra: aprobada por el usuario (2026-11-22). **Sprint 1.2 cerrado.**
- Aceptación: experiencia visual completa navegable en el dispositivo.

### Fase 2 — Activación automática
**Sprint 2.1 · Dream + detección de condiciones**
- [x] `DreamComposeHost`: Compose dentro del dream con owners de ciclo de vida, estado guardado y ViewModel propios; reutiliza `StandbyViewModel.Factory`
- [x] `StandbyDreamService` interactivo y a pantalla completa, registrado en el manifest con `res/xml/standby_dream.xml`
- [x] `PowerMonitor` (estado inicial sticky + conectar/desconectar) y `OrientationMonitor` (sensor de gravedad o acelerómetro filtrado; `Unknown` si no hay sensor)
- [x] Dominio: `DeviceOrientation`, `OrientationClassifier` (histéresis de 60°/30°, plano a menos de 20°) y `StandbyConditionEvaluator` (1,5 s para activar, 1 s para desactivar, desconexión inmediata)
- [x] Dream: experiencia completa solo si está activo y en horizontal; si no, solo el reloj, con crossfade (D-011)
- Implementado por Codex en 3 rondas. Ronda 1: no compilaba (llave sin cerrar) y `callbackFlow` sin `awaitClose` en `OrientationMonitor`. Ronda 2: import de test con paquete incorrecto
- Verificación del Tech Lead (2026-11-22): `assembleDebug` ✅ sin avisos de Kotlin · tests 23/23 ✅ · `lintDebug` ✅ 0 errores, 3 avisos aceptados · alcance respetado
- [x] Prueba en el S25 Ultra (2026-11-22): aparece en la lista de salvapantallas y la vista previa funciona. Con la rotación automática desactivada solo muestra el reloj en vertical, como indica D-011; el usuario pidió rotar el contenido (D-012, se hace en el Sprint 2.2). **Sprint 2.1 cerrado.**
- Aceptación: al cargar y apagarse la pantalla aparece Standby; mover el teléfono un poco no provoca parpadeos.

**Sprint 2.2 · Ciclo de vida y alternativas** (alcance según D-012)
- [x] Dream: experiencia completa rotada ±90° (`Modifier.rotatedLandscape`) cuando la ventana está en vertical; el sensor distingue `LandscapeLeft`/`LandscapeRight`, y cambiar de lado no desactiva
- [x] `StandbyConditionMonitor`, compartido por el dream y las Activities; `AutomaticActivationDecider` puro, con re-armado tras salir a mano y tras el cierre automático; `isInitial` en las emisiones
- [x] `autoActivation`: entrada y salida automáticas con la app abierta; en el dream, solo el reloj si está desactivado
- [x] `FLAG_KEEP_SCREEN_ON` según el ajuste, brillo 0.05 con el estilo Night (Activity) e `isScreenBright=false` (dream), restaurados al salir
- [x] Ajuste nuevo `ScreenOffDelay` (Nunca/30 min/1 h/2 h); el temporizador se reinicia al tocar
- [x] Pixel shift: hasta 5 dp cada 3 min, con animación y offset leído en la fase de layout
- [x] Sección Salvapantallas en ajustes: estado desde `Settings.Secure` ("No se pudo comprobar" si no es legible) y botón a `ACTION_DREAM_SETTINGS`, con alternativa `ACTION_DISPLAY_SETTINGS`
- Implementado por Codex en 3 rondas. Ronda 1: no compilaba (imports de `rotatedLandscape`/`constrainWidth`), `resolveActivity` sujeto a la visibilidad de paquetes y fallo de re-armado tras el cierre automático. Ronda 2: aviso de lint `UseOfNonLambdaOffsetOverload`
- Verificación del Tech Lead (2026-11-22): `assembleDebug` ✅ sin avisos de Kotlin · tests 30/30 ✅ · `lintDebug` ✅ 0 errores, 3 avisos aceptados · alcance respetado
- [x] Prueba en el S25 Ultra (2026-11-22): con la app abierta funciona. Con la app cerrada no se activa al cargar; diagnóstico por adb: el dream está bien configurado, pero solo arranca tras el timeout de pantalla (10 min) y el botón de encendido muestra el AOD de Samsung. Se resuelve en el Sprint 2.3 (D-013)
- Aceptación: criterio de la Fase 2 del README, con la rotación automática activada o desactivada.

**Sprint 2.3 · Activación inmediata al cargar con la app cerrada** (D-013)
- [x] `ChargingActivationJobService` + `ChargingActivationScheduler`: job `requiresCharging` persistente; tras disparar, un watchdog periódico (15 min) re-arma al detectar la desconexión (`EXTRA_PLUGGED`); `ChargingActivationDecider` puro
- [x] `StandbyActivationNotifier` (canal de alta importancia, `CATEGORY_STATUS`, full-screen intent) → `StandbyLaunchTrampolineActivity` → `Somnambulator`, con alternativa `StandbyActivity`
- [x] Ajustes: estado y acción para "Notificaciones" y "Notificaciones a pantalla completa"; `StandbyApp` sincroniza el job con `autoActivation`
- Implementado por Codex en 2 rondas (la primera compiló al primer intento). Ronda 1: 5 avisos de lint (`ObsoleteSdkInt`, `UseKtx`)
- Verificación del Tech Lead (2026-11-22): `assembleDebug` ✅ sin avisos de Kotlin · tests 35/35 ✅ · `lintDebug` ✅ 0 errores, 3 avisos aceptados · alcance respetado
- [~] Prueba en el S25 Ultra (2026-11-22): **falla**. Diagnóstico por adb: el job se disparó nada más instalar (USB a la Mac = carga), marcó `fired_this_session=true` sin publicar la notificación, y el watchdog de 15 min (10–25 min reales) no re-arma a tiempo. Ronda 2 enviada a Codex: marcar la sesión solo si se publica, consumir la sesión actual en la sincronización desde la UI, watchdog encadenado cada ~1 min y logs de diagnóstico
- [x] Ronda 2 implementada: `decideAfterNotificationPost` (solo se marca si se publica), `synchronize(consumeCurrentSession)` (`true` solo desde `MainActivity`, `false` en `StandbyApp`), watchdog puntual encadenado (60–120 s) y logs con el tag `StandbyActivation`. Verificación del Tech Lead: `assembleDebug` ✅ · tests 41/41 ✅ · `lintDebug` ✅ 3 avisos aceptados · alcance respetado
- [x] Prueba en el S25 Ultra (2026-11-23): **funciona con la app cerrada**; confirmado por el usuario. La latencia no se midió con logcat (el teléfono estaba apagado al reconectarlo); se podrá medir en una prueba posterior. **Sprint 2.3 cerrado. Fase 2 completada.**
- Aceptación: con la app cerrada y la pantalla bloqueada, al conectar el cargador aparece Standby (el dream) en un tiempo razonable, sin abrir la app.

### Fase 3 — Integraciones Android
**Sprint 3.1 · Notificaciones**
- [x] `StandbyNotificationListener` (eventos en `Dispatchers.IO`) + `NotificationRepository` en memoria (máximo 20, claves ocultas, vaciado al desactivar)
- [x] `NotificationSnapshot` + mapper puro: descarta la app propia, ongoing, resúmenes, servicios en primer plano, media, secretas y vacías; las privadas usan `publicVersion` o "Contenido oculto"; `VISIBILITY_NO_OVERRIDE` se trata como privada
- [x] Nombre e icono de la app (caché LRU de 30) con `<queries>` MAIN/LAUNCHER; ocultar con pulsación larga + acción de accesibilidad
- [x] Fila "Acceso a notificaciones" en ajustes (`ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` con alternativa)
- [x] Notificaciones eliminadas de `SampleModuleData` (D-010)
- Implementado por Codex en 2 rondas. Ronda 1: no compilaba (import de `ApplicationInfo`, constante `@hide` `EXTRA_BUILDER_APPLICATION_INFO`, `distinctUntilChanged` sobre `StateFlow`, parámetro del ViewModel no declarado como propiedad). En esa ronda Codex corrigió además un fallo real: `VISIBILITY_PUBLIC` se clasificaba como privada
- Verificación del Tech Lead (2026-11-23): `assembleDebug` ✅ sin avisos de Kotlin · tests 59/59 ✅ · `lintDebug` ✅ 3 avisos aceptados · alcance respetado · privacidad revisada (sin APIs de persistencia y sin contenido en logs)
- [ ] **Pendiente:** prueba en el S25 Ultra

**Sprint 3.2 · Música**
- [x] `MediaSessionSource`: sesión activa, selección que prioriza reproducción, cambios de sesión/metadatos/PlaybackState y cierre de listeners/callbacks
- [x] Portada, título, artista, app, estado, posición y duración; portada limitada a 512 px
- [x] Controles play/pausa, anterior y siguiente habilitados según `PlaybackState.actions`
- [x] Estados sin sesión, sin permiso y sin metadatos; enlace al acceso a notificaciones
- [x] Selección/mapeo de sesión y cálculo de progreso cubiertos por tests unitarios (añadidos, no ejecutados en este sandbox)
- [x] Datos de música eliminados del uso de ejecución de `SampleModuleData`; conservados solo para previews (D-010)
- [ ] Compilación, tests/lint y prueba en S25 Ultra

**Sprint 3.3 · Calendario**
- [x] `READ_CALENDAR` a demanda desde Settings o Calendar View; estado denegado/permanente y enlace a ajustes de la app
- [x] Consulta de instancias de los próximos siete días en IO; calendarios visibles, eventos no cancelados y `ContentObserver`
- [x] Reconsulta al cambiar el día o la zona horaria; liberación del observer al cerrar el Flow
- [x] Próximo evento, lista, estado vacío y estados de permiso
- [x] Mapeo de eventos normales, de día completo y multi-día con tests unitarios (añadidos, no ejecutados en este sandbox)
- [x] Datos de calendario eliminados del uso de ejecución de `SampleModuleData`; conservados solo para previews (D-010)
- [ ] Compilación, tests/lint y prueba en S25 Ultra
- Aceptación: las tres integraciones con datos reales.

### Fase 4 — Personalización
**Sprint 4.1**
- [x] Ajustes reflejados en Activity y Dream: estilo/formato del reloj, acento, modo Night, módulos, fecha y día
- [x] El acento se aplica a los módulos y el modo Night conserva el rojo y el brillo reducido
- [x] Restablecer configuración conserva el diálogo de confirmación y llama a `SettingsRepository.reset()`
- [ ] Compilación, tests/lint y verificación en S25 Ultra

**Sprint 4.2**
- [x] D-005 aprobada: LRCLIB opt-in desactivado por defecto, sin scraping ni dependencias nuevas
- [x] Modelo puro de letras, parser LRC (marcas múltiples, offset, metadatos, líneas vacías) e índice activo con tests unitarios
- [x] `LyricsProvider`, `NoLyricsProvider`, LRCLIB con `/get` y respaldo `/search`, timeout/cancelación y caché LRU de 20 pistas solo en memoria
- [x] Ajuste persistente `lyricsEnabled` (false por defecto), fila de privacidad en Ajustes e inclusión en reset
- [x] INTERNET declarado; consulta solo con opt-in, pista elegible y página Música visible o destino del gesto
- [x] Vista sincronizada y texto plano desplazables, línea activa centrada/resaltada, estados alternativos y transición crossfade; preview de muestra
- [ ] `assembleDebug`, tests unitarios y `lintDebug` (sandbox sin Gradle); prueba en S25 Ultra pendiente

**Sprint 4.3 · Pulido de la vista de Música y letras** (D-017)
- [x] Cabecera compacta con miniatura redondeada (60–68 dp) a la izquierda de título, artista y app reproductora; tiempos transcurrido/total (`m:ss` y `h:mm:ss` si ≥1 h) a ambos lados de la barra
- [x] Barra de progreso tipo onda en `Canvas` con huella determinista por canción detrás de `WaveformAmplitudes` (sin `RECORD_AUDIO`), thumb circular y pulso animado solo reproduciendo y con la página visible
- [x] Persistencia en memoria del modo letra en `StandbyViewModel` al cambiar de pista (muestra carga, sin letra, instrumental o error dentro del panel de letra sin perder la preferencia)
- [x] Karaoke carácter a carácter en dominio puro (`KaraokeTiming.kt`) con pesos fonéticos, curva bell, tope de 0,45 s/carácter y soporte enhanced LRC (`<mm:ss.xx>`) en `LrcParser`; render progresivo eficiente con smoothstep y brillo breve (~75 ms) solo en la línea activa
- [x] Acento configurable exclusivo del reloj (`Theme.kt`): Música usa blanco/grises neutros y mantiene rojo en estilo nocturno
- [x] Fondo desenfocado compatible con API 29 (`BlurredArtworkCache` fuera del hilo principal y cacheado por pista, `Modifier.blur` adicional en API 31+, scrim negro 60 %, crossfade al cambiar de pista; negro AMOLED sin portada o en nocturno)
- [x] Controles anterior / play-pausa / siguiente centrados horizontalmente con play-pausa principal más grande
- [x] Ronda 2: centrado vertical exacto de la línea activa en `SyncedLyricsPanel` (offset calculado con el tamaño real medido del ítem, `contentPadding` de medio viewport para centrar también primera y última línea, re-centrado al cambiar la altura del ítem o del panel) y restauración del modo portada con carátula grande a la izquierda (`Artwork` + metadatos, onda y controles a la derecha), manteniendo la miniatura compacta solo en el modo letra con crossfade suave
- Verificación Ronda 2 (2026-12-15): `assembleDebug` ✅ sin avisos `w:` de Kotlin · `testDebugUnitTest` ✅ 97/97 (4 nuevos de centrado de letras) · `lintDebug` ✅ 0 errores, 0 avisos nuevos (7 preexistentes de manifest/dependencias)
- [ ] **Pendiente:** prueba visual y de fluidez en el S25 Ultra

### Fase 5 — Pruebas y optimización
- [ ] 5.1 Matriz funcional del README → lista de casos preparada en `docs/TEST_MATRIX.md`; **pendiente** ejecución en el S25 Ultra
- [~] 5.2 Mediciones del Tech Lead por adb en el S25 Ultra (2026-12-15, build debug, 120 Hz, `gfxinfo`/`meminfo`/`top`):
  - Reloj Flotante: ~120 fps continuos y ~26 % de CPU mientras se ve. **Problema**
  - Música reproduciendo: ~95 fps y ~20 % de CPU (onda + karaoke); aceptable mientras se ve
  - Fotos y Widgets: ~0 % de CPU en reposo; 0–2,5 % de frames lentos (Widgets: 13–14 ms en transiciones, por encima del presupuesto de 8,3 ms a 120 Hz, aceptable en debug)
  - Memoria: 270–350 MB PSS, mayoría búferes de ventana a 1440p; GPU 33 MB; sin indicios de fuga al cambiar de página
  - Revisión de código: con la pantalla en negro (7.6A) las páginas siguen "visibles" y se animan bajo la capa negra toda la noche. **Problema**
  - Ronda de optimización enviada a Antigravity (rama `sprint/5.2-performance`): nada visible en negro, reloj Flotante y pulso de la onda a ~30 fps
  - Ronda de optimización (Antigravity) verificada: 231/231 tests, lint limpio. Medición posterior en el S25 Ultra: reloj Flotante **~32 fps y ~15 % de CPU** (antes ~120 fps y ~26 %), 0 frames lentos
  - **Hallazgo:** el sensor de luz del S25 Ultra (STK33F11, bajo la pantalla) no baja de **~4 lux** al taparlo con la mano con Standby encendido (escalones de ~1 lux: 2,97 / 3,98 / 5,00…). Con los umbrales actuales (< 1 lux para el apagado a oscuras, < 3 lux para el modo nocturno automático) el apagado a oscuras no se activa en la prueba y el modo nocturno queda al límite. Pendiente: leer el sensor en una habitación realmente a oscuras y recalibrar
  - Pendiente: tamaños de pantalla y API 29 (sin dispositivo/emulador disponible)

### Fase 6 — Entrega
**Sprint 6.1 · Preparación de la entrega** (D-018)
- [x] Build release con R8 (`isMinifyEnabled = true`, `isShrinkResources = true`, `app/proguard-rules.pro` mínimo para los enums persistidos en DataStore) y firma opcional desde `keystore.properties` fuera del repo + plantilla `keystore.properties.example`
- [x] Eliminado el aviso de lint `DataExtractionRules`: `res/xml/data_extraction_rules.xml` excluye todo de `cloud-backup` y `device-transfer`, acompañado de `android:allowBackup="false"` y `android:fullBackupContent="false"` (API 29–30)
- [x] Instrucciones de compilación, instalación (incluidos "ajustes restringidos" de Android 13+ / One UI), salvapantallas, tabla real de permisos, funciones disponibles y limitaciones conocidas en `README.md`
- [x] Matriz de pruebas manuales (Fase 5.1) creada en `docs/TEST_MATRIX.md`
- Verificación (2026-12-15): `assembleDebug` ✅ (36 MB) · `assembleRelease` ✅ con R8 (2,9 MB sin firmar) · sin avisos `w:` de Kotlin ni avisos de R8 · `testDebugUnitTest` ✅ 97/97 · `lintDebug` ✅ 0 errores, 6 avisos preexistentes (eliminado `DataExtractionRules`)

---

### Fase 7 — Paridad con StandBy de iOS
Objetivo: acercar la experiencia a StandBy de iPhone. Orden aprobado por el usuario el 2026-12-15 (impacto frente a esfuerzo). Cada sprint en su rama `sprint/7.x-*`.

**Sprint 7.1 · Modo nocturno automático + próxima alarma** (D-019)
- [x] Sensor de luz ambiental (`AmbientLightMonitor`, `Sensor.TYPE_LIGHT`, `SENSOR_DELAY_NORMAL`, `callbackFlow` con `awaitClose`) + evaluador puro `NightModeEvaluator` (<3 lux durante ≥5 s para entrar, >15 lux durante ≥3 s para salir, filtro exponencial continuo de 500 ms); activa la apariencia nocturna roja (con transición de 600 ms y brillo reducido) en `StandbyActivity` y `StandbyDreamService` sin cambiar el estilo guardado, escuchando solo con Standby visible; ajuste `autoNightMode` (por defecto `true`, deshabilitado si no hay sensor)
- [x] Próxima alarma (`NextAlarmSource` con `AlarmManager.nextAlarmClock` + `ACTION_NEXT_ALARM_CLOCK_CHANGED` sin permisos nuevos) + dominio puro (`NextAlarm`, regla de 24 h y formato 12/24 h con "mañana"); indicador discreto con icono `ic_alarm` bajo la fecha en todos los estilos del reloj y ajuste `showNextAlarm` (por defecto `true`)
- Verificación (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · sin avisos `w:` de Kotlin ni avisos de R8 · `testDebugUnitTest` ✅ 111/111 (14 nuevos: 9 `NightModeEvaluatorTest`, 5 `NextAlarmFormatterTest`, más cobertura de `autoNightMode` y `showNextAlarm` en `SettingsRepositoryTest`) · `lintDebug` ✅ 0 errores, 0 avisos nuevos (6 avisos preexistentes de manifest/dependencias)
- [ ] **Pendiente:** prueba en el S25 Ultra
- Aceptación: en una habitación oscura cambia a rojo en pocos segundos sin parpadeos y vuelve al encender la luz; la alarma programada aparece y se actualiza al cambiarla.

**Sprint 7.2 · Página de widgets (dos pilas)** (D-020)
- [x] Página nueva `StandbyPage.Widgets` colocada la primera en `HorizontalPager` (abriendo siempre en `StandbyPage.Clock`) con ajuste `showWidgets` (por defecto `true`) y dos pilas independientes (`VerticalPager` en tarjetas redondeadas de 32 dp) con indicador vertical de puntos (~2 s) y rotación inteligente opcional (`widgetAutoRotate`, 60 s desfasados, pausa al interactuar)
- [x] Cinco widgets autónomos con soporte de modo nocturno rojo, acento exclusivo del reloj analógico y acciones de accesibilidad (`CustomAccessibilityAction` + resúmenes `contentDescription`): reloj analógico (`Canvas`, segundero opcional desactivado por defecto), calendario compacto (hoy/mañana, permiso a demanda), clima (Open-Meteo opt-in `weatherEnabled=false`, ciudad geocodificada o `ACCESS_COARSE_LOCATION` redondeado a 2 decimales, °C/°F, caché en memoria con refresco cada 30 min solo visible y respaldo offline con hora), batería del teléfono (`ACTION_BATTERY_CHANGED` con `awaitClose`, sin Bluetooth) y próxima alarma (ventana de 24 h reutilizando Sprint 7.1)
- [x] Configuración de pilas izquierda/derecha en Ajustes (activar/desactivar y reordenar con botones subir/bajar accesibles), persistencia robusta por nombres de `WidgetType` separados por comas, reglas `-keep` en `app/proguard-rules.pro` para `WidgetType` y `TemperatureUnit`, suscripción de fuentes con `SharingStarted.WhileSubscribed(0)` solo mientras están visibles, y `@Preview` de la página (normal y nocturna) y de cada widget
- Verificación (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · sin avisos `w:` de Kotlin ni avisos de R8 · `testDebugUnitTest` ✅ 132/132 (21 nuevos: `WidgetStackCodecTest`, `WeatherMapperTest`, `WeatherRepositoryTest`, `BatteryStatusMapperTest`, `AnalogClockAnglesTest`, `WidgetCalendarFilterTest`, más nuevos casos en `VisiblePagesTest`, `NextAlarmFormatterTest` y `SettingsRepositoryTest`) · `lintDebug` ✅ 0 errores, 0 avisos nuevos (6 avisos preexistentes de manifest/dependencias)
- [ ] **Pendiente:** prueba en el S25 Ultra

**Sprint 7.3 · Relojes solar y flotante + cambio de estilo y color** (D-021)
- [x] Estilo "Solar": degradado y halo según la posición real del sol (`SolarCalculator` puro, NOAA), con la ubicación guardada del clima o aproximación por zona horaria; recalculado como máximo una vez por minuto y sustituido por negro AMOLED en modo nocturno
- [x] Estilo "Flotante": cifras grandes redondeadas (Fredoka, OFL) con deriva suave por cifra en `graphicsLayer` (sin recomposición por frame), detenida fuera de pantalla y con "Quitar animaciones" (`AnimationScaleMonitor`)
- [x] Deslizar en vertical sobre el reloj cambia de estilo (`VerticalPager` con indicador de puntos), como en iOS; pulsación larga abre el selector de color (12 acentos) con acciones de accesibilidad
- Ronda 1 (Antigravity), verificación del Tech Lead (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · `lintDebug` ✅ 0 errores, 6 avisos preexistentes · `testDebugUnitTest` ❌ 147/148: falla `SolarCalculatorTest.solarPaletteFor_transitionsContinuouslyAcrossEntireDayWithoutJumps` (salto de 17 en R en 5 min al anochecer, ~22:00 en Madrid en junio; el tramo `DuskViolet → SunsetRose` abarca solo 6° de elevación). Ronda 2 enviada a Antigravity
- [x] Ronda 2 (Antigravity, delegada por el Tech Lead con `agy --print`; el plugin 2.0.0 no es compatible con `agy` 1.5.31): tramos de amanecer y anochecer ampliados (noche profunda desde −18°, violeta→rosa de −10° a 3,5°, etc.) sin cambiar ningún color; 3 tests nuevos de continuidad (Oslo en verano, Madrid en invierno, ecuador en equinoccio) con los umbrales originales. Solo tocó `SolarCalculator.kt` y `SolarCalculatorTest.kt`
- Verificación del Tech Lead (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · `testDebugUnitTest` ✅ 151/151 · `lintDebug` ✅ 0 errores, 6 avisos preexistentes
- [x] Prueba en el S25 Ultra (2026-12-15): aprobada por el usuario. **Sprint 7.3 cerrado.**

**Sprint 7.4 · Página de Fotos**
- Diseño aprobado por el usuario (2026-12-15): fotos elegidas con el selector de Android (hasta 50, sin permisos, permiso persistente por URI), pase cada 30 s con fundido, hora abajo a la izquierda, noche casi negra con la hora en roja. Sin "fotos destacadas" (Android no las expone) ni álbumes automáticos (exigirían `READ_MEDIA_IMAGES`). Diseño: `docs/superpowers/specs/2026-12-15-photos-page-design.md` · Plan (6 tareas): `docs/superpowers/plans/2026-12-15-photos-page.md`
- [x] Implementación (Antigravity, 1 ronda, las 6 tareas del plan con TDD): `PhotoSelection` (lista, `PhotoRotation`, `photoTargetSize`), ajustes `showPhotos`/`photoUris`, `PhotoAccess` (permisos persistentes, límite del selector), `PhotoDecoder` (`ImageDecoder` reducido al tamaño de pantalla), sección Fotos en Ajustes, `PhotosView` (30 s, fundido 1,2 s, toque = siguiente, noche al 92 %, estado vacío) y README/TEST_MATRIX. Alcance respetado; sin permisos ni dependencias nuevas
- Verificación del Tech Lead (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · `testDebugUnitTest` ✅ 166/166 (15 nuevos) · `lintDebug` ✅ 0 errores, 6 avisos preexistentes · revisado: sin URIs en logs, bitmaps liberados al ocultar la página, una sola foto no se recarga
- [ ] **Pendiente:** prueba en el S25 Ultra

**Sprint 7.5 · Actividades en curso** (D-023)
- Diseño y plan aprobados (2026-12-15): `docs/superpowers/specs/2026-12-15-live-activities-design.md` · `docs/superpowers/plans/2026-12-15-live-activities.md`
- [x] Ronda 1 (Antigravity, 5 tareas): `LiveActivityClassifier` puro, `LiveActivityRepository` en memoria (máx. 5, ocultar por huella), extracción de cronómetro/progreso/categoría/`FLAG_PROMOTED_ONGOING`, `LiveActivityActionInvoker` (PendingIntent solo en memoria), `LiveActivityOverlay` a pantalla completa sobre el pager (Activity y Dream, iconos de app, noche en rojo), ajuste `showLiveActivities` y README/TEST_MATRIX. Verificación: 190/190 tests, lint limpio
- [x] Ronda 2 (fallo de diseño del Tech Lead): la barra de progreso sola ya no basta, porque las copias de seguridad y descargas que corren mientras carga taparían el reloj. Cuentan `FLAG_PROMOTED_ONGOING`, cronómetro, categoría navegación/cronómetro o Maps; categorías de fondo (`progress`, `service`, `sys`…) excluidas salvo promovidas. Acciones con `ALLOW_IF_VISIBLE` en API 36
- Verificación del Tech Lead (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · `testDebugUnitTest` ✅ 195/195 (29 nuevos) · `lintDebug` ✅ 0 errores, 6 avisos preexistentes · alcance respetado en ambas rondas
- [~] Prueba en el S25 Ultra (2026-12-15): el temporizador del Reloj de Samsung **no aparecía**. Diagnóstico por adb (`dumpsys notification --noredact`, filtrado al paquete del Reloj): Samsung no usa `showChronometer` ni Live Updates, sino extras propios de la Now Bar (`android.ongoingActivityNoti.*`) con la cuenta atrás dentro de una `RemoteViews`
- [x] Ronda 3 (Antigravity, rama `sprint/7.5.1-samsung-nowbar`): `android.ongoingActivityNoti.style` cuenta como actividad (también apps de terceros en la Now Bar), título/texto de respaldo `nowbarPrimaryInfo`/`secondaryInfo` con las mismas reglas de privacidad, y `RemoteChronometerReader` que aplica la `RemoteViews` fuera de pantalla para leer `base`/`isCountDown` del `Chronometer`. Verificación del Tech Lead: `assembleDebug` ✅ · `assembleRelease` ✅ · tests 202/202 (7 nuevos) · `lintDebug` ✅ 6 avisos preexistentes
- [x] El usuario confirma que funciona en el S25 Ultra (2026-12-15)
- [ ] **Pendiente:** comprobar el estado en pausa del temporizador de Samsung, Maps navegando y la app de pedidos

**Sprint 7.6 · Apagado nocturno + widgets de otras apps** (dividido en 7.6A y 7.6B)

**Sprint 7.6A · Apagado a oscuras** (D-024)
- Diseño y plan aprobados (2026-12-15): `docs/superpowers/specs/2026-12-15-dark-screen-off-design.md` · `docs/superpowers/plans/2026-12-15-dark-screen-off.md`
- [x] Implementación (Antigravity, 1 ronda, 5 tareas): `DarkScreenStateMachine` y `MotionWakeDetector` puros, `MotionMonitor` (acelerómetro solo con la pantalla en negro), `darkScreenFlow` en `StandbyViewModel` (luz compartida con el modo nocturno automático sin doble listener; despertar por toque, movimiento o actividad nueva/cambiada), capa negra con fundido de 600 ms que consume el toque, brillo 0 en Activity e `isScreenBright = false` en el Dream, ajuste `darkScreenOff`, README/TEST_MATRIX
- Verificación del Tech Lead (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · `testDebugUnitTest` ✅ 220/220 (18 nuevos) · `lintDebug` ✅ 6 avisos preexistentes · sin permisos ni dependencias nuevas
- [ ] **Pendiente:** prueba en el S25 Ultra y ajuste de umbrales (1 lux / 60 s, 10 s, 0,6 m/s²)

**Sprint 7.6B · Widgets de otras apps** (D-025)
- Diseño y plan aprobados (2026-12-15, "con los widgets de Samsung"): `docs/superpowers/specs/2026-12-15-app-widgets-design.md` · `docs/superpowers/plans/2026-12-15-app-widgets.md`
- [x] Implementación (Antigravity, 1 ronda, 5 tareas): `HostedWidgets` puro (ids, límite de 4, Samsung primero), `StandbyAppWidgetHost` (`HOST_ID = 7601`, escucha solo con la página de widgets visible y en `STARTED`, en Activity y Dream), selector propio con vistas previas, alta con bind y configuración desde `MainActivity` liberando ids en cada cancelación, gestión (quitar, reordenar, limpieza de proveedores desinstalados, liberación al restablecer), `HostedWidgetCard` con `AndroidView` y scrim nocturno al 85 % con la hora en rojo, README/TEST_MATRIX
- Verificación del Tech Lead (2026-12-15): `assembleDebug` ✅ · `assembleRelease` ✅ con R8 · `testDebugUnitTest` ✅ 228/228 (8 nuevos) · `lintDebug` ✅ 6 avisos preexistentes · sin permisos ni dependencias nuevas
- [ ] **Pendiente:** prueba en el S25 Ultra con widgets de Samsung (Tiempo, Calendario, Samsung Health…), incluido el salvapantallas

---

## Problemas abiertos
- (Proceso) El sandbox de Codex no puede ejecutar Gradle (bloqueos en `~/.gradle` y sockets locales). Mientras siga así, el Tech Lead ejecuta la compilación, las pruebas y lint tras cada entrega.
- Android Studio 2025.2.2 podría no sincronizar con AGP 9.5. Gradle por línea de comandos funciona; si Studio falla al abrir el proyecto, hay que actualizarlo.
- El APK debug pesa ~36 MB (sin R8); el APK release con R8 y reducción de recursos baja a ~2,9 MB (resuelto en Sprint 6.1).
