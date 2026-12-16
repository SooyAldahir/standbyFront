# Página de Fotos (Sprint 7.4) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Añadir a Standby una página de Fotos que muestra, a pantalla completa y con la hora encima, fotos elegidas por el usuario con el selector de fotos de Android.

**Architecture:** Las URIs elegidas se guardan en DataStore (solo texto) junto con su permiso persistente de lectura. Lógica pura (codificación de la lista, orden aleatorio, tamaño de decodificación) en `domain/` con tests JVM; decodificación con `ImageDecoder` en `platform/photos/`; UI en `presentation/standby/photos/`, compartida por `StandbyActivity` y `StandbyDreamService` a través de `StandbyScreen`.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, DataStore Preferences, `ActivityResultContracts.PickMultipleVisualMedia`, `ImageDecoder`, JUnit.

**Spec:** `docs/superpowers/specs/2026-12-15-photos-page-design.md`

## Global Constraints

- Sin dependencias nuevas (prohibidos Coil/Glide/Accompanist); sin permisos nuevos en `AndroidManifest.xml`.
- `minSdk 29`: `ImageDecoder` disponible; `MediaStore.getPickImagesMaxLimit()` solo si `SDK_INT >= 33` o `SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) >= 2`.
- Nunca se copian bytes de fotos a disco ni salen del dispositivo; DataStore guarda solo URIs. Los logs no incluyen la URI completa.
- Límite: 50 fotos. Intervalo: 30 s. Fundido: 1200 ms. Scrim nocturno: negro al 92 %.
- La página Fotos va después de Reloj y antes de Música; módulo opt-in (`showPhotos = false` por defecto).
- Textos en español en `strings.xml`; identificadores en inglés.
- Nada de `catch` vacíos; `SecurityException`, `FileNotFoundException` e `IOException` gestionadas explícitamente.
- Cada tarea termina con `./gradlew assembleDebug testDebugUnitTest lintDebug` en verde (JAVA_HOME del JBR de Android Studio). Sin commits: el Tech Lead revisa y hace commit.

## Review Focus

- Foto borrada de la galería o permiso revocado: se salta sin parpadeo ni excepción; si fallan todas, estado vacío (Task 1 `remove`, Task 5).
- Una sola foto elegida: no hay rotación infinita ni recargas cada 30 s (Task 1 test `singlePhoto_nextReturnsSame`).
- Panorámica enorme (p. ej. 12000×3000): se decodifica reducida, nunca a tamaño completo (Task 3 test `panorama_isBoundedByLongSide`).
- Foto con orientación EXIF girada: se ve derecha (`ImageDecoder` aplica EXIF; verificar en dispositivo).
- Restablecer configuración o elegir de nuevo: se liberan los permisos persistentes anteriores (Task 4).

---

### Task 1: Lógica pura de la lista de fotos

**Files:**
- Create: `app/src/main/java/dev/standby/domain/PhotoSelection.kt`
- Test: `app/src/test/java/dev/standby/domain/PhotoSelectionTest.kt`

**Interfaces:**
- Produces:
  - `const val MAX_PHOTOS = 50`
  - `fun serializePhotoUris(uris: List<String>): String` — unidas por `\n`.
  - `fun parsePhotoUris(raw: String?): List<String>` — ignora líneas vacías, recorta espacios, elimina duplicados conservando el orden, máximo `MAX_PHOTOS`.
  - `class PhotoRotation(uris: List<String>, random: kotlin.random.Random)` con `val current: String?`, `fun next(): String?`, `fun peekNext(): String?`, `fun remove(uri: String): String?` (devuelve el nuevo `current`), `val isEmpty: Boolean`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun parse_dedupesTrimsAndCaps() {
    val raw = (listOf(" a ", "", "b", "a") + (1..60).map { "u$it" }).joinToString("\n")
    val parsed = parsePhotoUris(raw)
    assertEquals(listOf("a", "b"), parsed.take(2))
    assertEquals(MAX_PHOTOS, parsed.size)
}
@Test fun parse_nullOrBlank_isEmpty() { assertTrue(parsePhotoUris(null).isEmpty()); assertTrue(parsePhotoUris("\n \n").isEmpty()) }
@Test fun serialize_roundTrips() { val l = listOf("content://x/1", "content://x/2"); assertEquals(l, parsePhotoUris(serializePhotoUris(l))) }
@Test fun rotation_visitsEveryPhotoBeforeRepeating() {
    val uris = (1..10).map { "u$it" }
    val r = PhotoRotation(uris, Random(7))
    val seen = mutableSetOf(r.current!!)
    repeat(9) { seen += r.next()!! }
    assertEquals(uris.toSet(), seen)
}
@Test fun rotation_noImmediateRepeatAcrossReshuffle() {
    val r = PhotoRotation((1..3).map { "u$it" }, Random(1))
    var prev = r.current
    repeat(30) { val n = r.next(); assertNotEquals(prev, n); prev = n }
}
@Test fun singlePhoto_nextReturnsSame() { val r = PhotoRotation(listOf("only"), Random(0)); assertEquals("only", r.next()); assertEquals("only", r.peekNext()) }
@Test fun remove_current_advances_andLastRemovalEmpties() {
    val r = PhotoRotation(listOf("a", "b"), Random(0))
    val first = r.current!!
    val after = r.remove(first)
    assertNotEquals(first, after)
    assertNull(r.remove(after!!)); assertTrue(r.isEmpty)
}
@Test fun emptyList_isEmpty() { val r = PhotoRotation(emptyList(), Random(0)); assertNull(r.current); assertNull(r.next()); assertTrue(r.isEmpty) }
```

- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "dev.standby.domain.PhotoSelectionTest"` → FAIL (no compila).
- [ ] **Step 3:** Implementar en `PhotoSelection.kt`. `PhotoRotation`: baraja con `random`; al agotar la ronda vuelve a barajar y, si el primero coincide con el último mostrado y hay más de una foto, lo intercambia con el segundo.
- [ ] **Step 4:** Mismo comando → PASS.

### Task 2: Ajustes y posición de la página

**Files:**
- Modify: `app/src/main/java/dev/standby/domain/model/UserSettings.kt`
- Modify: `app/src/main/java/dev/standby/data/settings/SettingsRepository.kt`
- Modify: `app/src/main/java/dev/standby/presentation/standby/VisiblePages.kt`
- Test: `app/src/test/java/dev/standby/data/settings/SettingsRepositoryTest.kt`, `app/src/test/java/dev/standby/presentation/standby/VisiblePagesTest.kt`

**Interfaces:**
- Consumes: `serializePhotoUris`, `parsePhotoUris` (Task 1).
- Produces: `UserSettings.showPhotos: Boolean = false`, `UserSettings.photoUris: List<String> = emptyList()`; `SettingsRepository.setShowPhotos(value: Boolean)`, `SettingsRepository.setPhotoUris(uris: List<String>)` (claves `show_photos`, `photo_uris`); `StandbyPage.Photos`.

- [ ] **Step 1: Failing tests**
  - `SettingsRepositoryTest.photos_defaultsAndPersistence`: por defecto `showPhotos == false` y `photoUris` vacía; tras `setShowPhotos(true)` y `setPhotoUris(listOf("content://a","content://b"))` se leen iguales; tras `reset()` vuelven a los valores por defecto.
  - `VisiblePagesTest.photos_sitsBetweenClockAndMusic`: con `showWidgets=true, showPhotos=true, showMusic=true` → `[Widgets, Clock, Photos, Music]`; con `showPhotos=false` no aparece; `initialPageIndex` sigue apuntando a `Clock`.
- [ ] **Step 2:** Ejecutar ambos tests → FAIL.
- [ ] **Step 3:** Implementar los campos, claves y la página (`enum class StandbyPage { Widgets, Clock, Photos, Music, Calendar, Notifications }`).
- [ ] **Step 4:** Tests → PASS; `assembleDebug` compila (los `when` exhaustivos sobre `StandbyPage` en `StandbyScreen` reciben una rama provisional que se completa en Task 5).

### Task 3: Plataforma: permisos persistentes y decodificación

**Files:**
- Create: `app/src/main/java/dev/standby/platform/photos/PhotoAccess.kt`
- Create: `app/src/main/java/dev/standby/platform/photos/PhotoDecoder.kt`
- Modify: `app/src/main/java/dev/standby/domain/PhotoSelection.kt` (añade `photoTargetSize`)
- Modify: `app/src/main/java/dev/standby/StandbyApp.kt` (`AppContainer.photoAccess`, `AppContainer.photoDecoder`)
- Test: `app/src/test/java/dev/standby/domain/PhotoSelectionTest.kt`

**Interfaces:**
- Produces:
  - `data class PhotoSize(val width: Int, val height: Int)`; `fun photoTargetSize(sourceWidth: Int, sourceHeight: Int, boxWidth: Int, boxHeight: Int, maxLongSide: Int = 2560): PhotoSize` — escala para **cubrir** la caja (crop) sin ampliar nunca el original y con el lado largo ≤ `maxLongSide`; dimensiones ≥ 1.
  - `class PhotoAccess(context: Context)`: `fun persist(uris: List<String>): List<String>` (devuelve las que obtuvieron permiso), `fun release(uris: List<String>)`, `fun pickMaxItems(): Int` (= `min(MAX_PHOTOS, getPickImagesMaxLimit())` cuando esté disponible, si no `MAX_PHOTOS`).
  - `class PhotoDecoder(context: Context)`: `suspend fun decode(uri: String, boxWidth: Int, boxHeight: Int): ImageBitmap?` en `Dispatchers.IO`, `null` ante `SecurityException`/`FileNotFoundException`/`IOException`/`DecodeException` (con log sin la URI completa), usando `ImageDecoder.setTargetSize` con `photoTargetSize` y `ALLOCATOR_HARDWARE`.

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun landscapeBox_coversWithoutUpscaling() { assertEquals(PhotoSize(2400, 1800), photoTargetSize(4000, 3000, 2400, 1080)) }
@Test fun smallPhoto_isNeverUpscaled() { assertEquals(PhotoSize(800, 600), photoTargetSize(800, 600, 2400, 1080)) }
@Test fun panorama_isBoundedByLongSide() { val s = photoTargetSize(12000, 3000, 2400, 1080); assertTrue(s.width <= 2560 && s.height >= 1) }
@Test fun zeroDimensions_returnAtLeastOne() { val s = photoTargetSize(0, 0, 2400, 1080); assertTrue(s.width >= 1 && s.height >= 1) }
```

- [ ] **Step 2:** Tests → FAIL. **Step 3:** Implementar. **Step 4:** Tests → PASS; `assembleDebug` y `lintDebug` sin avisos nuevos (cuidado con `NewApi` en `getPickImagesMaxLimit`).

### Task 4: Ajustes: elegir y quitar fotos

**Files:**
- Modify: `app/src/main/java/dev/standby/presentation/settings/SettingsViewModel.kt`
- Modify: `app/src/main/java/dev/standby/presentation/settings/SettingsScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: `PhotoAccess` (Task 3), `setShowPhotos`/`setPhotoUris` (Task 2).
- Produces: `SettingsViewModel.onPhotosPicked(uris: List<Uri>)`, `SettingsViewModel.clearPhotos()`; `reset()` libera los permisos de `photoUris` antes de borrar.

- [ ] **Step 1:** En el bloque de Módulos, interruptor "Fotos" (`showPhotos`) y, si está activo, fila con el número de fotos elegidas, botón "Elegir fotos" (`rememberLauncherForActivityResult(PickMultipleVisualMedia(photoAccess.pickMaxItems()))` con `PickVisualMediaRequest(ImageOnly)`) y "Quitar todas" (con confirmación). Texto de privacidad: "Las fotos no se copian ni salen del teléfono".
- [ ] **Step 2:** `onPhotosPicked`: si la lista está vacía (cancelado) no cambia nada; si no, `persist(nuevas)`, `release(anteriores que no estén en las nuevas)`, `setPhotoUris(persistidas)` — la nueva selección **sustituye** a la anterior.
- [ ] **Step 3:** `assembleDebug lintDebug` sin errores ni avisos nuevos.

### Task 5: Página de Fotos

**Files:**
- Create: `app/src/main/java/dev/standby/presentation/standby/photos/PhotosView.kt`
- Modify: `app/src/main/java/dev/standby/presentation/standby/StandbyScreen.kt`, `StandbyViewModel.kt`, `StandbyActivity.kt`, `app/src/main/java/dev/standby/platform/dream/StandbyDreamService.kt`, `StandbyPreviews.kt`, `strings.xml`

**Interfaces:**
- Consumes: `PhotoRotation` (Task 1), `PhotoDecoder` (Task 3), `UserSettings.photoUris` (Task 2), `rememberCurrentDateTime`, `LocalStandbyNightMode`, `NightRed`, `NIGHT_MODE_TRANSITION_MS`.
- Produces: `@Composable fun PhotosView(settings: UserSettings, isVisible: Boolean, decode: suspend (uri: String, width: Int, height: Int) -> ImageBitmap?, onOpenSettings: () -> Unit, modifier: Modifier = Modifier, nowOverride: LocalDateTime? = null, previewPhoto: ImageBitmap? = null)`.

- [ ] **Step 1:** Comportamiento:
  - Solo con `isVisible`: crea `PhotoRotation(settings.photoUris, Random.Default)` (se recrea si cambia la lista), decodifica la actual y precarga `peekNext()`; con la página oculta suelta ambas `ImageBitmap`.
  - Cada 30 s (y al tocar, reiniciando el contador) pasa a la siguiente con `Crossfade` de 1200 ms; si `decode` devuelve `null`, `remove(uri)` y prueba la siguiente sin mostrar nada intermedio. Con una sola foto no se recarga.
  - Foto `ContentScale.Crop` a pantalla completa sobre negro.
  - Abajo a la izquierda: hora (formato del ajuste `timeFormat`) y, según `showWeekday`/`showDate`, la fecha; blancas con `Shadow` suave; márgenes ≥ 32 dp.
  - Noche (`LocalStandbyNightMode` o estilo `Night`): scrim negro animado hasta 92 % y hora en `NightRed`, con `NIGHT_MODE_TRANSITION_MS`.
  - Sin fotos o todas ilegibles: estado vacío con texto y botón "Elegir fotos" → `onOpenSettings`.
  - Semántica: descripción "Foto N de M"; `CustomAccessibilityAction` "Siguiente foto".
- [ ] **Step 2:** Integrar en `StandbyScreen` (rama `StandbyPage.Photos`), pasar `decode` desde `StandbyViewModel` (delegando en `photoDecoder`) en Activity y Dream, y añadir `@Preview` normal y nocturno con `previewPhoto`.
- [ ] **Step 3:** `./gradlew assembleDebug assembleRelease testDebugUnitTest lintDebug` → todo en verde, sin avisos `w:` nuevos ni avisos de lint nuevos (hay 6 preexistentes).

### Task 6: Documentación

**Files:**
- Modify: `README.md` (funciones disponibles y tabla de permisos: "Fotos: sin permiso; acceso solo a las fotos elegidas")
- Modify: `docs/TEST_MATRIX.md` (casos: elegir, reiniciar el teléfono, borrar una foto, revocar, noche, una sola foto)

- [ ] **Step 1:** Actualizar ambos. `PROGRESS.md` y `DECISIONS.md` (D-022) los actualiza el Tech Lead.
