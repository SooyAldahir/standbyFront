# Sprint 7.6B · Widgets de otras apps en las pilas — diseño

Fecha: 2026-12-15 · Estado: aprobado por el usuario ("como propones, con los widgets de Samsung")

## Intención
Mostrar en las pilas de Standby widgets de otras apps, sobre todo los de Samsung (tiempo, calendario, Samsung Health, batería de dispositivos…), que cubren información que Standby no tiene.

## Objetivos
- En Ajustes, en cada pila, "Añadir widget de otra app": lista propia de widgets instalados (`AppWidgetManager.getInstalledProviders()`), con los de Samsung (`com.samsung.*`, `com.sec.*`) primero, nombre, app e imagen de vista previa.
- Al elegir: confirmación de Android si hace falta (`ACTION_APPWIDGET_BIND`) y configuración del widget si la tiene.
- El widget ocupa una tarjeta de la pila como los propios (esquinas de 32 dp, fondo negro), tanto en la Activity como en el salvapantallas.
- De noche: scrim negro al 85 % sobre el widget y la hora en rojo encima (el contenido ajeno no se puede teñir).
- Quitar y reordenar en Ajustes como los widgets propios; máximo 4 widgets ajenos en total.

## No objetivos
- Mezclar libremente widgets propios y ajenos en el orden: los ajenos van al final de cada pila, reordenables entre sí.
- Redimensionar widgets, widgets en la pantalla de bloqueo, o widgets de la propia app.

## Anti-objetivos
- Widgets "huérfanos": todo `appWidgetId` asignado y no usado se libera (`deleteAppWidgetId`) al cancelar, quitar o restablecer.
- Escuchar actualizaciones de widgets con Standby fuera de pantalla.

## Enfoques considerados
1. **`AppWidgetHost` propio + lista propia de proveedores** (elegido): control de la UX y de poner Samsung primero.
2. `ACTION_APPWIDGET_PICK` del sistema: en One UI la experiencia es pobre o falta; descartado.
3. Solo widgets propios nuevos que imiten los de Samsung: no da acceso a sus datos (Samsung Health, SmartThings). Descartado.

## Diseño
- **Host:** `platform/widgets/StandbyAppWidgetHost` envuelve `AppWidgetHost(context, HOST_ID = 7601)`; `startListening` solo mientras la página de widgets está visible y en `STARTED`, `stopListening` al salir. Una instancia por contexto anfitrión (Activity/Dream) con el mismo `HOST_ID`; la asignación y el borrado de ids se hacen desde Ajustes.
- **Alta:** `allocateAppWidgetId` → `bindAppWidgetIdIfAllowed`; si devuelve `false`, `ACTION_APPWIDGET_BIND` desde `MainActivity`; si el proveedor tiene `configure`, `startAppWidgetConfigureActivityForResult`. Cancelar en cualquier paso → `deleteAppWidgetId`.
- **Persistencia:** `UserSettings.leftHostedWidgets` / `rightHostedWidgets: List<Int>` (DataStore, enteros separados por comas; ids inválidos o de proveedores desinstalados se descartan al mostrar y se limpian al abrir Ajustes).
- **Vista:** `AndroidView` con `AppWidgetHostView` creado por el host; tamaño comunicado con `updateAppWidgetSize`/opciones en dp según la tarjeta. Si el proveedor ya no existe, tarjeta vacía discreta "Widget no disponible".
- **Noche:** scrim 85 % + hora en `NightRed`, con `NIGHT_MODE_TRANSITION_MS`.

## Decidido por el Tech Lead (corregible)
- `HOST_ID = 7601`, máximo 4 widgets ajenos, scrim 85 %, ajenos al final de la pila.

## Riesgos
- Algunos widgets de Samsung podrían estar restringidos a One UI Home o requerir el launcher; se comprobará en el dispositivo. Los que no funcionen mostrarán su vista de error estándar.

## Criterios de aceptación
- `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug` en verde sin avisos nuevos; sin dependencias nuevas; sin permisos runtime nuevos.
- En el S25 Ultra: añadir un widget de Samsung (p. ej. Tiempo o Calendario) a una pila, verlo en Standby y en el salvapantallas, oscurecido de noche, y quitarlo sin dejar ids huérfanos.
