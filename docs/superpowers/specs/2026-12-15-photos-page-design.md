# Sprint 7.4 · Página de Fotos — diseño

Fecha: 2026-12-15 · Estado: aprobado por el usuario

## Intención
Que el teléfono, cargando en la mesita, haga también de marco de fotos, como la vista de fotos de StandBy en iOS: fotos del usuario a pantalla completa, con transiciones suaves y la hora encima.

## Objetivos
- Página nueva `StandbyPage.Photos` en el pasador horizontal, con ajuste para mostrarla u ocultarla.
- Fotos elegidas por el usuario con el selector de fotos de Android (hasta 50), sin permisos de almacenamiento.
- Pase automático cada 30 s con fundido lento; tocar pasa a la siguiente.
- Hora y fecha pequeñas abajo a la izquierda, blancas con sombra suave, legibles sobre cualquier foto.
- Modo nocturno (manual o automático): foto casi negra y solo la hora en rojo.

## No objetivos
- "Fotos destacadas" automáticas (Android no expone una selección curada a terceros).
- Álbumes que se actualizan solos (requeriría `READ_MEDIA_IMAGES`; descartado por el usuario).
- Vídeos, Live Photos, efecto de profundidad, recorte manual o zoom.

## Anti-objetivos (fracaso aunque "funcione")
- Copiar fotos al almacenamiento de la app o sacarlas del dispositivo.
- Deslumbrar de noche.
- Consumo apreciable de memoria o batería con la página fuera de pantalla.
- Añadir Coil/Glide u otra dependencia de imágenes.

## Enfoques considerados
1. **Selector de fotos del sistema + permiso persistente de URI** (elegido por el usuario): sin permisos, privacidad máxima; las fotos nuevas no aparecen hasta añadirlas.
2. Álbum vía MediaStore con `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`: se renueva solo, pero exige un permiso amplio y en Android 14+ el acceso parcial complica el flujo. Descartado.
3. Integración con Google Fotos: sin API pública utilizable en el dispositivo. Descartado.

## Diseño
- **Selección:** fila "Fotos" en Ajustes con "Elegir fotos" (y "Quitar todas"). `ActivityResultContracts.PickMultipleVisualMedia(maxItems)` con `ImageOnly`; `maxItems = min(50, MediaStore.getPickImagesMaxLimit())` donde exista (API 33+ o extensión R ≥ 2); en API 29 el contrato puede caer en `ACTION_OPEN_DOCUMENT`, lo cual vale. Tras elegir, `takePersistableUriPermission(FLAG_GRANT_READ_URI_PERMISSION)` por URI (gestionando `SecurityException`); al quitar, `releasePersistableUriPermission`. Elegir de nuevo **sustituye** la selección.
- **Persistencia:** DataStore guarda solo la lista de URIs (cadena), nunca bytes. Incluida en "Restablecer configuración" (liberando los permisos).
- **Carga:** `ImageDecoder` (API 28+, válido desde minSdk 29) con `setTargetSize` según el tamaño de la página y respetando EXIF/orientación; en `Dispatchers.IO`. En memoria solo la foto actual y la siguiente (precarga). Nada cargado si la página no es visible.
- **Presentación:** `ContentScale.Crop` a pantalla completa; `Crossfade` ~1,2 s; intervalo 30 s solo con la página visible; orden aleatorio estable por sesión sin repetir hasta agotar la lista. Toque = siguiente (y reinicia el temporizador); acción de accesibilidad "Siguiente foto".
- **Superposición:** hora (formato 12/24 h del ajuste) y fecha según `showWeekday`/`showDate`, abajo a la izquierda, blancas con sombra; respeta márgenes seguros.
- **Modo nocturno:** scrim negro ~92 % sobre la foto y hora en `NightRed`, con la transición existente `NIGHT_MODE_TRANSITION_MS`.
- **Errores:** URI revocada, borrada o ilegible → se salta y se registra con un log sin la URI completa; si todas fallan, estado vacío. Sin fotos: estado vacío con botón "Elegir fotos" que abre Ajustes (desde el Dream no se puede lanzar el selector).
- **Arquitectura:** `data/photos/PhotoRepository` (URIs + permisos), `platform/photos/PhotoDecoder`, lógica pura de orden/rotación en `domain/` con tests JVM; UI en `presentation/standby/photos/`. Activity y Dream comparten `StandbyScreen` como hasta ahora.

## Decidido por el Tech Lead (corregible)
- Límite 50 fotos, intervalo 30 s, fundido 1,2 s, orden aleatorio.
- Elegir de nuevo sustituye en vez de añadir.
- Posición de la página: después de Reloj y antes de Música.

## Queda al implementador
- Estructura interna de clases, nombres de recursos y textos concretos (en español, en `strings.xml`).
- Previews con imágenes de muestra (solo en `@Preview`).

## Criterios de aceptación
- `assembleDebug`, `assembleRelease` (R8), `testDebugUnitTest` y `lintDebug` sin errores ni avisos nuevos.
- Sin permisos nuevos en el manifiesto; sin dependencias nuevas.
- Prueba en el S25 Ultra: elegir fotos, reiniciar el teléfono y que sigan apareciendo; fundido fluido; noche sin deslumbrar; borrar una foto de la galería no rompe la página.
