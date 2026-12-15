# Arquitectura técnica — Standby (Fase 0)

Fecha: 2026-11-22 · Estado: aprobada (D-001, D-007).

## 1. Estado actual del repositorio

El repositorio solo contiene la especificación (`README.md`). No hay proyecto Gradle, código ni recursos. Todo lo descrito aquí es diseño.

Entorno local detectado:

| Herramienta | Estado |
|---|---|
| Android Studio | 2026.2.2 (actualizado el 2026-11-22), JBR 25 |
| Android SDK | `~/Library/Android/sdk` (platforms 31/34/35/36, build-tools 35.0.0 y 36.1.0) |
| JDK del sistema | Temurin 25. Para Gradle se usa el JBR de Android Studio |
| `adb` / `ANDROID_HOME` | No están en el `PATH`. Añadir `~/Library/Android/sdk/platform-tools` |

## 2. Viabilidad

| Funcionalidad | Viabilidad | Comentario |
|---|---|---|
| Reloj y estilos | Alta | Solo UI |
| Activación automática (carga + horizontal) | **Media** | Android bloquea abrir actividades desde segundo plano. Se resuelve con `DreamService` (ver §6.1) |
| Música: metadatos y controles | Alta | `MediaSessionManager`; requiere acceso a notificaciones |
| Letras | **Baja/condicional** | No hay API del sistema. Solo con un proveedor externo opcional |
| Calendario | Alta | `CalendarContract.Instances` + `READ_CALENDAR` |
| Notificaciones | Alta | `NotificationListenerService`, con permiso concedido a mano por el usuario |
| Brillo nocturno / apagado | Media | Depende del fabricante y de la pantalla |

Conclusión: el proyecto es viable. El único punto delicado es la activación automática, que se resuelve usando el salvapantallas del sistema en lugar de pelear con las restricciones de segundo plano.

## 3. Arquitectura propuesta

Un solo módulo `:app`. Capas separadas por paquete. Inyección manual de dependencias.

```
┌──────────────────────── presentation ────────────────────────┐
│ MainActivity (ajustes)   StandbyActivity   StandbyDreamService │
│        │                       └──────┬──────┘                 │
│ SettingsScreen/VM              StandbyScreen (HorizontalPager) │
│                       Clock · Music · Calendar · Notifications │
└───────────────────────────────┬───────────────────────────────┘
                                │ StateFlow
┌──────────── data (repos) ─────▼──────────┐   ┌──── domain ────┐
│ SettingsRepository (DataStore)           │   │ modelos        │
│ MediaRepository   CalendarRepository     │◄──┤ StandbyCondition│
│ NotificationRepository  LyricsRepository │   │ Evaluator, LRC │
└───────────────────────────────┬──────────┘   └────────────────┘
                                │
┌────────────────────────── platform ─────────────────────────────┐
│ StandbyNotificationListener · MediaSessionSource · PowerMonitor │
│ OrientationMonitor · CalendarDataSource · PermissionStatus      │
└─────────────────────────────────────────────────────────────────┘
```

Puntos clave:

- **Dos contenedores para una sola UI.** `StandbyScreen` se usa tanto en `StandbyActivity` (activación manual, o automática cuando la app ya está abierta) como en `StandbyDreamService` (activación automática por el sistema). El `DreamService` necesita un `LifecycleOwner`, un `SavedStateRegistryOwner` y un `ViewModelStoreOwner` propios para alojar Compose. Se crea un helper pequeño para eso.
- **Lógica de activación pura.** `StandbyConditionEvaluator` (en `domain`) recibe `Flow<Boolean>` de carga y `Flow<Orientation>` y emite `shouldBeActive` con *debounce* (p. ej. 1,5 s) e histéresis. Así se puede testear con JUnit sin dispositivo.
- **Repositorios con `Flow`.** Cada fuente se activa solo mientras haya colectores (`callbackFlow` + `stateIn(WhileSubscribed(5_000))`), de modo que al salir de Standby se liberan los recursos solos.
- **Notificaciones en memoria.** El listener publica en un `StateFlow<List<StandbyNotification>>` dentro de `NotificationRepository` (singleton en `AppContainer`), con un tope de N elementos. Nada se escribe en disco.
- **Letras desacopladas.** `interface LyricsProvider { suspend fun find(track): Lyrics? }`. `LyricsRepository` elige `NoLyricsProvider` o LRCLIB según el ajuste opt-in (ver §6.3).
- **Clima preparado, no implementado.** Basta con un hueco opcional en el layout de `ClockView`. No se crea ninguna interfaz vacía.

## 4. Estructura de carpetas

```
standBy/
├── AGENTS.md  CLAUDE.md  README.md  PROGRESS.md  DECISIONS.md
├── docs/ARCHITECTURE.md
├── settings.gradle.kts  build.gradle.kts  gradle.properties
├── gradle/libs.versions.toml
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/ (values/strings.xml, font/, drawable/ iconos vectoriales, xml/standby_dream.xml)
        │   └── java/dev/standby/
        │       ├── StandbyApp.kt            # Application + AppContainer
        │       ├── AppConfig.kt             # nombre, constantes
        │       ├── domain/
        │       │   ├── model/               # ClockStyle, ThemeOption, MediaInfo, CalendarEvent,
        │       │   │                        # StandbyNotification, Lyrics, LyricsTrack, UserSettings
        │       │   ├── StandbyConditionEvaluator.kt
        │       │   └── LrcParser.kt
        │       ├── data/
        │       │   ├── settings/SettingsRepository.kt
        │       │   ├── media/MediaRepository.kt
        │       │   ├── calendar/CalendarRepository.kt
        │       │   ├── notifications/NotificationRepository.kt
        │       │   └── lyrics/LyricsProvider.kt, NoLyricsProvider.kt,
        │       │       LrclibLyricsProvider.kt, LyricsRepository.kt
        │       ├── platform/
        │       │   ├── dream/StandbyDreamService.kt, DreamComposeHost.kt
        │       │   ├── notifications/StandbyNotificationListener.kt
        │       │   ├── media/MediaSessionSource.kt
        │       │   ├── calendar/CalendarDataSource.kt
        │       │   ├── device/PowerMonitor.kt, OrientationMonitor.kt
        │       │   └── permissions/PermissionStatus.kt
        │       └── presentation/
        │           ├── theme/               # Color, Type, Theme (AMOLED, rojo nocturno)
        │           ├── components/          # piezas reutilizables
        │           ├── settings/            # MainActivity, SettingsScreen, SettingsViewModel
        │           └── standby/
        │               ├── StandbyActivity.kt, StandbyScreen.kt, StandbyViewModel.kt
        │               ├── clock/  music/  calendar/  notifications/
        ├── test/java/dev/standby/           # JUnit: evaluator, LRC, formatos de hora
        └── androidTest/java/dev/standby/    # Compose UI tests mínimos
```

`dev.standby` es un nombre provisional del paquete. Se puede cambiar antes del Sprint 1.1.

## 5. Dependencias

Las versiones exactas se fijan en `libs.versions.toml` en el Sprint 1.1, usando la última estable de cada una.

| Dependencia | Uso |
|---|---|
| Android Gradle Plugin + Kotlin 2.x + plugin `org.jetbrains.kotlin.plugin.compose` | Build y compilador de Compose |
| `androidx.core:core-ktx` | Utilidades del SDK |
| `androidx.activity:activity-compose` | `setContent`, permisos en tiempo de ejecución |
| `androidx.compose:compose-bom` → `ui`, `foundation`, `material3`, `ui-tooling-preview` (+ `ui-tooling` solo en debug) | UI; `HorizontalPager` viene en `foundation` |
| `androidx.lifecycle:lifecycle-runtime-compose`, `lifecycle-viewmodel-compose` | `collectAsStateWithLifecycle`, ViewModel |
| `androidx.datastore:datastore-preferences` | Preferencias |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | Coroutines/Flow |
| **Test:** `junit`, `kotlinx-coroutines-test`, `androidx.test.ext:junit`, `androidx.compose.ui:ui-test-junit4` | Pruebas |

Descartadas a propósito (detalle en `DECISIONS.md`):
- **Media3:** para controlar sesiones *externas* basta `android.media.session.MediaController`.
- **Hilt:** el grafo es pequeño y `AppContainer` es suficiente.
- **Navigation Compose:** solo hay dos pantallas, cada una en su propia Activity; las vistas Standby usan un pager.
- **Coil:** las portadas llegan como `Bitmap` en `MediaMetadata`. Si solo llega una URI, se decodifica con `ContentResolver`.
- **material-icons-extended:** pesa varios MB. Se copian como vectores XML los ~6 iconos necesarios.
- **Fuentes:** se incluyen 2 o 3 fuentes OFL en `res/font` (sin red), en lugar de usar fuentes descargables.

## 6. Limitaciones técnicas

### 6.1 Activación automática (la crítica)

- Desde Android 10, una app **no puede abrir una Activity desde segundo plano**, salvo excepciones (permiso `SYSTEM_ALERT_WINDOW`, *full-screen intent*, etc.).
- `ACTION_POWER_CONNECTED` es un broadcast implícito: desde Android 8 **no llega a receivers declarados en el manifest**. Solo funciona con un receiver registrado en tiempo de ejecución, es decir, con el proceso vivo.
- Detectar la orientación sin una Activity visible exige escuchar el acelerómetro desde un servicio en primer plano. Eso contradice el requisito de "sin servicios permanentes", y Android 12+ además restringe arrancar servicios en primer plano desde segundo plano.
- `USE_FULL_SCREEN_INTENT`: en Android 14+ queda limitado a apps de alarma/llamadas y el usuario debe concederlo a mano.

**Solución propuesta: `DreamService` (salvapantallas del sistema).**
El usuario elige "Standby" como salvapantallas y "Cuándo iniciar: Mientras se carga" en *Ajustes → Pantalla → Salvapantallas*. Es el sistema quien lo lanza al cargar y apagarse la pantalla: sin servicios propios, sin permisos especiales y respetando todas las restricciones.

- Dentro del dream se detecta la orientación (configuración + sensor, solo mientras está activo). En horizontal se muestra la experiencia completa; en vertical, un reloj simple o se termina el dream (configurable).
- `isInteractive = true` permite gestos (pager, controles de música) sin que el dream se cierre al tocar.
- Complemento cuando la app está en primer plano: `StandbyActivity` y `MainActivity` observan carga y orientación y entran o salen de Standby solas.
- Activación manual: botón en la app. Opcional: un *tile* de Ajustes rápidos (`TileService`), barato y útil.
- La app detecta si el dream está configurado y abre `Settings.ACTION_DREAM_SETTINGS` con instrucciones.

**Dispositivo de referencia: Galaxy S25 Ultra (SM-S938B, One UI).** One UI conserva el salvapantallas en *Ajustes → Pantalla → Salvapantallas* (la ruta exacta puede variar según la versión de One UI). Hay que verificarlo en el dispositivo al inicio del Sprint 2.1. Además, Samsung tiene su propio *Always On Display*, que es independiente y no interfiere.

**Limitaciones que quedan:**
- Algunas capas de fabricante ocultan o eliminan el salvapantallas (varias versiones de MIUI/HyperOS y algunas de One UI). Plan B documentado: `SYSTEM_ALERT_WINDOW` concedido por el usuario + un servicio ligero mientras se carga. Solo se implementa si el dispositivo real del usuario lo necesita.
- El dream no arranca si la pantalla nunca se apaga sola (tiempo de espera de pantalla muy largo).
- Si la rotación automática está bloqueada, la "orientación" vendrá del sensor, no de la configuración.

### 6.2 Reproducción multimedia

- `MediaSessionManager.getActiveSessions(component)` **exige que el `NotificationListenerService` de la app esté habilitado**. Música y notificaciones comparten, por tanto, el mismo permiso.
- La calidad de los metadatos depende de cada app: algunas no envían portada, duración o posición, y algunas sesiones (YouTube en el navegador) son incompletas. La UI debe tolerar cualquier campo `null`.
- El progreso se calcula a partir de `PlaybackState.position + (now - lastPositionUpdateTime) * speed`, con un tick local de 1 s solo mientras la vista está visible.
- Para mostrar nombre e icono de la app reproductora, Android 11+ aplica *package visibility*. Se resuelve declarando `<queries>` con intent `MAIN/LAUNCHER`, sin `QUERY_ALL_PACKAGES`.

### 6.3 Letras

- No existe API del sistema para letras. `MediaMetadata` no tiene una clave estándar de letras, y Spotify y YouTube Music no las exponen a terceros.
- Extraerlas de otras apps o hacer scraping está excluido por la especificación.
- Opción viable más sencilla: **LRCLIB** (API pública y gratuita, sin clave). El usuario aprobó el **opt-in desactivado por defecto** el 2026-12-15. Si lo activa, se declara `INTERNET` y se envían título, artista, álbum y duración a `lrclib.net`; no se hacen peticiones HTTP hasta que Música esté visible o vaya a serlo. Se prefiere LRC válido, con respaldo a texto plano e instrumental como estado propio. `/api/get` 404 es ausencia de letras; ante otros fallos se busca por título/artista y se acepta solo una duración a ±3 s. Las conexiones tienen timeout de 5 s y se cancelan al cambiar de pista o dejar la página.
- Los resultados positivos y negativos se mantienen en una caché LRU en memoria de hasta 20 canciones; no se persisten ni registran metadatos de pistas. Se usa `HttpURLConnection` y `org.json` del SDK, sin dependencia HTTP adicional. La cobertura y los derechos del catálogo dependen de LRCLIB.
- Alternativa sin red: leer archivos `.lrc` locales elegidos por el usuario.
- La v1 funciona perfectamente sin letras (portada, artista y título).

### 6.4 Notificaciones

- El acceso lo concede el usuario en *Ajustes → Acceso a notificaciones*. No hay diálogo en tiempo de ejecución.
- **Android 13+ "ajustes restringidos":** si el APK se instala por *sideload* (descargado y abierto con el instalador), Android bloquea ese acceso hasta que el usuario active *Info de la app → ⋮ → Permitir ajustes restringidos*. Instalar con `adb install` no tiene este problema. Hay que documentarlo en las instrucciones de instalación.
- **Android 15+:** el sistema oculta a los listeners el contenido sensible (códigos OTP).
- Se respeta `Notification.visibility`: para `PRIVATE` se usa `publicVersion` o solo el nombre de la app; `SECRET` no se muestra.
- Se filtran las notificaciones `ongoing`, las de grupo resumen y las de media (estas ya aparecen en Music View).
- "Ocultar" significa ocultarla en Standby (lista local en memoria). No se descarta la notificación del sistema, salvo que más adelante se decida usar `cancelNotification`.

### 6.5 Pantalla y brillo

- `FLAG_KEEP_SCREEN_ON` solo mientras Standby está activo y la opción está habilitada. El dream mantiene la pantalla encendida por sí mismo.
- Brillo nocturno: `window.attributes.screenBrightness` en la Activity y `setScreenBright(false)` en el dream. El brillo mínimo real varía según el panel.
- **Quemado en AMOLED:** un reloj estático durante horas puede marcar la pantalla. Se mitiga con un desplazamiento sutil del contenido (*pixel shift*) cada pocos minutos y con fondo negro puro.
- Apagado tras X minutos: en la Activity basta con quitar el flag; en el dream, con `finish()`.

## 7. Permisos

| Permiso / declaración | Tipo | Cuándo se pide |
|---|---|---|
| `BIND_DREAM_SERVICE` (en `<service>` del dream) | Del sistema | Nunca se pide; el usuario elige el salvapantallas |
| `BIND_NOTIFICATION_LISTENER_SERVICE` (en `<service>`) | Acceso especial | Al activar Notificaciones o Música, mediante un enlace a Ajustes |
| `READ_CALENDAR` | Runtime (peligroso) | Al activar Calendario |
| `<queries>` MAIN/LAUNCHER | Visibilidad de paquetes | Implícito |
| `INTERNET` | Normal | Declarado para LRCLIB; solo se usa con el ajuste de letras activado y Música visible o como destino del gesto |
| `SYSTEM_ALERT_WINDOW` | — | Descartado (D-012) |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Al activar `autoActivation` (D-013) |
| `USE_FULL_SCREEN_INTENT` | Acceso especial (API 34+) | El usuario lo concede en Ajustes, mediante un botón en la app (D-013) |
| `RECEIVE_BOOT_COMPLETED` | Normal | Implícito, para el job persistente (D-013) |

No se necesitan: `WAKE_LOCK`, `FOREGROUND_SERVICE*`, `QUERY_ALL_PACKAGES`.

## 8. Riesgos y alternativas

| Riesgo | Prob. | Impacto | Mitigación / alternativa |
|---|---|---|---|
| El fabricante oculta el salvapantallas | Media | Alto | Probar en el dispositivo real en el Sprint 2.1. Plan B: `SYSTEM_ALERT_WINDOW` + receiver de carga |
| Compose dentro de `DreamService` (lifecycle) | Media | Medio | Helper `DreamComposeHost` con owners propios. Validarlo con un prototipo al inicio del Sprint 2.1 |
| Activaciones repetidas por movimiento | Media | Medio | Debounce + histéresis en el evaluador, cubiertos con tests |
| Acceso a notificaciones bloqueado por "ajustes restringidos" | Alta (sideload) | Medio | Instalar con `adb` y documentar el paso manual |
| Metadatos de música incompletos | Alta | Bajo | Estados de reserva en la UI para cada campo |
| Sin fuente de letras viable o aceptable | Alta | Bajo | Las letras son opcionales; existe la interfaz `LyricsProvider` |
| Quemado AMOLED | Media | Medio | Pixel shift, fondo negro y opción de apagado |
| Recomposiciones por el tick del reloj | Media | Bajo | Tick por minuto (por segundo solo si el estilo muestra segundos), estado aislado en el composable del reloj |
| Daemons de Gradle con un JBR antiguo tras actualizar Studio (`Failed to exec spawn helper`) | Media | Bajo | `./gradlew --stop` y reintentar |
