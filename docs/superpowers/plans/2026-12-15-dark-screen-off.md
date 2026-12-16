# Apagado a oscuras (Sprint 7.6A) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Poner Standby en negro puro con la habitación a oscuras y despertarlo con movimiento, toque, luz o una actividad en curso.

**Architecture:** Lógica pura (máquina de estados y detector de movimiento) en `domain/` con tests JVM; `MotionMonitor` en `platform/device/`; `StandbyViewModel` combina luz, movimiento, interacción y actividades en `screenBlanked`; `StandbyScreen` dibuja la capa negra y los hosts (Activity/Dream) ajustan el brillo.

**Tech Stack:** Kotlin, Coroutines/Flow, `SensorManager`, Jetpack Compose, JUnit, kotlinx-coroutines-test (ya presente).

**Spec:** `docs/superpowers/specs/2026-12-15-dark-screen-off-design.md`

## Global Constraints

- Sin permisos ni dependencias nuevas.
- Umbrales: entrar < 1 lux sostenido 60 000 ms; salir > 15 lux sostenido 3 000 ms; `WakePeek` 10 000 ms desde el último evento; movimiento > 0,6 m/s² de aceleración lineal en 2 muestras seguidas, enfriamiento 1 000 ms; filtro de gravedad alpha 0,8.
- Fundido de la capa negra: 600 ms. Brillo en negro: `0f` (Activity) / `isScreenBright = false` (Dream).
- `darkScreenOff = true` por defecto (clave `dark_screen_off`).
- Acelerómetro solo suscrito mientras `screenBlanked == true` y Standby visible.
- Nada de `catch` vacíos. Textos en español en `strings.xml`.
- Cada tarea termina con `./gradlew assembleDebug testDebugUnitTest lintDebug` en verde (JAVA_HOME del JBR de Android Studio); la última añade `assembleRelease`. Sin commits.

## Review Focus

- Teléfono en reposo absoluto: el ruido del acelerómetro nunca despierta (Task 1 `sensorNoise_neverWakes`).
- Luz que oscila alrededor del umbral (lámpara tenue ~1 lux): no entra y sale en bucle (Task 1 `luxAroundThreshold_doesNotFlap`).
- Toque con la pantalla en negro: despierta y no pulsa nada del contenido (Task 4, prueba manual).
- Actividad en curso que empieza a oscuras: despierta y la muestra (Task 1 `activityChange_wakesPeek`).
- Desactivar el ajuste estando en negro: vuelve de inmediato (Task 3 `disablingSetting_unblanks`).

---

### Task 1: Lógica pura

**Files:**
- Create: `app/src/main/java/dev/standby/domain/DarkScreenStateMachine.kt`
- Create: `app/src/main/java/dev/standby/domain/MotionWakeDetector.kt`
- Test: `app/src/test/java/dev/standby/domain/DarkScreenStateMachineTest.kt`, `app/src/test/java/dev/standby/domain/MotionWakeDetectorTest.kt`

**Interfaces:**
- Produces:
  - `enum class DarkScreenState { Awake, Blanked, WakePeek }`
  - `class DarkScreenStateMachine(enterLux: Float = 1f, exitLux: Float = 15f, enterDelayMillis: Long = 60_000, exitDelayMillis: Long = 3_000, peekMillis: Long = 10_000)` con `val state: DarkScreenState`, `val isBlanked: Boolean`, `fun onLux(lux: Float, nowMillis: Long)`, `fun onWakeEvent(nowMillis: Long)` (movimiento, toque o actividad), `fun onTick(nowMillis: Long)`, `fun nextDeadlineMillis(): Long?` (cuándo llamar a `onTick`; `null` si no hace falta), `fun reset()`.
  - `class MotionWakeDetector(thresholdMs2: Float = 0.6f, consecutiveSamples: Int = 2, cooldownMillis: Long = 1_000, gravityAlpha: Float = 0.8f)` con `fun onSample(x: Float, y: Float, z: Float, nowMillis: Long): Boolean` (true = despertar).

- [ ] **Step 1: Failing tests**
  - `darkFor60s_blanks`: lux 0.5 en t=0 y t=60 000 → `Blanked`; a t=59 999 sigue `Awake`.
  - `brightLight_resets`: a oscuras 50 s, luz 20 lux 1 s, oscuro otra vez → el contador de 60 s vuelve a empezar.
  - `luxAroundThreshold_doesNotFlap`: lux alternando 0.9/1.1 cada 5 s durante 5 min nunca blanquea más de una vez y nunca sale de `Blanked` por valores < 15.
  - `wakeEventWhileBlanked_peeks_andReblanksAfter10s`: `Blanked` → `onWakeEvent(t)` → `WakePeek`; `onTick(t+9 999)` sigue `WakePeek`; `onTick(t+10 000)` → `Blanked`.
  - `wakeEventDuringPeek_extendsPeek`.
  - `activityChange_wakesPeek`: mismo comportamiento que otro evento.
  - `lightAbove15For3s_wakesFully`: desde `Blanked` o `WakePeek`, lux 20 durante 3 000 ms → `Awake`.
  - `nextDeadline_reportsPeekEnd_andEnterTime`.
  - `sensorNoise_neverWakes` (MotionWakeDetector): 500 muestras de (0, 0, 9.81) con ruido ±0.05 → nunca true.
  - `tapOnTable_wakes`: tras estabilizar, dos muestras con z = 11.0 → true.
  - `singleSpike_doesNotWake`: una sola muestra fuera de umbral → false.
  - `cooldown_suppressesRepeatedWake`.
- [ ] **Step 2:** FAIL. **Step 3:** Implementar. **Step 4:** PASS.

### Task 2: Ajuste y sensor de movimiento

**Files:**
- Create: `app/src/main/java/dev/standby/platform/device/MotionMonitor.kt`
- Modify: `UserSettings.kt`, `SettingsRepository.kt`, `StandbyApp.kt` (`AppContainer.motionMonitor`), `SettingsScreen.kt`, `SettingsViewModel.kt`, `MainActivity.kt` si hace falta para el callback, `strings.xml`
- Test: `SettingsRepositoryTest.kt`

**Interfaces:**
- Produces: `UserSettings.darkScreenOff: Boolean = true`; `SettingsRepository.setDarkScreenOff(Boolean)`; `class MotionMonitor(context)` con `fun isSensorAvailable(): Boolean` y `fun observeAcceleration(): Flow<AccelerationSample>` (`data class AccelerationSample(val x: Float, val y: Float, val z: Float, val timestampMillis: Long)`), `TYPE_ACCELEROMETER`, `SENSOR_DELAY_NORMAL`, `callbackFlow` + `awaitClose`, como `AmbientLightMonitor`.
- [ ] **Step 1:** Test `darkScreenOff_defaultTrue_persistsAndResets` → FAIL → implementar → PASS.
- [ ] **Step 2:** Fila "Apagar a oscuras" en Ajustes junto a "Modo nocturno automático", con texto "La pantalla se pone en negro con la habitación a oscuras y vuelve al mover el teléfono o tocarlo", deshabilitada si no hay sensor de luz.

### Task 3: ViewModel

**Files:**
- Modify: `app/src/main/java/dev/standby/presentation/standby/StandbyViewModel.kt`
- Test: `app/src/test/java/dev/standby/presentation/standby/DarkScreenFlowTest.kt` (si el ViewModel no es testeable sin Android, extraer `fun darkScreenFlow(enabled: Flow<Boolean>, lux: Flow<Float>, wakeEvents: Flow<Unit>, motionFactory: () -> Flow<AccelerationSample>, clock: () -> Long): Flow<Boolean>` a `presentation/standby/DarkScreenFlow.kt` y testearlo con `runTest` y tiempo virtual)

**Interfaces:**
- Consumes: Tasks 1–2, `LiveActivityRepository.activities`, `AmbientLightMonitor.observeLight()`.
- Produces: `StandbyViewModel.screenBlanked: StateFlow<Boolean>`, `fun onUserInteraction()`.
- [ ] **Step 1: Failing tests** (`runTest`, tiempo virtual): `darkForAMinute_blanks`; `motionWhileBlanked_peeks_thenReblanks`; `motionNotCollectedWhileAwake` (la fábrica de movimiento no se suscribe hasta estar en negro); `disablingSetting_unblanks`; `newOrChangedActivity_wakes` (por huella de la lista de actividades).
- [ ] **Step 2:** Implementar: luz monitorizada si `autoNightMode || darkScreenOff` (sin cambiar el comportamiento actual de `autoNightModeActive`); interacciones, actividades (cambio del conjunto de huellas) y movimiento se convierten en `onWakeEvent`; temporizador con `nextDeadlineMillis`. Compartido con `SharingStarted.WhileSubscribed(0)`.
- [ ] **Step 3:** PASS.

### Task 4: UI y hosts

**Files:**
- Modify: `StandbyScreen.kt`, `StandbyActivity.kt`, `StandbyDreamService.kt`, `StandbyHostEffects.kt` (si `onUserInteraction` se enruta desde `StandbyHostSurface`), `StandbyPreviews.kt`

**Interfaces:**
- Consumes: `screenBlanked`, `onUserInteraction` (Task 3).
- Produces: parámetro `screenBlanked: Boolean = false` en `StandbyScreen`.
- [ ] **Step 1:** Capa negra a pantalla completa por encima de todo con `animateFloatAsState` 600 ms; mientras está en negro (alpha > 0.5) consume el primer toque y solo llama a `onUserInteraction`. `StandbyHostSurface.onUserInteraction` llama a `viewModel.onUserInteraction()` en Activity y Dream.
- [ ] **Step 2:** Brillo: en `StandbyActivity` `screenBrightness = 0f` mientras `screenBlanked`; en el Dream `isScreenBright = false`; al despertar se reaplica la política existente (`onScreenPolicyChanged`).
- [ ] **Step 3:** `@Preview` en negro (con nota de que debe verse negro).
- [ ] **Step 4:** `./gradlew assembleDebug assembleRelease testDebugUnitTest lintDebug` en verde, sin avisos nuevos (6 preexistentes).

### Task 5: Documentación

**Files:** `README.md` (funciones, limitación: no apaga el panel físicamente), `docs/TEST_MATRIX.md` (a oscuras, golpe en la mesita, 10 s, luz, actividad, ajuste desactivado, sin sensor).
- [ ] **Step 1:** Actualizar ambos. `PROGRESS.md` y `DECISIONS.md` (D-024) los actualiza el Tech Lead.
