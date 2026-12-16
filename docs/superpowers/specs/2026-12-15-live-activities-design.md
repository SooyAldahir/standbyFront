# Sprint 7.5 · Actividades en curso — diseño

Fecha: 2026-12-15 · Estado: aprobado por el usuario (temporizadores/cronómetros, Google Maps y pedidos a domicilio)

## Intención
Como las Live Activities de StandBy en iOS: ver en grande, sin desbloquear, cuánto le queda al temporizador, la siguiente indicación de Maps o el estado de un pedido mientras el teléfono carga.

## Objetivos
- Detectar actividades a partir de notificaciones fijas ya leídas por `StandbyNotificationListener` (sin permisos nuevos).
- Al aparecer una actividad, Standby muestra una vista a pantalla completa sobre la página actual; al terminar, vuelve donde estaba.
- Contenido: icono y nombre de la app, título, contador grande (cuenta atrás o cronómetro) o barra de progreso, texto, y los botones de la notificación con su nombre original.
- Varias actividades: se recorren deslizando en vertical. Deslizar hacia abajo la oculta; reaparece si la actividad cambia de estado (título, texto, progreso o contador).
- Noche: todo en rojo con poco brillo, como el resto de Standby.
- Ajuste "Actividades en curso" (`showLiveActivities`, por defecto `true`); funciona aunque la página de Notificaciones esté desactivada, siempre que haya acceso a notificaciones.

## No objetivos
- Mapas, flechas de giro o imágenes personalizadas (RemoteViews) de cada app.
- Actividades de apps que no publican notificación fija.
- Música (ya tiene su página) y notificaciones fijas del sistema o de servicios sin contenido de actividad.

## Anti-objetivos
- Persistir o registrar contenido de notificaciones (siguen solo en memoria, AGENTS.md regla 7).
- Que una notificación fija cualquiera (VPN, carga, sincronización) tape el reloj.
- Pulsar acciones distintas a la que el usuario tocó.

## Enfoques considerados
1. **Reutilizar el listener y clasificar por señales estándar** (elegido): categoría (`CATEGORY_NAVIGATION`, `CATEGORY_STOPWATCH`, `CATEGORY_PROGRESS`, `CATEGORY_TRANSPORT` excluida si es media, `CATEGORY_ALARM` con contador), `EXTRA_SHOW_CHRONOMETER` + `when` + `EXTRA_CHRONOMETER_COUNT_DOWN`, `EXTRA_PROGRESS`/`EXTRA_PROGRESS_MAX`/`EXTRA_PROGRESS_INDETERMINATE`, `FLAG_PROMOTED_ONGOING` y `EXTRA_SHORT_CRITICAL_TEXT` en API 36. Funciona con cualquier app que siga el estándar.
2. Lista blanca de paquetes con parseo específico (Samsung Reloj, Maps, Rappi/Uber Eats/DiDi Food): más fiable por app, frágil ante actualizaciones. Descartado como base; solo se considerará si la prueba en dispositivo muestra que una app clave no publica señales estándar.
3. Renderizar las RemoteViews de la app: inviable con calidad y privacidad aceptables. Descartado.

## Diseño
- **Clasificación (dominio puro):** una notificación es actividad si es `ongoing`, no es de la propia app, no tiene sesión multimedia, no es resumen de grupo, no es `VISIBILITY_SECRET`, y además cumple al menos una: (a) `FLAG_PROMOTED_ONGOING` (API 36, «Live Updates»: cuenta siempre, con o sin progreso), (b) cronómetro visible, (c) categoría navegación o cronómetro, o paquete de Maps. Una barra de progreso **por sí sola no basta** (ronda 2): las copias de seguridad y descargas que corren mientras el teléfono carga taparían el reloj. Las categorías `progress`, `service`, `sys`, `transport`, `status`, `err` y `recommendation` nunca son actividad salvo que sean `FLAG_PROMOTED_ONGOING`. Privacidad igual que Notificaciones (privadas → versión pública u "Contenido oculto").
- **Modelo:** `LiveActivity(key, packageName, appName, title, text, shortCriticalText, timer: LiveTimer?, progress: LiveProgress?, actions: List<LiveActivityAction>, kind: LiveActivityKind, postedAt)`; `LiveTimer(baseEpochMillis, countDown)`; `LiveProgress(current, max, indeterminate)`; `LiveActivityAction(index, label)`; `kind ∈ {Timer, Navigation, Delivery, Other}`.
- **Repositorio:** `LiveActivityRepository` en memoria (máx. 5, más reciente primero), con su propio `enabled`; el listener alimenta a ambos repositorios según su `enabled`. Los `PendingIntent` de las acciones quedan en `platform/` (mapa clave → acciones), nunca en dominio.
- **Acciones:** `PendingIntent.send()` del botón exacto; en API 34+ con `ActivityOptions.setPendingIntentBackgroundActivityStartMode(ALLOWED)` porque Standby está en primer plano. `CanceledException` → se ignora el botón y se registra sin contenido.
- **Presentación:** `LiveActivityOverlay` encima del `HorizontalPager` en `StandbyScreen` (Activity y Dream). Contador con `Chronometer`-like propio (tick 1 s solo visible). Cuenta atrás que llega a 0 muestra 0:00 en parpadeo suave hasta que la notificación cambie. `shortCriticalText` como subtítulo si existe.
- **Ocultar:** deslizar hacia abajo guarda una "huella" (`title`, `text`, `progress`, `timer`) por clave; reaparece si la huella cambia o llega otra actividad.

## Decidido por el Tech Lead (corregible)
- `showLiveActivities = true` por defecto; máximo 5 actividades; tick de 1 s.
- `kind` por categoría o heurística: navegación por categoría o paquete `com.google.android.apps.maps`; temporizador si hay cronómetro; pedido si hay progreso y no es navegación; si no, `Other`.

## Riesgos a validar en el S25 Ultra
- El temporizador del Reloj de Samsung podría no usar `EXTRA_SHOW_CHRONOMETER`; se revisará con `adb shell dumpsys notification --noredact` durante la prueba (lo hace el Tech Lead, con el permiso del usuario) y, si hace falta, se añade una ronda con lectura del texto.
- Las apps de reparto solo aparecerán si publican «Live Updates» (`FLAG_PROMOTED_ONGOING`) o cronómetro; si una app clave no lo hace, mismo procedimiento (lista blanca específica en una ronda posterior).

## Criterios de aceptación
- `assembleDebug`, `assembleRelease`, `testDebugUnitTest`, `lintDebug` en verde, sin avisos nuevos; sin permisos ni dependencias nuevas.
- En dispositivo: un temporizador aparece a pantalla completa con la cuenta atrás; Maps con navegación activa aparece; al terminar vuelve a la página anterior; ocultar funciona; los botones Pausar/Parar actúan en la app de origen.

## Ronda 3 · Formato Now Bar de Samsung (2026-12-15)

Prueba en el S25 Ultra: el temporizador del Reloj de Samsung no aparece. Su notificación (`dumpsys notification --noredact`) no trae `showChronometer`, categoría ni `FLAG_PROMOTED_ONGOING`; usa extras propios de One UI:
`android.ongoingActivityNoti.style` (Integer), `android.ongoingActivityNoti.nowbarPrimaryInfo` ("Temporizador"), `android.ongoingActivityNoti.secondaryInfo` ("5 m / 8:33 p.m."), `android.ongoingActivityNoti.chronometerRemoteView` (RemoteViews con el `Chronometer`, tag `android.ongoingActivityNoti.chronometerRemoteViewTag`), además de acciones normales ("Cancelar", "Pausar"). El resumen de grupo (`GROUP_SUMMARY`) trae el mismo `style` pero sin contenido y ya se descarta.

Decisión:
- Una notificación con `android.ongoingActivityNoti.style` cuenta como actividad igual que `FLAG_PROMOTED_ONGOING` (también cubre apps de terceros integradas en la Now Bar).
- Título: `EXTRA_TITLE` y, si falta, `nowbarPrimaryInfo`; texto: `EXTRA_TEXT` y, si falta, `secondaryInfo` (mismas reglas de privacidad).
- Contador: en `platform/`, se aplica la `chronometerRemoteView` fuera de pantalla (`RemoteViews.apply` en el hilo principal, sin añadirla a ninguna ventana), se localiza el primer `Chronometer` y se leen `base` (reloj `elapsedRealtime`) e `isCountDown`, convertidos a epoch (`base - elapsedRealtime() + currentTimeMillis()`). Si falla, sin contador: se muestran título y `secondaryInfo`.
- Tipo: con contador → `Timer`; sin contador → `Other`.
