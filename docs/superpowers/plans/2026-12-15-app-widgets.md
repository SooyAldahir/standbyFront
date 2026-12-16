# Widgets de otras apps (Sprint 7.6B) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Permitir añadir widgets de otras apps (Samsung primero) a las pilas de la página de widgets de Standby.

**Architecture:** Lógica pura de listas de ids en `domain/`; `StandbyAppWidgetHost` en `platform/widgets/`; flujo de alta (bind + configure) desde `MainActivity`/Ajustes; tarjetas con `AndroidView` en `presentation/standby/widgets/`.

**Tech Stack:** Kotlin, Jetpack Compose, `AppWidgetHost`/`AppWidgetManager`, DataStore, JUnit.

**Spec:** `docs/superpowers/specs/2026-12-15-app-widgets-design.md`

## Global Constraints

- Sin dependencias nuevas ni permisos runtime nuevos (el bind usa el diálogo del sistema).
- `HOST_ID = 7601`; máximo 4 widgets ajenos en total (`MAX_HOSTED_WIDGETS = 4`); scrim nocturno 85 %; esquinas 32 dp.
- Claves DataStore `left_hosted_widgets` y `right_hosted_widgets` (enteros separados por comas).
- Proveedores de Samsung: paquete que empieza por `com.samsung.` o `com.sec.`; se listan primero.
- Todo id asignado y no usado se libera con `deleteAppWidgetId` (cancelación, quitar, restablecer).
- `startListening` solo con la página de widgets visible y el ciclo de vida en `STARTED`.
- Textos en español en `strings.xml`. Nada de `catch` vacíos.
- Cada tarea termina con `./gradlew assembleDebug testDebugUnitTest lintDebug` en verde (JAVA_HOME del JBR de Android Studio); la última añade `assembleRelease`. Sin commits.

## Review Focus

- Cancelar la confirmación o la configuración: el id se libera y no queda tarjeta vacía (Task 3).
- Proveedor desinstalado: la tarjeta muestra "Widget no disponible" y Ajustes limpia el id (Task 1 `pruneHostedIds_dropsMissingProviders`, Task 4).
- Límite de 4: el botón "Añadir" se desactiva al llegar (Task 1 `canAddHostedWidget_respectsLimit`).
- Restablecer configuración: libera todos los ids ajenos (Task 3).
- Salvapantallas: el widget se ve igual que en la Activity (prueba en dispositivo).

---

### Task 1: Lógica pura de widgets ajenos

**Files:**
- Create: `app/src/main/java/dev/standby/domain/HostedWidgets.kt`
- Test: `app/src/test/java/dev/standby/domain/HostedWidgetsTest.kt`

**Interfaces:**
- Produces: `const val MAX_HOSTED_WIDGETS = 4`; `fun serializeHostedIds(ids: List<Int>): String`; `fun parseHostedIds(raw: String?): List<Int>` (ignora no numéricos y ≤ 0, sin duplicados, orden conservado); `fun canAddHostedWidget(left: List<Int>, right: List<Int>): Boolean`; `fun pruneHostedIds(ids: List<Int>, existing: Set<Int>): List<Int>`; `fun moveHostedUp(ids: List<Int>, id: Int): List<Int>`, `fun moveHostedDown(ids: List<Int>, id: Int): List<Int>`; `fun isSamsungProvider(packageName: String): Boolean`; `fun <T> samsungFirst(items: List<T>, packageOf: (T) -> String, labelOf: (T) -> String): List<T>` (Samsung primero, luego por etiqueta sin distinguir mayúsculas).
- [ ] **Step 1: Failing tests:** `parse_ignoresInvalidAndDuplicates` ("3, x,0,-2,3,7" → [3,7]); `serialize_roundTrips`; `canAddHostedWidget_respectsLimit` (2+2 → false, 2+1 → true); `pruneHostedIds_dropsMissingProviders`; `moveUpDown_swapsAndClamps`; `isSamsungProvider_matchesPrefixes` (`com.sec.android.app.clockpackage`, `com.samsung.android.weather` → true; `com.google.android.apps.maps` → false); `samsungFirst_ordersGroupsThenLabel`.
- [ ] **Step 2:** FAIL. **Step 3:** Implementar. **Step 4:** PASS.

### Task 2: Ajustes y host

**Files:**
- Create: `app/src/main/java/dev/standby/platform/widgets/StandbyAppWidgetHost.kt`
- Modify: `UserSettings.kt`, `SettingsRepository.kt`, `StandbyApp.kt` (`AppContainer.appWidgetManager`), `SettingsRepositoryTest.kt`

**Interfaces:**
- Produces: `UserSettings.leftHostedWidgets: List<Int> = emptyList()`, `rightHostedWidgets: List<Int> = emptyList()`; `SettingsRepository.setLeftHostedWidgets(List<Int>)`, `setRightHostedWidgets(List<Int>)`; `class StandbyAppWidgetHost(context: Context)` con `fun allocateId(): Int`, `fun deleteId(id: Int)`, `fun startListening()`, `fun stopListening()`, `fun createView(context: Context, id: Int): AppWidgetHostView?` (`null` si no hay `AppWidgetProviderInfo`), `fun existingIds(): Set<Int>` (`appWidgetIds` del host) y `const val HOST_ID = 7601`.
- [ ] **Step 1:** Test `hostedWidgets_defaultEmpty_persistAndReset` → FAIL → implementar → PASS. Excepciones del host (`SecurityException`, `IllegalStateException`, `RuntimeException` de proveedores) gestionadas con log y valor neutro.

### Task 3: Alta, configuración y gestión en Ajustes

**Files:**
- Modify: `MainActivity.kt`, `SettingsScreen.kt`, `SettingsViewModel.kt`, `strings.xml`

**Interfaces:**
- Consumes: Tasks 1–2.
- Produces: `SettingsViewModel.addHostedWidget(side: WidgetStackSide, id: Int)`, `removeHostedWidget(side, id)` (también `deleteId`), `moveHostedWidget(side, id, up: Boolean)`, `pruneHostedWidgets()`; `reset()` libera todos los ids ajenos. Usar el enum existente de lado de pila si ya hay uno; si no, `enum class WidgetStackSide { Left, Right }` en `domain/HostedWidgets.kt`.
- [ ] **Step 1:** En cada pila de Ajustes, sección "Widgets de otras apps" con la lista actual (icono, etiqueta del proveedor, subir/bajar, quitar) y botón "Añadir widget de otra app" (desactivado al llegar a 4).
- [ ] **Step 2:** Selector propio (diálogo o pantalla) con `getInstalledProviders()` ordenado con `samsungFirst`, mostrando etiqueta, app e imagen de vista previa (`loadPreviewImage`, con `loadIcon` de respaldo).
- [ ] **Step 3:** Flujo en `MainActivity`: `allocateId` → `bindAppWidgetIdIfAllowed` → si `false`, `ACTION_APPWIDGET_BIND` con `EXTRA_APPWIDGET_ID`, `EXTRA_APPWIDGET_PROVIDER` (y `EXTRA_APPWIDGET_PROVIDER_PROFILE`) → si el proveedor tiene `configure`, `startAppWidgetConfigureActivityForResult` → al terminar con `RESULT_OK`, `addHostedWidget`; cualquier cancelación o error → `deleteId`.
- [ ] **Step 4:** Al abrir Ajustes, `pruneHostedWidgets()` con los ids existentes del host y proveedores aún instalados.
- [ ] **Step 5:** `assembleDebug testDebugUnitTest lintDebug` en verde.

### Task 4: Tarjetas en la página de widgets

**Files:**
- Create: `app/src/main/java/dev/standby/presentation/standby/widgets/HostedWidgetCard.kt`
- Modify: `WidgetsView.kt`, `StandbyScreen.kt`, `StandbyViewModel.kt`, `StandbyActivity.kt`, `StandbyDreamService.kt`, `WidgetsPreviews.kt`, `strings.xml`

**Interfaces:**
- Consumes: `UserSettings.left/rightHostedWidgets`, `StandbyAppWidgetHost.createView`, `startListening`/`stopListening`.
- Produces: `@Composable fun HostedWidgetCard(appWidgetId: Int, createView: (Context, Int) -> AppWidgetHostView?, isNightMode: Boolean, modifier: Modifier = Modifier)`.
- [ ] **Step 1:** Cada pila = widgets propios + ajenos al final (mismo `VerticalPager`, puntos y rotación que hoy). Tarjeta: `AndroidView` que crea la vista una vez por id y comunica el tamaño en dp con `updateAppWidgetSize`; recorte de 32 dp sobre negro; si `createView` devuelve `null`, texto "Widget no disponible".
- [ ] **Step 2:** Noche: scrim negro 85 % animado (`NIGHT_MODE_TRANSITION_MS`) y la hora en `NightRed` encima.
- [ ] **Step 3:** El host escucha solo con la página de widgets visible y en `STARTED` (Activity y Dream, cada uno con su instancia).
- [ ] **Step 4:** Accesibilidad: descripción "Widget de <app>".
- [ ] **Step 5:** `./gradlew assembleDebug assembleRelease testDebugUnitTest lintDebug` en verde, sin avisos nuevos (6 preexistentes).

### Task 5: Documentación

**Files:** `README.md` (funciones y limitaciones: algunos widgets solo funcionan en el launcher; de noche se oscurecen), `docs/TEST_MATRIX.md` (añadir de Samsung, cancelar, configuración, salvapantallas, noche, quitar, desinstalar proveedor, límite de 4).
- [ ] **Step 1:** Actualizar ambos. `PROGRESS.md` y `DECISIONS.md` (D-025) los actualiza el Tech Lead.
