# Matriz de pruebas manuales — Standby (Fase 5.1)

Dispositivo de referencia: **Samsung Galaxy S25 Ultra (SM-S938B, One UI)**.
Marca cada fila en la columna **Resultado S25 Ultra** con `OK`, `Fallo` (y breve nota) o `N/A`.

## Activación automática, carga y orientación

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| Carga y desconexión (app abierta) | Abre Standby (pantalla de ajustes) con *Activación automática* activada. Coloca el teléfono en horizontal y conecta el cargador. Espera ~2 s. Después desconecta el cargador. | Entra automáticamente en `StandbyActivity` tras ~1,5 s estable. Al desconectar el cargador sale de inmediato. | |
| Protección de batería (carga detenida al 80 %) | Con la protección de batería activa y la carga detenida al 80 % pero el cable conectado, coloca el teléfono en horizontal. | Se sigue considerando conectado (`EXTRA_PLUGGED`) y Standby permanece activo sin salir. | |
| Orientación horizontal / vertical | En Standby abierto automáticamente (cargando), gira el teléfono a vertical y mantén >1 s. Vuelve a girar a horizontal (~2 s). | Sale tras ~1 s en vertical y vuelve a entrar tras ~1,5 s en horizontal. | |
| Cambio de lado horizontal (`LandscapeLeft` ↔ `LandscapeRight`) | Con Standby activo en horizontal (cargando), gira el teléfono 180° al otro lado horizontal. | No se cierra Standby; la orientación se adapta al nuevo lado sin parpadeos. | |
| Movimientos leves / plano sobre la mesa | Con Standby activo en horizontal, muévelo ligeramente (<30°) y luego apóyalo plano boca arriba sobre una mesa. | La histéresis evita cierres por movimientos pequeños; plano sobre la mesa conserva el último estado estable. | |
| Salida manual y re-armado | Deja que Standby se abra solo al cargar en horizontal. Cierra manualmente Standby (botón atrás/cerrar) manteniendo el cable y horizontal. Después gira a vertical (o desconecta) y vuelve a horizontal cargando. | Tras salir a mano no se reabre en bucle. Vuelve a abrirse automáticamente solo después de que la condición haya pasado a inactiva. | |
| Rotación automática **activada** (Dream) | Activa la rotación automática del sistema. Configura Standby como salvapantallas (*Mientras se carga*). Conecta el cargador en horizontal y deja que arranque el salvapantallas (o usa *Vista previa*). | El salvapantallas muestra la experiencia completa en horizontal nativa (sin rotación artificial), con gestos y pager operativos. | |
| Rotación automática **desactivada** (Dream) | Desactiva la rotación automática del sistema. Conecta el cargador y coloca el teléfono en horizontal (prueba ambos lados) cuando arranque el salvapantallas. | Aunque la ventana del dream siga en vertical, el contenido completo se dibuja rotado ±90° según el lado y los gestos del pager responden en la orientación correcta. En vertical muestra solo el reloj. | |
| App cerrada (pantalla bloqueada/apagada) | Con *Activación automática*, *Notificaciones* y *Notificaciones a pantalla completa* activas, cierra Standby por completo de recientes. Bloquea y apaga la pantalla. Coloca el teléfono en horizontal y conecta el cargador. | `JobScheduler` dispara la activación y abre Standby (salvapantallas o `StandbyActivity`) sin tener que abrir la app manualmente. Anotar latencia aproximada. | |
| App cerrada (pantalla encendida en uso) | Con Standby cerrado y la pantalla desbloqueada en otra app, conecta el cargador. | No interrumpe bruscamente la app en uso; aparece la notificación emergente *"Standby listo. Toca para iniciar"* y al tocarla abre Standby. | |
| Activación automática desactivada | Desactiva *Activación automática* en ajustes. Conecta el cargador en horizontal con la app abierta y también en el salvapantallas. | Con la app abierta no entra solo; en el salvapantallas muestra únicamente el reloj y no dispara la notificación al cargar. | |

## Permisos

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| `POST_NOTIFICATIONS` concedido / denegado / denegado permanentemente | Al activar *Activación automática*: 1) deniega la primera vez; 2) vuelve a intentar y deniega permanentemente; 3) toca la fila *Notificaciones* para abrir ajustes del sistema y concédelo. | La fila refleja el estado (*Toca para permitirlas* vs *Permitidas*); tras denegación permanente abre los ajustes de notificaciones de la app sin crash. | |
| `USE_FULL_SCREEN_INTENT` (Android 14+) | Con *Activación automática* activa, toca *Notificaciones a pantalla completa*, revoca el permiso y vuelve; luego concédelo y vuelve. | El subtítulo cambia entre *Toca para permitirlas* y *Permitidas* al volver a la pantalla de ajustes. | |
| Acceso a notificaciones (sideload / ajustes restringidos) | Instala el APK release por copia manual (si aplica). Activa *Música* o *Notificaciones* y pulsa *Conceder*. Desbloquea *Permitir ajustes restringidos* en *Info de la app → ⋮* y activa Standby en Acceso a notificaciones. | Con acceso denegado, Música y Notificaciones muestran su aviso correspondiente y el botón de acceso. Al concederlo, el estado pasa a *Concedido* y ambos módulos muestran datos reales. | |
| `READ_CALENDAR` concedido / denegado / denegado permanentemente | Activa *Calendario*: 1) deniega el diálogo; 2) vuelve a pedirlo desde Ajustes o desde Calendar View y deniega definitivamente; 3) pulsa *Abrir ajustes* y concédelo. | Muestra estados diferenciados (*denegado* vs *denegado permanentemente*), ofrece abrir los ajustes de la app y al concederlo carga los eventos inmediatamente al volver. | |

## Música y letras

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| Sin sesión de música activa | Con acceso a notificaciones concedido y sin ningún reproductor activo, abre la página de Música en Standby. | Muestra el estado vacío *"Nada en reproducción"* con fondo negro AMOLED y sin controles rotos. | |
| Sesión sin metadatos | Reproduce audio desde una fuente sin título/artista (p. ej. un reproductor web básico o audio sin etiquetas) y abre Música. | Muestra el aviso *"La sesión activa no comparte los datos de la canción"* sin cerrar la app ni mostrar valores `null`. | |
| Sesión sin portada | Reproduce una pista local o streaming sin carátula de álbum y abre Música. | Muestra el icono sustituto de portada, fondo negro AMOLED puro (sin artefactos) y el resto de metadatos y controles operativos. | |
| Reproducción normal con portada y controles | Reproduce una canción en Spotify / YouTube Music con portada. Prueba *Pausa/Reproducir*, *Siguiente* y *Anterior*. | Muestra carátula grande a la izquierda, fondo desenfocado con scrim oscuro, barra de onda animada solo al reproducir, tiempos transcurrido/total actualizándose cada segundo y controles funcionales. | |
| Letras desactivadas (LRCLIB opt-in off) | Con *Buscar letras con LRCLIB* desactivado, abre Música con una canción en reproducción. | No realiza peticiones de red ni muestra el botón/panel de letras. | |
| Letra sincronizada (LRC) y karaoke | Activa *Buscar letras con LRCLIB*. Reproduce una canción conocida con letra sincronizada y toca *Ver letras*. | Cambia suavemente a cabecera compacta con miniatura, muestra la letra sincronizada con la línea activa centrada verticalmente (incluidas primera y última línea) y progreso karaoke carácter a carácter fluido. | |
| Letra plana (sin tiempos) | Reproduce una canción que solo tenga letra plana en LRCLIB y abre *Ver letras*. | Muestra la letra desplazable en formato de texto plano sin errores de sincronización. | |
| Pista instrumental | Reproduce una pista instrumental reconocida por LRCLIB con *Ver letras* activo. | Muestra el estado *"Pista instrumental"* dentro del panel de letra sin perder el modo letra. | |
| Sin letra encontrada / sin red | 1) Reproduce una pista inexistente en LRCLIB; 2) desactiva Wi-Fi y datos móviles y cambia a otra canción no cacheada. | Muestra *"No se encontraron letras"* o *"No se pudieron cargar las letras"* (sin crash ni bloqueo) tras el timeout de 5 s; el modo letra sigue seleccionado. | |
| Cambio de canción | Con Música en modo portada y luego en modo letra, salta a la siguiente canción desde Standby y también desde la app reproductora. | Actualiza título, artista, portada, huella de onda y fondo con crossfade; si estaba en modo letra, permanece en modo letra y carga/cancela limpiamente la letra de la nueva canción. | |

## Calendario

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| Calendario con permiso denegado | Activa *Calendario*, deniega `READ_CALENDAR` y ve a la página de Calendario en Standby. | Muestra el estado de permiso requerido con botón para solicitarlo o abrir ajustes. | |
| Calendario vacío | Con permiso concedido y sin eventos en los próximos 7 días, abre Calendar View. | Muestra la fecha actual y el estado discreto *"Sin eventos próximos"*. | |
| Calendario con eventos (normales, día completo y multi-día) | Crea un evento hoy con hora, un evento de todo el día y un evento multi-día en los próximos 7 días (más uno cancelado o en calendario oculto). Abre Calendar View. | Muestra el próximo evento destacado y la lista ordenada; los eventos de día completo muestran *"Todo el día"*; los cancelados y de calendarios ocultos no aparecen. Al añadir/editar un evento, la vista se actualiza sola. | |

## Notificaciones

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| Notificaciones normales y filtrado | Con *Notificaciones* activado y acceso concedido, recibe notificaciones de mensajería/otras apps mientras reproduces música y tienes notificaciones continuas/en curso. | Muestra hasta 20 notificaciones recientes con icono, nombre de app, título, texto resumido y hora. Excluye la propia Standby, controles multimedia, servicios en primer plano, resúmenes de grupo y ongoing. | |
| Notificaciones privadas / secretas | En el sistema, configura una app con contenido oculto en pantalla de bloqueo (`PRIVATE`) o recibe una notificación `SECRET`. | Las `PRIVATE` muestran `publicVersion` o *"Contenido oculto"*; las `SECRET` no se muestran. | |
| Ocultar notificación y desactivar módulo | En Notifications View, mantén pulsada una notificación para ocultarla. Luego desactiva el interruptor *Notificaciones* en ajustes y vuelve a activarlo. | Ocultar la retira solo de Standby (sigue en la barra del sistema). Al desactivar el módulo se vacía la lista en memoria. | |

## Personalización, estilo nocturno, pantalla y restablecimiento

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| Estilos de reloj, acento, formato 12/24 h, fecha y día | Cambia cada uno de los 5 estilos, los 4 colores de acento, 12/24 h y los switches de fecha y día. Verifica en `StandbyActivity` y en el salvapantallas. | Todos los cambios se reflejan en Activity y Dream. El color de acento tiñe únicamente el reloj; Música mantiene blanco/grises neutros. | |
| Estilo nocturno | Selecciona el estilo de reloj *Nocturno*. Abre `StandbyActivity` y también el salvapantallas. Después sal de Standby. | Toda la experiencia (reloj, música, calendario, notificaciones) se renderiza en rojo, sin fondo desenfocado de portada, y el brillo desciende en Activity (0,05) y en Dream (`isScreenBright = false`). Al salir, el brillo del sistema se restaura. | |
| Restablecer ajustes y persistencia | Cambia varios ajustes, cierra la app desde recientes y ábrela de nuevo. Después toca *Restablecer configuración*, cancela una vez y luego confirma. | Los ajustes persisten tras cerrar y reabrir la app (también en build release con R8). Al confirmar el restablecimiento, todos vuelven a sus valores por defecto (incluyendo *Buscar letras con LRCLIB* desactivado). | |
| Mantener pantalla encendida y apagado tras X minutos | 1) Desactiva *Mantener pantalla encendida* y abre Standby. 2) Actívalo y selecciona *Apagar pantalla tras: 30 minutos*; toca la pantalla antes de que venza el tiempo y vuelve a dejarlo sin tocar. | Sin *Mantener pantalla encendida*, la pantalla respeta el tiempo de espera del sistema. Con el temporizador activo, la pantalla permanece encendida y se apaga tras el plazo configurado (reiniciando la cuenta al tocar). | |
| Pixel shift | Deja Standby abierto en el reloj durante al menos 6–10 minutos observando la posición respecto a los bordes. | El contenido se desplaza sutilmente (hasta 5 dp cada 3 min) de forma suave y sin cortes ni desbordamientos. | |

## Página de widgets (dos pilas)

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| Orden del pager y apertura inicial | Con *Mostrar página de widgets* activo (por defecto), abre Standby desde *Iniciar Standby* y desde el salvapantallas. Desliza hacia la derecha (a la página izquierda). Luego desactiva *Mostrar página de widgets* y vuelve a abrir Standby. | Standby siempre abre en la página **Reloj**, aunque **Widgets** esté a su izquierda. Deslizando a la izquierda aparece la página Widgets con dos pilas. Al desactivar el ajuste, la página Widgets desaparece. | |
| Desplazamiento vertical e indicador de puntos | En la página Widgets, desliza verticalmente cada pila por separado y suelta. Espera 3 s sin tocar. | Cada pila se desplaza de forma independiente. El indicador vertical de puntos aparece al deslizar y se desvanece suavemente tras ~2 s. | |
| Rotación inteligente | Activa *Rotación inteligente* en ajustes. Abre la página Widgets y no toques la pantalla durante ~2 min. Luego interactúa con una pila justo antes del cambio. | La pila izquierda avanza a los ~60 s y la derecha ~30 s después (desfasadas), y siguen rotando cada ~60 s. Nunca rotan mientras se mantiene pulsado o se desliza, y el temporizador de la pila tocada se reinicia. | |
| Reloj analógico pequeño y segundero | Observa el widget de reloj analógico con distinto color de acento. Activa y desactiva *Segundero en el reloj analógico*. | Esfera limpia en `Canvas` sin texto de marca, coloreada con el acento del reloj (rojo en modo nocturno). Sin segundero avanza al minuto; con segundero avanza cada segundo solo mientras es visible. | |
| Widget de calendario | Prueba el widget de calendario: 1) sin permiso `READ_CALENDAR`; 2) con permiso y sin eventos hoy/mañana; 3) con 2–3 eventos hoy y mañana. | Muestra día de la semana y número grande. Sin permiso ofrece el botón para solicitarlo; sin eventos muestra mensaje discreto; con eventos lista hasta 3 de hoy/mañana en tonos neutros. | |
| Widget de clima (opt-in, ciudad, ubicación aproximada y sin red) | 1) Con *Clima con Open-Meteo* desactivado, abre el widget y toca *Abrir ajustes*. 2) Activa el clima, guarda una ciudad (p. ej. Madrid) y cambia °C/°F. 3) Activa *Usar ubicación aproximada* y concede/deniega `ACCESS_COARSE_LOCATION`. 4) Activa modo avión tras cargar el clima y espera/reabre tras >30 min. | Sin configurar ofrece abrir ajustes. Con ciudad muestra temperatura, icono, máx./mín., nombre de ciudad y próximas 5 horas en °C o °F. Con permiso de ubicación usa coordenadas aproximadas (2 decimales); sin permiso/ubicación vuelve a la ciudad. Sin red conserva el último dato con su hora de actualización. | |
| Widget de batería | Conecta cargador de pared, USB, cargador inalámbrico y desconecta (también prueba con protección al 80 %). | Porcentaje grande con anillo de progreso y etiqueta acorde (`Cargando (corriente)`, `Cargando (USB)`, `Carga inalámbrica`, `Conectado`, `En batería`, `Batería completa`) actualizada al instante. | |
| Widget de próxima alarma | Programa una alarma dentro de 24 h (hoy y mañana) y luego desactívala o ponla a >24 h. | Muestra hora grande con *Hoy* o *Mañana*; si no hay alarma en las próximas 24 h muestra *Sin alarmas*. | |
| Personalización de pilas y pila vacía | En *Ajustes → Widgets*, activa/desactiva widgets y reordénalos con los botones subir/bajar en Pila izquierda y Pila derecha. Deja una pila vacía. Luego pulsa *Restablecer configuración*. | El orden y selección se reflejan en Standby y persisten tras cerrar la app; la pila vacía muestra *"Sin widgets en esta pila"*. Al restablecer vuelven a `[Reloj, Próxima alarma, Batería]` y `[Clima, Calendario]` con clima desactivado. | |
| Modo nocturno y accesibilidad en Widgets | Activa estilo *Nocturno* o deja la habitación a oscuras (modo nocturno automático). Activa TalkBack y explora cada widget y sus acciones personalizadas. | Toda la página Widgets (incluidos los 5 widgets y bordes) pasa a rojo sobre negro AMOLED sin fondos de color. Cada widget anuncia su resumen y cada pila ofrece acciones accesibles *Siguiente widget* / *Widget anterior*. | |

## Página de Fotos

| Caso | Pasos | Resultado esperado | Resultado S25 Ultra |
|---|---|---|---|
| Elegir fotos, pase automático y toque | En *Ajustes → Módulos*, activa *Fotos* y pulsa *Elegir fotos* seleccionando varias fotos (incluyendo alguna con orientación EXIF girada y una panorámica). Abre Standby y desliza a la derecha del Reloj. Espera 30 s y luego toca la pantalla. Después vuelve a elegir otro grupo de fotos. | La página aparece entre Reloj y Música (Standby sigue abriendo en Reloj). Las fotos se muestran a pantalla completa (`Crop`) y derechas, con fundido de ~1,2 s cada 30 s en orden aleatorio; tocar pasa a la siguiente y reinicia los 30 s; la hora y fecha se leen abajo a la izquierda; la segunda selección sustituye a la anterior y la panorámica no dispara consumo de memoria. | |
| Reiniciar el teléfono | Con varias fotos elegidas, reinicia completamente el teléfono. Al encender, abre Standby (Activity y salvapantallas) y ve a la página Fotos. | Todas las fotos elegidas siguen cargando con normalidad gracias al permiso persistente de URI, sin volver a pedir selección. | |
| Borrar una foto de la galería | Con 2–3 fotos elegidas, borra una desde la galería del teléfono (vaciando la papelera) y abre la página Fotos. Luego borra todas las restantes. | La foto borrada se salta automáticamente sin parpadeo ni crash. Si todas fallan o se borran, aparece el estado vacío con el botón *Elegir fotos* que abre Ajustes. | |
| Revocar acceso / quitar todas / restablecer | 1) En Ajustes pulsa *Quitar todas* y confirma. 2) Vuelve a elegir fotos y pulsa *Restablecer configuración*. 3) Prueba revocar permisos persistentes o desactivar *Fotos*. | *Quitar todas* pide confirmación, libera permisos y deja el contador en *"Ninguna foto elegida"*. *Restablecer configuración* libera los permisos persistentes, borra la lista y desactiva *Fotos*. | |
| Modo nocturno en Fotos | Con fotos activas, activa el estilo *Nocturno* o apaga la luz de la habitación (modo nocturno automático) y luego vuelve a iluminar. | La foto se oscurece con un scrim negro al 92 % (sin deslumbrar) y solo la hora y fecha quedan en rojo, con transición suave; al salir de la oscuridad vuelve la foto normal. | |
| Una sola foto elegida | Elige exactamente 1 foto y deja abierta la página Fotos durante >1 minuto; toca la pantalla varias veces. | La foto permanece fija y estable sin recargas cada 30 s, sin fundidos innecesarios y sin rotación infinita. | |
