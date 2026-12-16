# Actividades en curso (Sprint 7.5) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Mostrar a pantalla completa en Standby los temporizadores, la navegación de Maps y los pedidos en curso a partir de sus notificaciones fijas.

**Architecture:** El `StandbyNotificationListener` existente extrae campos extra de la notificación; un clasificador puro en `domain/` decide si es actividad y la mapea a `LiveActivity`; `LiveActivityRepository` (memoria) la publica como `StateFlow`; un overlay en `StandbyScreen` la muestra encima del pager. Los `PendingIntent` de los botones viven solo en `platform/`.

**Tech Stack:** Kotlin, Jetpack Compose, Coroutines/Flow, `NotificationListenerService`, JUnit.

**Spec:** `docs/superpowers/specs/2026-12-15-live-activities-design.md`

## Global Constraints

- Sin permisos ni dependencias nuevas. Contenido de notificaciones solo en memoria; nada de contenido en logs.
- `minSdk 29`; `FLAG_PROMOTED_ONGOING` y `EXTRA_SHORT_CRITICAL_TEXT` solo con `SDK_INT >= 36`; `setPendingIntentBackgroundActivityStartMode` solo con `SDK_INT >= 34`.
- Máximo 5 actividades; tick del contador 1 s y solo con el overlay visible.
- `showLiveActivities = true` por defecto (clave `show_live_activities`).
- Paquete de Maps: `com.google.android.apps.maps`.
- Textos en español en `strings.xml`. Nada de `catch` vacíos.
- Cada tarea termina con `./gradlew assembleDebug testDebugUnitTest lintDebug` en verde (JAVA_HOME del JBR de Android Studio); la última añade `assembleRelease`. Sin commits.

## Review Focus

- Notificación fija sin señales de actividad (VPN, carga, sincronización): nunca se muestra (Task 1 `plainOngoing_isNotActivity`).
- Notificación de música con sesión multimedia y progreso: no es actividad (Task 1 `media_isNotActivity`).
- Notificación privada: usa la versión pública o "Contenido oculto", nunca el texto privado (Task 1 `private_usesPublicVersion`).
- Cuenta atrás que llega a 0 sin que la app quite la notificación: muestra 0:00, nunca negativo (Task 1 `countdown_neverNegative`).
- Ocultar y que la misma actividad sin cambios no reaparezca, pero sí al cambiar (Task 2 `hidden_reappearsOnlyWhenFingerprintChanges`).

---

### Task 1: Modelo y clasificador puros

**Files:**
- Create: `app/src/main/java/dev/standby/domain/model/LiveActivity.kt`
- Create: `app/src/main/java/dev/standby/domain/LiveActivityClassifier.kt`
- Modify: `app/src/main/java/dev/standby/domain/model/NotificationSnapshot.kt`
- Test: `app/src/test/java/dev/standby/domain/LiveActivityClassifierTest.kt`

**Interfaces:**
- Produces:
  - En `NotificationSnapshot`, campos nuevos con valor por defecto (para no romper tests existentes): `category: String? = null`, `showChronometer: Boolean = false`, `chronometerCountDown: Boolean = false`, `whenEpochMillis: Long = 0L`, `progress: Int = 0`, `progressMax: Int = 0`, `progressIndeterminate: Boolean = false`, `isPromotedOngoing: Boolean = false`, `shortCriticalText: String? = null`, `actionLabels: List<String> = emptyList()`.
  - `enum class LiveActivityKind { Timer, Navigation, Delivery, Other }`
  - `data class LiveTimer(val baseEpochMillis: Long, val countDown: Boolean)`
  - `data class LiveProgress(val current: Int, val max: Int, val indeterminate: Boolean)` con `val fraction: Float?` (`null` si indeterminado o `max <= 0`, si no `current/max` acotado a 0..1).
  - `data class LiveActivityAction(val index: Int, val label: String)`
  - `data class LiveActivity(val key: String, val packageName: String, val appName: String, val kind: LiveActivityKind, val title: String?, val text: String?, val shortCriticalText: String?, val timer: LiveTimer?, val progress: LiveProgress?, val actions: List<LiveActivityAction>, val postedAt: Instant)` con `val fingerprint: String` (título, texto, progreso, timer).
  - `object LiveActivityClassifier { fun map(snapshot: NotificationSnapshot, appName: String, ownPackageName: String, hiddenContent: String): LiveActivity? }`
  - `fun liveTimerDisplayMillis(timer: LiveTimer, nowMillis: Long): Long` — cuenta atrás: `max(0, base - now)`; cronómetro: `max(0, now - base)`.
  - `fun formatLiveTimer(millis: Long): String` — `m:ss` por debajo de 1 h, `h:mm:ss` desde 1 h.

- [ ] **Step 1: Failing tests** (helper `snapshot(...)` con `isOngoing = true`, `visibility = Public`)

```kotlin
@Test fun countdownTimer_isTimer() { val a = map(snapshot(showChronometer = true, chronometerCountDown = true, whenEpochMillis = 90_000)); assertEquals(LiveActivityKind.Timer, a!!.kind); assertEquals(LiveTimer(90_000, true), a.timer) }
@Test fun mapsNavigation_byCategoryOrPackage() { assertEquals(LiveActivityKind.Navigation, map(snapshot(category = "navigation"))!!.kind); assertEquals(LiveActivityKind.Navigation, map(snapshot(packageName = "com.google.android.apps.maps", progressMax = 100, progress = 10))!!.kind) }
@Test fun deliveryProgress_isDelivery() { val a = map(snapshot(progress = 2, progressMax = 4)); assertEquals(LiveActivityKind.Delivery, a!!.kind); assertEquals(0.5f, a.progress!!.fraction) }
@Test fun promotedOngoingWithoutSignals_isOther() { assertEquals(LiveActivityKind.Other, map(snapshot(isPromotedOngoing = true))!!.kind) }
@Test fun plainOngoing_isNotActivity() { assertNull(map(snapshot(title = "VPN activa"))) }
@Test fun notOngoing_isNotActivity() { assertNull(map(snapshot(isOngoing = false, showChronometer = true))) }
@Test fun media_isNotActivity() { assertNull(map(snapshot(hasMediaSession = true, progress = 1, progressMax = 10))) }
@Test fun ownPackage_andSecret_areIgnored() { assertNull(map(snapshot(packageName = OWN, showChronometer = true))); assertNull(map(snapshot(visibility = NotificationVisibility.Secret, showChronometer = true))) }
@Test fun private_usesPublicVersion() { val a = map(snapshot(visibility = NotificationVisibility.Private, title = "Pedido de Ana", showChronometer = true, hasPublicVersion = true, publicTitle = "Pedido en camino")); assertEquals("Pedido en camino", a!!.title) }
@Test fun privateWithoutPublic_hidesContent() { val a = map(snapshot(visibility = NotificationVisibility.Private, title = "x", text = "y", showChronometer = true)); assertNull(a!!.title); assertEquals(HIDDEN, a.text) }
@Test fun actions_keepLabelsAndIndexes() { val a = map(snapshot(showChronometer = true, actionLabels = listOf("Pausar", " ", "Parar"))); assertEquals(listOf(LiveActivityAction(0, "Pausar"), LiveActivityAction(2, "Parar")), a!!.actions) }
@Test fun indeterminateProgress_hasNullFraction() { assertNull(map(snapshot(progressIndeterminate = true))!!.progress!!.fraction) }
@Test fun countdown_neverNegative() { assertEquals(0L, liveTimerDisplayMillis(LiveTimer(1_000, true), 5_000)) }
@Test fun stopwatch_countsUp() { assertEquals(4_000L, liveTimerDisplayMillis(LiveTimer(1_000, false), 5_000)) }
@Test fun format_minutesAndHours() { assertEquals("4:05", formatLiveTimer(245_000)); assertEquals("1:02:03", formatLiveTimer(3_723_000)) }
@Test fun fingerprint_changesWithProgress() { assertNotEquals(map(snapshot(progress = 1, progressMax = 4))!!.fingerprint, map(snapshot(progress = 2, progressMax = 4))!!.fingerprint) }
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "dev.standby.domain.LiveActivityClassifierTest"` → FAIL.
- [ ] **Step 3:** Implementar. Reutilizar las reglas de privacidad y límites de texto de `NotificationMapper` (extraer a funciones internas compartidas si evita duplicar; sin cambiar su comportamiento: `NotificationMapperTest` debe seguir en verde). Un timer solo existe si `showChronometer && whenEpochMillis > 0`.
- [ ] **Step 4:** Tests → PASS (incluido `NotificationMapperTest`).

### Task 2: Repositorio en memoria y ajuste

**Files:**
- Create: `app/src/main/java/dev/standby/data/notifications/LiveActivityRepository.kt`
- Modify: `UserSettings.kt`, `SettingsRepository.kt`, `StandbyApp.kt` (`AppContainer.liveActivityRepository`; `setEnabled(settings.showLiveActivities)` junto al de notificaciones)
- Test: `app/src/test/java/dev/standby/data/notifications/LiveActivityRepositoryTest.kt`, `SettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: `LiveActivity` (Task 1).
- Produces: `class LiveActivityRepository` con `val activities: StateFlow<List<LiveActivity>>` (visibles: no ocultas, más reciente primero, máx. 5), `val enabled: StateFlow<Boolean>`, `fun setEnabled(Boolean)` (al desactivar vacía todo), `fun upsert(LiveActivity)`, `fun replaceAll(List<LiveActivity>)`, `fun remove(key: String)`, `fun hide(key: String)` (guarda la huella actual), `fun clear()`. `UserSettings.showLiveActivities: Boolean = true`, `SettingsRepository.setShowLiveActivities(Boolean)`.

- [ ] **Step 1: Failing tests:** `upsert_ordersNewestFirstAndCapsAtFive`; `remove_dropsActivity`; `hidden_reappearsOnlyWhenFingerprintChanges` (ocultar → upsert igual sigue oculta → upsert con otro texto vuelve a aparecer); `disable_clearsEverything`; en `SettingsRepositoryTest`: `liveActivities_defaultTrue_persistsAndResets`.
- [ ] **Step 2:** FAIL. **Step 3:** Implementar siguiendo el estilo de `NotificationRepository` (lock + `MutableStateFlow`). **Step 4:** PASS.

### Task 3: Listener, extracción y acciones

**Files:**
- Modify: `app/src/main/java/dev/standby/platform/notifications/NotificationSnapshotExtractor.kt`, `StandbyNotificationListener.kt`
- Create: `app/src/main/java/dev/standby/platform/notifications/LiveActivityActionInvoker.kt`
- Modify: `StandbyApp.kt` (`AppContainer.liveActivityActionInvoker`)

**Interfaces:**
- Consumes: `LiveActivityClassifier.map`, `LiveActivityRepository` (Tasks 1–2).
- Produces: `class LiveActivityActionInvoker` con `fun register(key: String, actions: Array<Notification.Action>?)`, `fun unregister(key: String)`, `fun clear()`, `fun invoke(key: String, index: Int): Boolean`.

- [ ] **Step 1:** El extractor rellena los campos nuevos (`category`, `EXTRA_SHOW_CHRONOMETER`, `EXTRA_CHRONOMETER_COUNT_DOWN`, `when`, `EXTRA_PROGRESS*`, `FLAG_PROMOTED_ONGOING` y `EXTRA_SHORT_CRITICAL_TEXT` en API 36, `actions[].title`).
- [ ] **Step 2:** El listener procesa cada evento si **cualquiera** de los dos repositorios está habilitado y alimenta a cada uno solo si está habilitado; en `onListenerConnected`/resincronización hace `replaceAll` también para actividades; al quitar una notificación hace `remove` + `unregister`; al desconectar, `clear` en ambos y en el invoker. Mantener el procesamiento en `Dispatchers.IO` como hoy.
- [ ] **Step 3:** `invoke`: `PendingIntent.send()` del índice exacto; en API 34+ con `ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()`; `PendingIntent.CanceledException` → `false` con log sin contenido.
- [ ] **Step 4:** `assembleDebug testDebugUnitTest lintDebug` en verde (atención a `NewApi`).

### Task 4: Overlay de actividades

**Files:**
- Create: `app/src/main/java/dev/standby/presentation/standby/activities/LiveActivityOverlay.kt`
- Modify: `StandbyScreen.kt`, `StandbyViewModel.kt`, `StandbyActivity.kt`, `StandbyDreamService.kt`, `StandbyPreviews.kt`, `SettingsScreen.kt`, `SettingsViewModel.kt`, `strings.xml`

**Interfaces:**
- Consumes: `LiveActivityRepository.activities`, `hide`, `LiveActivityActionInvoker.invoke`, `liveTimerDisplayMillis`, `formatLiveTimer`, `LocalStandbyNightMode`, `NightRed`/`NightRedDim`.
- Produces: `@Composable fun LiveActivityOverlay(activities: List<LiveActivity>, isVisible: Boolean, onHide: (key: String) -> Unit, onAction: (key: String, index: Int) -> Unit, modifier: Modifier = Modifier, nowOverride: Long? = null)`; en `StandbyScreen` parámetros `liveActivities: List<LiveActivity> = emptyList()`, `onHideLiveActivity: (String) -> Unit = {}`, `onLiveActivityAction: (String, Int) -> Unit = {}`.

- [ ] **Step 1:** Overlay a pantalla completa sobre el `HorizontalPager` (fondo negro opaco, entrada/salida con fundido de 300 ms) solo cuando `activities` no está vacía; el pager no se recompone ni pierde su página. `VerticalPager` si hay varias, con puntos como en el reloj. Contenido: icono + nombre de la app arriba; título; contador grande (`formatLiveTimer`, tick de 1 s solo con `isVisible`, 0:00 con parpadeo suave al llegar a 0 en cuenta atrás) o barra de progreso (indeterminada si `fraction == null`); `shortCriticalText` y texto; botones con el `label` original (máx. 3).
- [ ] **Step 2:** Deslizar hacia abajo (umbral ~25 % de la altura) llama a `onHide(key)`; acción de accesibilidad "Ocultar actividad" y botones accesibles.
- [ ] **Step 3:** Noche: textos en `NightRed`/`NightRedDim`, barra y botones en rojo apagado.
- [ ] **Step 4:** Ajustes: interruptor "Actividades en curso" con texto "Temporizadores, navegación y pedidos a pantalla completa. Usa el acceso a notificaciones." y, si no hay acceso, la fila existente para concederlo.
- [ ] **Step 5:** `@Preview` de temporizador, navegación, pedido (normal y nocturno) con datos de muestra solo en previews.
- [ ] **Step 6:** `./gradlew assembleDebug assembleRelease testDebugUnitTest lintDebug` en verde, sin avisos nuevos (6 preexistentes en lint).

### Task 5: Documentación

**Files:** `README.md` (funciones y limitaciones: solo apps con señales estándar; sin mapas ni imágenes de la app), `docs/TEST_MATRIX.md` (temporizador del Reloj de Samsung, cronómetro, Maps navegando, pedido, varias a la vez, ocultar, botones, noche, módulo desactivado).

- [ ] **Step 1:** Actualizar ambos. `PROGRESS.md` y `DECISIONS.md` (D-023) los actualiza el Tech Lead.
