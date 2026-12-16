# Sprint 7.6A · Apagado a oscuras — diseño

Fecha: 2026-12-15 · Estado: aprobado por el usuario

## Intención
Como StandBy en iOS: con la habitación a oscuras, la pantalla deja de iluminar el cuarto y vuelve al mover el teléfono o la mesita, sin que el usuario haga nada.

## Objetivos
- Con < 1 lux sostenido 60 s, Standby pasa a "pantalla en negro": negro puro por encima de todo y brillo mínimo.
- Despierta (en modo nocturno rojo) con: movimiento del teléfono (acelerómetro), toque, luz > 15 lux sostenida 3 s, o aparición/cambio de una actividad en curso.
- Tras despertar, si sigue oscuro y no hay interacción ni movimiento en 10 s, vuelve a negro.
- Ajuste "Apagar a oscuras" (`darkScreenOff = true` por defecto), deshabilitado si no hay sensor de luz. Funciona aunque el modo nocturno automático esté desactivado.
- Igual en `StandbyActivity` y en `StandbyDreamService`.

## No objetivos
- Apagar físicamente el panel o bloquear el teléfono (una app no puede volver a encenderlo sin permisos de administrador).
- Detección por cámara, proximidad o micrófono.

## Anti-objetivos
- Despertar por vibraciones mínimas (notificación entrante que vibra el teléfono sobre la mesa debe poder despertar, pero no el ruido del sensor en reposo).
- Acelerómetro activo con la pantalla encendida o fuera de Standby.
- Parpadeos al entrar/salir (fundido de 600 ms como el modo nocturno).

## Enfoques considerados
1. **Negro puro + brillo mínimo, manteniendo la pantalla encendida** (elegido): en AMOLED los píxeles negros están apagados; los sensores siguen activos y el despertar es instantáneo.
2. Dejar que el sistema apague la pantalla y despertar con `WakeLock` `ACQUIRE_CAUSES_WAKEUP`: obsoleto, poco fiable en One UI y sale del salvapantallas. Descartado.
3. `TYPE_SIGNIFICANT_MOTION`: pensado para caminar, no detecta un golpe en la mesita. Descartado; se usa `TYPE_ACCELEROMETER` con umbral.

## Diseño
- **Máquina de estados pura** (`domain/DarkScreenStateMachine`): estados `Awake`, `Blanked`, `WakePeek` (despierto por evento en la oscuridad). Entradas con marca de tiempo: lux suavizado, movimiento, interacción, actividad. Salida: `isBlanked` y el próximo instante en que debe reevaluarse. Umbrales: entrar < 1 lux durante 60 s; salir > 15 lux durante 3 s; `WakePeek` dura 10 s desde el último evento.
- **Detector de movimiento puro** (`domain/MotionWakeDetector`): filtro paso bajo de la gravedad; despierta si la aceleración lineal supera 0,6 m/s² en 2 muestras consecutivas, con 1 s de enfriamiento.
- **Plataforma:** `MotionMonitor` (`TYPE_ACCELEROMETER`, `SENSOR_DELAY_NORMAL`, `callbackFlow` con `awaitClose`), solo suscrito mientras `isBlanked`. La luz se lee con el `AmbientLightMonitor` existente; se monitoriza si `autoNightMode` **o** `darkScreenOff`.
- **ViewModel:** `StandbyViewModel.screenBlanked: StateFlow<Boolean>` y `onUserInteraction()`; las actividades en curso se observan desde `LiveActivityRepository`.
- **UI:** capa negra a pantalla completa por encima de todo (incluido el overlay de actividades) con fundido de 600 ms; con la pantalla en negro, el primer toque solo despierta (no llega al contenido). Host: brillo `0f` en la Activity y `isScreenBright = false` en el Dream mientras esté en negro; al despertar se restaura la política actual.

## Decidido por el Tech Lead (corregible)
- Umbrales: 1 lux / 60 s para entrar, 10 s de `WakePeek`, 0,6 m/s² para movimiento. Se ajustarán tras la prueba.

## Criterios de aceptación
- `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug` en verde sin avisos nuevos; sin permisos ni dependencias nuevas.
- En el S25 Ultra: a oscuras se pone en negro en ~1 min; un golpe en la mesita la despierta en rojo; vuelve a negro a los 10 s; encender la luz la despierta del todo; un temporizador que empieza la despierta.
