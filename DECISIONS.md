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

## D-005 · Letras opcionales mediante LRCLIB — 2026-12-15 (aprobada por el usuario)

- **Decisión:** se integra LRCLIB como proveedor opt-in, desactivado por defecto. Solo se hacen peticiones HTTP con el ajuste activo, una canción con título y artista, y la página Música visible o como destino del gesto. Si lo activa, se envían título, artista, álbum y duración a `lrclib.net`; la búsqueda se cancela al cambiar de pista o salir de la página.
- Se prefieren las letras sincronizadas; se usan las planas cuando no hay LRC válido. Un resultado instrumental se representa como estado propio. `/api/get` 404 significa que no hay letras; otros fallos recurren a `/api/search`, que solo acepta resultados a ±3 s de duración. Cada petición tiene timeout de 5 s y `User-Agent: Standby/<versionName> (https://github.com/SooyAldahir/standbyFront)`.
- Los resultados positivos y negativos se guardan solo en una caché LRU en memoria de hasta 20 canciones. No se persisten ni se registran títulos, artistas ni letras. El parser LRC aplica `[offset:]`, ordena las marcas y limita a cero los tiempos negativos.
- **Alternativas descartadas:** scraping y lectura de datos privados de otras apps (prohibidos); `.lrc` locales (se difieren); nuevas dependencias HTTP (se usa `HttpURLConnection` y `org.json`).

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
- **Decisión:** se permite un único archivo `presentation/standby/sample/SampleModuleData.kt`, marcado como TEMPORAL, que alimenta esas tres vistas mientras no existan sus integraciones. Cada sprint de la Fase 3 (3.1 notificaciones, 3.2 música, 3.3 calendario) elimina la parte de ejecución correspondiente.
- Los modelos de dominio no dependen de Android. Portadas e iconos (`ImageBitmap`) viajan en el estado de UI, no en el dominio.
- **Actualización — 2026-12-15:** tras conectar las integraciones reales, `SampleModuleData.kt` se conserva únicamente como fuente de `@Preview` para Music y Calendar. Notificaciones no usa muestras.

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

## D-014 · Sesiones multimedia y progreso visible — 2026-12-15

- **Contexto:** Music View lee sesiones de otras apps mediante el permiso especial ya usado por notificaciones. Las sesiones, metadatos y portadas solo son necesarios durante Standby.
- **Decisión:** `MediaSessionSource` registra el listener de sesiones y callbacks de controladores dentro de `callbackFlow`; se desregistran en `awaitClose`. Se prioriza una sesión que esté reproduciendo. Las portadas se decodifican/escalan a un máximo de 512 px y el avance de posición se actualiza a 1 Hz solo mientras Music View está visible.
- **Descartado:** servicio multimedia permanente, almacenamiento de metadatos o dependencia de imágenes externa.

## D-015 · Consulta y permisos del calendario — 2026-12-15

- **Contexto:** Calendar View debe consultar únicamente los próximos siete días cuando el módulo está visible y autorizado.
- **Decisión:** `CalendarDataSource` observa `CalendarContract.CONTENT_URI` y consulta `Instances` en IO; limita los resultados a calendarios visibles y excluye eventos cancelados. El permiso se pide desde Settings o Calendar View. `START_DAY`/`END_DAY` convierten eventos de día completo a medianoche local y se conservan como `Instant` en el dominio.
- El registro persistente guarda solamente si ya se solicitó `READ_CALENDAR`, para distinguir el rechazo inicial del rechazo permanente. No se guarda ningún contenido de eventos.
- **Descartado:** consultar eventos sin permiso o persistir títulos/detalles.

## D-016 · Aplicación de acento en Standby — 2026-12-15

- **Contexto:** el tema/acento ya coloreaba el reloj, pero no los módulos Music y Calendar.
- **Decisión:** `StandbyTheme` recibe `UserSettings` en Activity y Dream y asigna el acento a los colores primarios de todos los módulos. El estilo Night conserva su rojo en toda la experiencia. En Activity, `keepScreenOn` controla el flag de ventana; en Dream se combina con Night mediante `DreamService.setScreenBright`, la capacidad del sistema para permitir que la pantalla se atenúe. El diálogo existente de restablecimiento sigue usando `SettingsRepository.reset()`.

## D-017 · Pulido de Música y letras (Sprint 4.3) — 2026-12-15

- **Contexto:** tras probar Música y letras en el S25 Ultra, el usuario pidió una cabecera más compacta con tiempos, barra de progreso en forma de onda, letras persistentes estilo karaoke, acento limitado solo al reloj y fondo desenfocado a partir de la portada sin romper la compatibilidad con API 29 ni añadir permisos ni dependencias.
- **Decisión:**
  1. **Onda decorativa determinista sin acceso al audio:** Android exige `RECORD_AUDIO` para leer la salida de audio de otras apps mediante `Visualizer(0)`. Para respetar la privacidad y no pedir permisos de micrófono, se introduce la interfaz `WaveformAmplitudes` con `DeterministicWaveformAmplitudes` (semilla = título + artista), que genera una huella única por canción y pulsa suavemente solo mientras se reproduce con la página visible. La interfaz permite enchufar una fuente real en el futuro sin cambiar la UI.
  2. **Reparto fonético de tiempos para karaoke:** en dominio puro (`KaraokeTiming.kt`) cada línea reparte tiempos monótonos por carácter con pesos fonéticos (vocales 1,36; diptongos 1,18; `y` 1,12; sonoras `l/m/n/r/ñ` 0,92; otras consonantes 0,72; espacios y puntuación 0,60) modulados por una curva *bell* (`1 − 0,10·sin(π·pos)`). El fin de línea se calcula como el inicio de la siguiente menos 150 ms y se limita a 0,45 s/carácter para que las pausas instrumentales no estiren el texto. `LrcParser` amplía el soporte a marcas por palabra `<mm:ss.xx>` (enhanced LRC) como anclas manteniendo la compatibilidad con LRC estándar.
  3. **Acento solo en el reloj (actualiza D-016):** el color de acento elegido en ajustes se aplica únicamente a `ClockView`. `StandbyTheme` vuelve a usar blanco/grises neutros para los demás módulos (incluida Música), manteniendo la excepción del estilo `Night`, que sigue renderizando toda la experiencia en rojo.
  4. **Fondo desenfocado compatible con API 29:** `Modifier.blur` solo está disponible en API 31+. `BlurredArtworkCache` reduce la portada fuera del hilo principal (`Dispatchers.Default`) hasta ~28 px con `Bitmap.scale(..., filter = true)` de `core-ktx` y la cachea en memoria por pista (LRU de 8). En UI se escala con filtrado bilineal de alta calidad (`FilterQuality.High`), `Modifier.blur` adicional en API 31+ y un scrim negro al 60 % con `Crossfade`. Sin portada o en modo `Night`, el fondo es negro AMOLED puro.
- **Descartado:** solicitar `RECORD_AUDIO` para `Visualizer`; añadir `Palette`, `Coil` o `RenderScript` (obsoleto); persistir la preferencia de modo letra en DataStore (se mantiene en memoria en `StandbyViewModel`).

## D-018 · Build release con R8, firma local opcional y reglas de extracción de datos (Sprint 6.1) — 2026-12-15

- **Contexto:** preparar el artefacto de entrega reduciendo el tamaño del APK (~36 MB en debug), permitiendo firmar localmente sin exponer secretos en el repositorio y eliminando el aviso de lint `DataExtractionRules` sin relajar la política de no respaldo por privacidad.
- **Decisión:**
  1. **R8 y reglas mínimas (`app/proguard-rules.pro`):** el tipo `release` activa `isMinifyEnabled = true` y `isShrinkResources = true` con `proguard-android-optimize.txt`. Los componentes declarados en el manifest (`Activities`, `DreamService`, `NotificationListenerService`, `JobService`, `Application`) ya son conservados automáticamente por AAPT2/R8, y los ViewModels usan `viewModelFactory` explícita sin reflexión. Solo se añaden reglas `-keep` para los cuatro enums persistidos por `.name` en DataStore (`ClockStyle`, `ThemeOption`, `TimeFormat`, `ScreenOffDelay`), garantizando compatibilidad de preferencias guardadas entre compilaciones debug y release.
  2. **Firma release fuera del repositorio:** `app/build.gradle.kts` lee `keystore.properties` (ignorado por `.gitignore` junto con `*.jks`/`*.keystore`) solo si existe y contiene `storeFile`, `storePassword`, `keyAlias` y `keyPassword`. Si no existe, `assembleRelease` sigue compilando sin error generando un APK sin firmar (`app-release-unsigned.apk`). Se incluye `keystore.properties.example` como plantilla sin valores reales.
  3. **Exclusión explícita de copias de seguridad:** para mantener la privacidad sin avisos de lint en `minSdk 29` / `targetSdk 36`, se añade `res/xml/data_extraction_rules.xml` excluyendo todos los dominios (`root`, `file`, `database`, `sharedpref`, `external`) de `cloud-backup` y `device-transfer` (API 31+), junto con `android:allowBackup="false"` y `android:fullBackupContent="false"` (API 29–30).
- **Descartado:** firmar release con el keystore de debug; guardar credenciales o keystores en el repositorio; añadir reglas `-keep` genéricas sobre todo `dev.standby.**`; habilitar backup parcial de preferencias.

## D-019 · Modo nocturno automático por luz ambiental y próxima alarma (Sprint 7.1) — 2026-12-15

- **Contexto:** acercar la experiencia a StandBy de iOS cambiando automáticamente toda la interfaz a tonos rojos y brillo reducido cuando la habitación queda a oscuras, y mostrando la próxima alarma junto al reloj sin añadir permisos ni dependencias.
- **Decisión:**
  1. **Umbrales, filtrado e histéresis del sensor de luz (`NightModeEvaluator`):** `AmbientLightMonitor` escucha `Sensor.TYPE_LIGHT` con `SENSOR_DELAY_NORMAL` dentro de un `callbackFlow` con `awaitClose`, únicamente mientras Standby está visible (`WhileSubscribed(0)`), y desactivado si el usuario deshabilita `autoNightMode` o ya tiene elegido `ClockStyle.Night`. Como `TYPE_LIGHT` es un sensor *on-change* (puede emitir una sola lectura tras un cambio de luz y permanecer en silencio), `NightModeEvaluator` aplica un filtro exponencial continuo (`tau = 500 ms`) que suaviza picos breves y converge hacia la última lectura sostenida. Entra en modo nocturno cuando la luz filtrada permanece por debajo de **3 lux durante ≥ 5 s** y sale cuando supera **15 lux durante ≥ 3 s** (banda de histéresis 3–15 lux para evitar parpadeos). Al arrancar comienza inactivo (`false`) y decide tras completar la primera ventana.
  2. **Apariencia sin alterar preferencias:** cuando el modo nocturno automático está activo, `StandbyTheme` propaga `LocalStandbyNightMode = true` con una transición de color suave de **600 ms** en reloj, música, calendario, notificaciones, letras y fondo (fondo negro puro y brillo reducido en `StandbyActivity` y `StandbyDreamService`), conservando intacto el `ClockStyle` elegido por el usuario. Si el dispositivo no dispone de sensor de luz, el ajuste aparece deshabilitado indicando su indisponibilidad.
  3. **Próxima alarma con ventana de 24 h (`NextAlarmSource` + `NextAlarmFormatter`):** se consulta `AlarmManager.nextAlarmClock` y se escucha dinámicamente `AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED` en un `callbackFlow` con `awaitClose`, sin permisos adicionales. En dominio puro, la alarma se muestra solo cuando falta estrictamente más de `0 ms` y como máximo **24 horas** (`1 ms..86 400 000 ms`), respetando el formato 12/24 h del reloj y prefijando la etiqueta «mañana» cuando corresponde al día siguiente. Se muestra de forma discreta bajo la fecha con el icono `ic_alarm` y el color secundario del reloj (rojo en modo noche), controlable mediante el ajuste `showNextAlarm` (activo por defecto).
- **Descartado:** cambiar el `ClockStyle` guardado en DataStore al oscurecerse la habitación; usar una media móvil discreta por número fijo de muestras (se atascaría en sensores *on-change* que emiten un único evento); mostrar alarmas a más de 24 h (ensucia el reloj de mesita); sondear `AlarmManager` periódicamente en lugar de escuchar el broadcast del sistema.

## D-020 · Página de widgets, clima opt-in con Open-Meteo y batería solo del teléfono (Sprint 7.2) — 2026-12-15

- **Contexto:** añadir la vista principal de StandBy de iOS con dos pilas independientes de widgets (reloj analógico pequeño, calendario, clima, batería y próxima alarma) manteniendo la política de cero dependencias nuevas, privacidad local y mínimo consumo cuando la vista no está visible.
- **Decisión:**
  1. **Clima opt-in con Open-Meteo (`weatherEnabled = false` por defecto):** al enviar coordenadas aproximadas a `api.open-meteo.com`, el clima nace desactivado con aviso explícito de privacidad en ajustes. `OpenMeteoClient` usa `HttpURLConnection` (timeouts de 5 s, `Dispatchers.IO`, cancelable, mismo `User-Agent` que LRCLIB) y `org.json`, sin claves ni dependencias HTTP. `WeatherRepository` mantiene el último pronóstico en memoria y refresca cada **30 min** únicamente mientras la página Widgets está visible (`SharingStarted.WhileSubscribed(0)`), o al volver si el dato supera los 30 min; ante fallo de red conserva el último dato conocido junto a su hora de actualización.
  2. **Ciudad geocodificada frente a ubicación aproximada y redondeo de coordenadas:** por defecto el usuario introduce una ciudad en ajustes, que se geocodifica una sola vez con `geocoding-api.open-meteo.com` (`count=1&language=es`) guardando en DataStore únicamente el nombre y las coordenadas **redondeadas a 2 decimales** (~1,1 km). La opción «Usar ubicación aproximada» pide `ACCESS_COARSE_LOCATION` a demanda y consulta `LocationManager` (`getCurrentLocation` en API 30+, `getLastKnownLocation` de red/pasivo en API 29) sin activar actualizaciones continuas ni Play Services, redondeando también a 2 decimales; si falta permiso o ubicación, vuelve automáticamente a la ciudad guardada.
  3. **Persistencia de las pilas y R8:** cada pila (`leftWidgetStack`, `rightWidgetStack`) se guarda en DataStore como lista de nombres de `WidgetType` separados por comas (p. ej. `Clock,NextAlarm,Battery`). El parseo (`parseWidgetStack`) ignora nombres desconocidos o vacíos y elimina duplicados conservando el orden; una cadena vacía explícita representa una pila vaciada por el usuario (muestra un estado vacío discreto), mientras que la ausencia de clave usa las pilas por defecto. Se añaden reglas `-keep enum` en `app/proguard-rules.pro` para `WidgetType` y `TemperatureUnit` (continuando D-018).
  4. **Batería solo del teléfono (sin dispositivos Bluetooth):** `BatteryMonitor` observa el broadcast sticky `ACTION_BATTERY_CHANGED` en un `callbackFlow` con `awaitClose` y mapea porcentaje y fuente de carga (`EXTRA_PLUGGED`/`EXTRA_STATUS`) sin permisos adicionales. Se excluyen auriculares, relojes y accesorios Bluetooth porque exigirían el permiso runtime `BLUETOOTH_CONNECT` (Android 12+) y dependen de metadatos específicos de cada perfil/fabricante.
- **Descartado:** activar el clima por defecto o enviar coordenadas exactas sin redondear; usar Google Play Services (`FusedLocationProviderClient`) o Retrofit/OkHttp; persistir pronósticos en disco; solicitar `ACCESS_FINE_LOCATION` o `BLUETOOTH_CONNECT`.

## D-021 · Relojes Solar y Flotante, cambio de estilo por gesto y paleta de 12 acentos (Sprint 7.3) — 2026-12-15

- **Contexto:** acercar los estilos de reloj a StandBy de iOS sin dependencias nuevas ni permisos nuevos, y sin coste de batería apreciable en uso nocturno prolongado.
- **Decisión:**
  1. **Gestos como en iOS:** deslizar en vertical sobre el reloj recorre los estilos (`VerticalPager`, persistido al asentarse la página); la pulsación larga abre el selector de color. Sustituye a la idea inicial de "deslizar hacia arriba para cambiar el color". El estilo `Night` queda fuera del ciclo y del selector (es rojo fijo).
  2. **Solar:** posición del sol calculada localmente (algoritmo NOAA en `domain/`, testeado). Coordenadas: las de la ciudad guardada del clima si existen; si no, longitud aproximada por la zona horaria. No pide ubicación ni hace red. Paleta oscurecida para AMOLED, recalculada como máximo una vez por minuto.
  3. **Flotante:** fuente Fredoka variable (OFL, ~160 KB, licencia en `docs/licenses/`). La animación solo escribe en `graphicsLayer`, se detiene si la página no es visible, fuera de `STARTED` o con la escala de animaciones a 0.
  4. **Acentos:** `ThemeOption` pasa de 4 a 12 valores; los nombres existentes (`Mono`, `Amber`, `Ice`, `Mint`) se conservan, así que las preferencias guardadas siguen siendo válidas (regla `-keep` de D-018).
- **Descartado:** pedir ubicación para el estilo Solar; animar el Flotante con estado leído en composición; un selector de color dentro de Ajustes solamente.

## D-022 · Página de Fotos con el selector del sistema y permisos persistentes por URI (Sprint 7.4) — 2026-12-15

- **Contexto:** replicar la vista de fotos de StandBy de iOS sin permisos amplios de almacenamiento ni dependencias de imágenes.
- **Decisión:** el usuario elige hasta 50 fotos con `PickMultipleVisualMedia` (sin permisos); se guarda en DataStore solo la lista de URIs y se toma `takePersistableUriPermission` por URI, liberándolo al sustituir la selección, al quitar todas o al restablecer. Decodificación con `ImageDecoder` reducida para cubrir la pantalla (lado largo ≤ 2560 px, nunca ampliada) y bitmaps hardware; en memoria solo la foto actual y la siguiente, y nada con la página oculta. Pase cada 30 s, fundido de 1,2 s, orden aleatorio sin repetir hasta agotar la lista; de noche, scrim negro al 92 % y hora en rojo. Módulo opt-in (`showPhotos = false`), situado entre Reloj y Música.
- **Descartado:** "fotos destacadas" (Android no expone una selección curada a terceros); álbum automático vía MediaStore (exige `READ_MEDIA_IMAGES`/acceso parcial en Android 14+); Google Fotos (sin API local); Coil/Glide (prohibidas por AGENTS.md).

## D-023 · Actividades en curso a partir de notificaciones fijas con señales estándar (Sprint 7.5) — 2026-12-15

- **Contexto:** equivalente a las Live Activities de StandBy en iOS sin permisos nuevos, reutilizando `StandbyNotificationListener`.
- **Decisión:** una notificación fija es actividad si es `FLAG_PROMOTED_ONGOING` (Live Updates de Android 16), o si no pertenece a una categoría de fondo (`progress`, `service`, `sys`, `transport`, `status`, `err`, `recommendation`) y trae cronómetro, categoría navegación/cronómetro o es Google Maps. Se muestra en un overlay a pantalla completa sobre el pager; ocultar guarda una huella y solo reaparece si cambia. Contenido y `PendingIntent` de las acciones solo en memoria; acciones enviadas con `ALLOW_IF_VISIBLE` (API 36) / `ALLOWED` (API 34–35). Repositorio propio con `enabled` independiente de la página de Notificaciones.
- **Descartado:** contar cualquier barra de progreso (copias de seguridad y descargas nocturnas taparían el reloj); lista blanca de paquetes como base (frágil; solo si una app clave lo necesita tras la prueba); renderizar las `RemoteViews` de cada app.

## D-024 · Apagado a oscuras con negro puro y despertar por movimiento (Sprint 7.6A) — 2026-12-15

- **Contexto:** que el teléfono no ilumine la habitación de noche y vuelva al moverlo, como StandBy en iOS.
- **Decisión:** con < 1 lux durante 60 s, capa negra por encima de todo y brillo 0 (Activity) / `isScreenBright = false` (Dream), manteniendo la pantalla encendida; en AMOLED los píxeles negros están apagados. Despierta 10 s en rojo con movimiento (acelerómetro, > 0,6 m/s² en 2 muestras, solo suscrito en negro), toque o actividad nueva/cambiada; > 15 lux durante 3 s despierta del todo. Lógica en una máquina de estados pura; la luz se comparte con el modo nocturno automático. Ajuste `darkScreenOff` (por defecto activado).
- **Descartado:** apagar el panel y despertar con `ACQUIRE_CAUSES_WAKEUP` (obsoleto, poco fiable en One UI y sale del salvapantallas); `TYPE_SIGNIFICANT_MOTION` (no detecta golpes en la mesita).

## D-025 · Widgets de otras apps con `AppWidgetHost` propio (Sprint 7.6B) — 2026-12-15

- **Contexto:** mostrar en las pilas widgets de otras apps, sobre todo de Samsung, sin permisos runtime nuevos.
- **Decisión:** `AppWidgetHost` con `HOST_ID = 7601`, que escucha solo con la página de widgets visible y en `STARTED`. Selector propio con `getInstalledProviders()` (Samsung primero), alta con `bindAppWidgetIdIfAllowed`/`ACTION_APPWIDGET_BIND` y configuración del proveedor; todo id no usado se libera. Ids guardados por pila en DataStore, al final de cada pila y reordenables entre sí; máximo 4. De noche, scrim al 85 % y la hora en rojo, porque el contenido ajeno no se puede teñir.
- **Descartado:** `ACTION_APPWIDGET_PICK` del sistema (pobre en One UI); mezclar el orden con los widgets propios (complejidad sin beneficio claro); imitar los widgets de Samsung con widgets propios (sin acceso a sus datos).

