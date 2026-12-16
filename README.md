# Standby (Android)

Aplicación Android nativa (Kotlin + Jetpack Compose) que convierte el teléfono en una pantalla de mesita inteligente cuando carga en horizontal: reloj con cinco estilos, música con letras opcionales, calendario y notificaciones recientes. Pensada para pantallas AMOLED, sin backend, sin analítica y con privacidad local.

---

## Instalación y uso

### Requisitos

- **Dispositivo:** Android 10 (API 29) o superior. Probada en Samsung Galaxy S25 Ultra (SM-S938B, One UI).
- **Para compilar desde el código fuente:**
  - Android Studio 2026.2.2 o superior (JBR 25 incluido) y Android SDK instalado (con `sdk.dir` definido en `local.properties` en la raíz del proyecto, archivo ignorado por Git).
  - `adb` (en `~/Library/Android/sdk/platform-tools`) si quieres instalar por USB.

### Compilación (debug y release)

En macOS con Android Studio, exporta el JBR antes de invocar Gradle:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

#### Compilar APK debug

```bash
./gradlew assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.

#### Compilar APK release (con R8 y reducción de recursos)

El tipo `release` activa R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) y aplica `app/proguard-rules.pro`.

1. **Crear un keystore local** (una sola vez, fuera del repositorio o con un nombre `.jks` ignorado por `.gitignore`):

   ```bash
   keytool -genkeypair -v \
     -keystore standby-release.jks \
     -storetype PKCS12 \
     -keyalg RSA \
     -keysize 2048 \
     -validity 10000 \
     -alias standby
   ```

2. **Configurar `keystore.properties`** en la raíz del proyecto a partir de `keystore.properties.example` (ambos `keystore.properties` y `*.jks`/`*.keystore` están en `.gitignore`; nunca guardes contraseñas en el repositorio):

   ```properties
   storeFile=/ruta/absoluta/o/relativa/a/standby-release.jks
   storePassword=tu_contrasena_del_keystore
   keyAlias=standby
   keyPassword=tu_contrasena_de_la_clave
   ```

3. **Compilar release:**

   ```bash
   ./gradlew assembleRelease
   ```

   - Si `keystore.properties` existe y está completo, se genera el APK firmado en `app/build/outputs/apk/release/app-release.apk`.
   - Si `keystore.properties` no existe, la compilación no falla y genera un APK sin firmar (`app-release-unsigned.apk`), que no se podrá instalar en un dispositivo hasta firmarlo.

#### Pruebas y análisis estático

```bash
./gradlew testDebugUnitTest lintDebug
```

### Instalación en el dispositivo

- **Con `adb` (recomendado):** evita el bloqueo de *Ajustes restringidos* de Android 13+.
  ```bash
  # Debug (compila e instala)
  ./gradlew installDebug

  # O instalando directamente el APK debug o release firmado
  adb install -r app/build/outputs/apk/release/app-release.apk
  ```
- **Copiando el APK manualmente (sideload):** copia `app-release.apk` (o `app-debug.apk`) al teléfono, ábrelo desde el gestor de archivos y autoriza *Instalar aplicaciones desconocidas* si Android lo solicita.

### "Ajustes restringidos" en Android 13+ (acceso a notificaciones)

En Android 13 o superior, si instalas el APK manualmente fuera de una tienda (sin usar `adb install`), el sistema bloquea por seguridad el interruptor de **Acceso a notificaciones** (necesario para los módulos de Notificaciones y Música).

Para desbloquearlo:
1. Abre **Ajustes → Aplicaciones → Standby** (o mantén pulsado el icono de la app → **Info de la app**).
2. Toca el menú **⋮** en la esquina superior derecha.
3. Pulsa **Permitir ajustes restringidos** y autentícate con huella/PIN.
4. Vuelve a Standby y concede el **Acceso a notificaciones**.

> **Nota para Samsung One UI:** en algunos modelos con One UI la opción **Permitir ajustes restringidos** del menú **⋮** solo aparece después de intentar activar una primera vez el acceso a notificaciones y ver el aviso de ajuste restringido. Si instalas con `adb install`, este paso no hace falta.

### Activar el salvapantallas y la activación automática

1. **Salvapantallas del sistema (vía principal):**
   - Ve a **Ajustes → Pantalla → Salvapantallas → Standby** (o toca el botón **Configurar salvapantallas** dentro de Standby).
   - En **Cuándo iniciar**, selecciona **Mientras se carga**.
2. **Activación automática al cargar:**
   - Deja activado **Activación automática** en Standby.
   - **Con la app abierta:** entra y sale sola al conectar el cargador y girar el teléfono a horizontal (con *debounce* e histéresis para evitar parpadeos).
   - **Con la app cerrada:** además de que el sistema lance el salvapantallas cuando se apaga la pantalla, Standby programa un trabajo de `JobScheduler` al cargar que publica una notificación a pantalla completa para lanzar el salvapantallas de forma inmediata. Para ello, concede **Notificaciones** y **Notificaciones a pantalla completa** desde las filas correspondientes en la pantalla de ajustes de Standby.

### Permisos utilizados

Todos los permisos declarados en `app/src/main/AndroidManifest.xml`:

| Permiso / declaración | Tipo | Para qué se usa | Cuándo se pide |
|---|---|---|---|
| `POST_NOTIFICATIONS` | Runtime (Android 13+) | Publicar la notificación que lanza Standby automáticamente al conectar el cargador con la app cerrada. | Al activar **Activación automática** o desde la fila *Notificaciones* en ajustes. |
| `USE_FULL_SCREEN_INTENT` | Acceso especial (Android 14+) | Permitir que la notificación de activación al cargar abra Standby directamente sobre la pantalla apagada o bloqueada. | El usuario lo concede en Ajustes desde la fila *Notificaciones a pantalla completa* (visible con *Activación automática* activa). |
| `RECEIVE_BOOT_COMPLETED` | Normal | Mantener programado tras reiniciar el dispositivo el trabajo persistente de `JobScheduler` para la activación al cargar. | Concedido al instalar; solo se programa el trabajo si *Activación automática* está activa. |
| `READ_CALENDAR` | Runtime (peligroso) | Leer los eventos de los próximos 7 días en calendarios visibles (solo lectura). | Solo al activar el módulo **Calendario** o al pulsar el botón de permiso en la vista o el widget de Calendario. |
| `ACCESS_COARSE_LOCATION` | Runtime (peligroso) | Obtener una ubicación aproximada (redondeada a 2 decimales) para consultar el clima sin usar GPS ni Play Services. | Solo si el usuario activa **Clima con Open-Meteo** y marca **Usar ubicación aproximada** (opcional; si se deniega, usa la ciudad configurada). |
| `INTERNET` | Normal | Consultar letras de canciones en `lrclib.net` y pronóstico/geocodificación en `open-meteo.com`. | Declarado en el manifest, pero **nunca se realiza ninguna conexión** salvo que el usuario active explícitamente *Buscar letras con LRCLIB* (Música visible) o *Clima con Open-Meteo* (Widgets visible o búsqueda manual de ciudad en ajustes). Ambos están desactivados por defecto. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` (`StandbyNotificationListener`) | Acceso especial | Leer las notificaciones activas (en memoria), detectar actividades en curso y consultar/controlar las sesiones multimedia de otras apps mediante `MediaSessionManager`. | Cuando el usuario activa **Actividades en curso**, **Notificaciones** o **Música**, mediante el botón *Conceder* que abre el acceso a notificaciones del sistema. |
| `BIND_DREAM_SERVICE` (`StandbyDreamService`) | Del sistema | Registrar Standby como salvapantallas interactivo de Android. | Nunca se pide en diálogo; el usuario elige Standby en *Ajustes → Pantalla → Salvapantallas*. |
| `BIND_JOB_SERVICE` (`ChargingActivationJobService`) | Del sistema | Permitir que `JobScheduler` ejecute el trabajo de activación al cargar. | Interno del sistema; no requiere acción del usuario. |
| `<queries>` (`MAIN` / `LAUNCHER`) | Visibilidad de paquetes (Android 11+) | Resolver el nombre y el icono de las apps que reproducen música o emiten notificaciones sin usar `QUERY_ALL_PACKAGES`. | Implícito en el manifest. |
| Fotos (selector del sistema) | Sin permiso | Mostrar hasta 50 fotos elegidas por el usuario mediante `PickMultipleVisualMedia` y permiso persistente de URI de solo lectura. | Solo al activar **Fotos** y pulsar *Elegir fotos*; acceso solo a las fotos elegidas, sin copiar archivos ni pedir permisos de almacenamiento. |

- **No se solicitan:** `ACCESS_FINE_LOCATION` (ubicación precisa), `READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`, `BLUETOOTH_CONNECT`, `RECORD_AUDIO` (micrófono), `SYSTEM_ALERT_WINDOW` (superposición), `WAKE_LOCK`, `FOREGROUND_SERVICE*` ni `QUERY_ALL_PACKAGES`.
- **Privacidad y copias de seguridad:** `android:allowBackup="false"`, `android:fullBackupContent="false"` y `res/xml/data_extraction_rules.xml` excluyen todos los datos de copias en la nube y transferencias entre dispositivos (API 29+). Las notificaciones, la caché de letras y la caché de clima viven únicamente en memoria y nunca se escriben en disco.

### Funciones disponibles

- **Página de widgets (dos pilas):** colocada a la izquierda del reloj (Standby sigue abriendo en el reloj), con dos pilas independientes deslizables en vertical, indicador de puntos que aparece al deslizar y se desvanece a los ~2 s, rotación inteligente opcional (cada ~60 s sin tocar, desfasadas entre sí) y orden configurable desde ajustes. Incluye cinco widgets propios —**reloj analógico** (en `Canvas`, con el acento elegido y segundero opcional desactivado por defecto), **calendario** (fecha grande y próximos 2–3 eventos de hoy/mañana), **clima** (opt-in con Open-Meteo, °C/°F, ciudad geocodificada o ubicación aproximada a 2 decimales, máx./mín. y próximas 5 horas), **batería del teléfono** (anillo de progreso y tipo de carga por `EXTRA_PLUGGED`) y **próxima alarma** (ventana de 24 h)— y permite añadir hasta **4 widgets de otras apps** al final de las pilas (selector propio con widgets de Samsung primero, vista previa, confirmación estándar `ACTION_APPWIDGET_BIND` y pantalla de configuración si el proveedor la ofrece). Los widgets propios respetan el modo nocturno rojo sin fondos de color; los ajenos se atenúan de noche con un scrim negro al 85 % y la hora en rojo encima, y solo escuchan actualizaciones mientras la página de widgets está visible y activa.

- **Reloj:** 5 estilos (*Minimalista*, *Números grandes*, *Elegante*, *Con fecha* y *Nocturno*), formato de 12/24 h o del sistema, fecha, día de la semana e indicador discreto de la próxima alarma del sistema (solo si suena en las próximas 24 h) configurables, y 4 colores de acento aplicados únicamente al reloj. El estilo *Nocturno* —y el **modo nocturno automático** basado en el sensor de luz ambiental con histéresis y transición suave— tiñen toda la experiencia de rojo y reducen el brillo sin cambiar el estilo de reloj guardado.
- **Fotos (opt-in):** página a pantalla completa colocada entre Reloj y Música (desactivada por defecto). Permite elegir hasta 50 fotos con el selector del sistema sin permisos de almacenamiento; nunca copia imágenes ni las saca del dispositivo (solo guarda sus URIs con permiso persistente de lectura). Muestra un pase aleatorio cada 30 s con fundido de 1,2 s, avanza al tocar reiniciando el temporizador, superpone hora y fecha abajo a la izquierda con sombra suave y en modo nocturno oscurece la foto con un scrim negro al 92 % dejando solo la hora en rojo.
- **Protección de pantalla AMOLED:** fondo negro puro, *pixel shift* sutil (hasta 5 dp cada 3 min), opción de mantener pantalla encendida y temporizador de apagado automático (*Nunca*, *30 min*, *1 h*, *2 h*, reiniciado al tocar).
- **Apagado a oscuras:** con la habitación a oscuras (< 1 lux sostenido durante 60 s), cubre Standby en negro puro con fundido de 600 ms y reduce el brillo al mínimo en la actividad y en el salvapantallas, suscribiendo el acelerómetro únicamente mientras la pantalla está en negro. Despierta (en modo nocturno rojo si está activo) con movimiento del teléfono o un golpe en la mesita, al tocar (el primer toque solo despierta sin pulsar el contenido), cuando aparece o cambia una actividad en curso, o al encender la luz (> 15 lux sostenido 3 s). Tras despertar a oscuras, vuelve a negro a los 10 s sin eventos. Activo por defecto en Ajustes (*Apagar a oscuras*) y operativo aunque el modo nocturno automático esté desactivado.
- **Música:** muestra portada, título, artista, app reproductora, tiempos transcurrido/total y controles (*anterior*, *reproducir/pausar*, *siguiente*) según las acciones que exponga la sesión activa. Incluye fondo desenfocado derivado de la portada (compatible desde API 29) y una barra de progreso en forma de onda.
- **Letras (opcional, LRCLIB):** desactivadas por defecto. Al activarlas, consulta `lrclib.net` (`/api/get` y respaldo `/api/search` a ±3 s, timeout de 5 s, caché LRU en memoria de 20 canciones). Soporta letras sincronizadas (LRC y enhanced LRC con marcas por palabra), letras planas e indicación de pista instrumental, con efecto karaoke y persistencia en memoria del modo letra al cambiar de canción.
- **Calendario:** muestra la fecha actual, el próximo evento destacado y los eventos de los próximos 7 días de calendarios visibles (excluyendo cancelados), incluyendo eventos de día completo y multi-día.
- **Notificaciones:** muestra hasta 20 notificaciones recientes en memoria (excluyendo la propia app, servicios en primer plano, notificaciones continuas, resúmenes de grupo y controles multimedia), respetando la visibilidad privada/secreta y permitiendo ocultar entradas en Standby mediante pulsación larga.
- **Actividades en curso:** superposición a pantalla completa sobre Standby (activa por defecto; funciona aunque la página de *Notificaciones* esté desactivada siempre que exista acceso a notificaciones) que muestra hasta 5 actividades en memoria —temporizadores/cronómetros con contador grande que actualiza cada segundo, navegación (p. ej. Google Maps) y pedidos con barra de progreso— junto a los botones originales de la notificación. Con varias activas permite desplazarse en vertical; deslizar hacia abajo oculta la actividad hasta que cambie de estado, y en modo nocturno todo pasa a rojo apagado.
- **Activación automática y manual:** botón *Iniciar Standby* para uso inmediato, entrada/salida automática con la app abierta, salvapantallas del sistema (incluso rotando el contenido ±90° si la rotación automática está bloqueada) y lanzamiento al conectar el cargador con la app cerrada.

### Limitaciones conocidas

- **Activación del salvapantallas por el sistema:** Android solo lanza el `DreamService` cuando la pantalla se apaga por inactividad según el tiempo de espera configurado (en Samsung, pulsar el botón de encendido muestra el Always On Display propio). Además, algunos fabricantes ocultan el menú de salvapantallas.
- **Activación inmediata con la app cerrada:** depende de `JobScheduler` (`requiresCharging`), cuya latencia controla el sistema (puede variar de segundos a minutos), y de una notificación con *full-screen intent*. En Android 14+ requiere autorizar *Notificaciones a pantalla completa*; si el teléfono está desbloqueado y en uso, aparece como notificación emergente en lugar de interrumpir la pantalla.
- **Protección de batería de Samsung (límite al 80 %):** cuando el sistema detiene la carga al alcanzar el límite, el estado pasa a `NOT_CHARGING`, pero el cable sigue conectado (`EXTRA_PLUGGED`); Standby sigue considerándolo conectado a propósito.
- **Letras vía LRCLIB:** la cobertura y exactitud dependen por completo del catálogo público de LRCLIB; requiere conexión a internet y enviar título, artista, álbum y duración únicamente cuando el usuario activa la opción.
- **Karaoke estimado por reparto fonético:** cuando una letra LRC solo trae marcas por línea (sin marcas de palabra `<mm:ss.xx>`), el progreso carácter a carácter se estima mediante pesos fonéticos y una curva temporal; no analiza el audio real.
- **Onda de progreso decorativa:** la barra de onda usa una huella determinista por canción y pulsa mientras se reproduce; no lee la salida de audio del sistema para evitar pedir el permiso de micrófono (`RECORD_AUDIO`).
- **Metadatos multimedia según el reproductor:** algunas apps o navegadores no exponen portada, duración o posición; la interfaz tolera campos ausentes.
- **Notificaciones en Android 15+:** el sistema oculta automáticamente contenidos sensibles (como códigos OTP) a los listeners de notificaciones. Ocultar una notificación en Standby solo la retira de la vista de Standby, no de la barra del sistema.
- **Orientación fija en pantallas grandes (Android 16+):** `StandbyActivity` fija `sensorLandscape`, pero Android 16+ ignora las orientaciones fijas en pantallas de ≥ 600 dp (tablets o plegables desplegados); en teléfonos como el S25 Ultra se sigue aplicando.
- **Brillo mínimo y modo nocturno automático:** el nivel real de atenuación depende del panel y de las políticas del fabricante. El modo nocturno automático requiere que el dispositivo tenga sensor de luz ambiental (`Sensor.TYPE_LIGHT`); si no dispone de él, el ajuste queda deshabilitado.
- **Apagado a oscuras (sin apagado físico del panel):** Android no permite que una app normal apague físicamente el panel y lo vuelva a encender por movimiento sin permisos de administrador ni salir del salvapantallas. Standby mantiene la pantalla activa mostrando negro puro (píxeles apagados en AMOLED) con brillo mínimo (`0f` en `StandbyActivity` / `isScreenBright = false` en `StandbyDreamService`) para lograr un despertar instantáneo; en pantallas no AMOLED la retroiluminación puede apreciarse ligeramente. Requiere sensor de luz ambiental (`Sensor.TYPE_LIGHT`); si no existe, el ajuste queda deshabilitado.
- **Próxima alarma:** depende de las alarmas publicadas por el reloj del sistema o apps compatibles mediante `AlarmManager.getNextAlarmClock()` y solo se muestra si está programada dentro de las próximas 24 horas.
- **Clima (opt-in vía Open-Meteo):** desactivado por defecto. Requiere conexión a internet y envía únicamente coordenadas aproximadas (redondeadas a 2 decimales) a `open-meteo.com`, con caché en memoria y refresco cada 30 min solo mientras la página Widgets es visible. La precisión y disponibilidad dependen del servicio público de Open-Meteo.
- **Batería de dispositivos Bluetooth:** el widget de batería muestra únicamente el teléfono mediante `ACTION_BATTERY_CHANGED`; no consulta auriculares ni relojes Bluetooth porque requeriría el permiso `BLUETOOTH_CONNECT` y APIs no uniformes entre fabricantes.
- **Página de Fotos (selección manual):** para evitar pedir permisos amplios de almacenamiento (`READ_MEDIA_IMAGES`), las fotos se eligen manualmente mediante el selector del sistema (máximo 50; volver a elegir sustituye la selección anterior). No se renueva automáticamente con nuevas fotos de la galería ni admite vídeos o Live Photos; las fotos borradas o con acceso revocado se omiten automáticamente.
- **Actividades en curso (señales estándar y Samsung Now Bar):** detecta apps que publican notificaciones fijas con señales estándar de Android (`FLAG_PROMOTED_ONGOING` en Android 16+, cronómetro visible, categorías de navegación/cronómetro o Google Maps) y, en dispositivos Samsung con One UI, el formato **Now Bar** (`android.ongoingActivityNoti.*`, leyendo el contador del `Chronometer` sin mostrar su vista); una barra de progreso por sí sola no basta (salvo si está promovida o en Now Bar) para evitar que copias de seguridad o descargas tapen el reloj al cargar. No renderiza mapas, flechas de giro ni vistas personalizadas (`RemoteViews`) ni imágenes propias de cada app; ignora notificaciones fijas genéricas (VPN, sincronización, carga, servicios del sistema) y controles multimedia, y respeta la privacidad de notificaciones privadas/secretas manteniéndolas únicamente en memoria.
- **Widgets de otras apps (`AppWidgetHost`):** algunos widgets del fabricante (p. ej. ciertos widgets de Samsung) pueden estar restringidos al launcher del sistema (One UI Home) y mostrar su vista de error estándar o no actualizarse fuera de él. Como el contenido de un widget ajeno no se puede teñir de rojo, en modo nocturno se oscurece bajo un scrim negro al 85 % con la hora en rojo encima. Se admiten hasta 4 widgets ajenos en total colocados al final de cada pila (sin redimensionado manual ni widgets en pantalla de bloqueo); si se desinstala la app proveedora, la tarjeta muestra *"Widget no disponible"* y su id se limpia automáticamente al abrir Ajustes.

---

# standbyFront
# PROMPT MAESTRO — ANDROID STANDBY EXPERIENCE

## 1. ROL Y RESPONSABILIDAD

Actúa como un desarrollador Android Senior especializado en Kotlin, Jetpack Compose, arquitectura Android, diseño UI/UX y optimización de aplicaciones móviles.

Tu responsabilidad es diseñar y desarrollar una aplicación Android funcional que replique la experiencia StandBy de Apple, adaptándola al ecosistema Android.

No quiero únicamente una demostración visual ni un prototipo con botones que no funcionan. Quiero una aplicación real, funcional, estable y suficientemente bien estructurada para instalarla en un dispositivo físico.

Trabaja como si fueras responsable técnico del proyecto.

Debes tomar decisiones técnicas razonables, evitar complejidad innecesaria y priorizar la experiencia del usuario.

## 2. CONTEXTO Y PROPÓSITO DEL PROYECTO

Android no cuenta de manera uniforme con una experiencia ambiental equivalente al modo StandBy de Apple.

El propósito de esta aplicación es ofrecer una experiencia similar: cuando el usuario coloca su teléfono en posición horizontal mientras está conectado a un cargador, el dispositivo debe convertirse en una pequeña pantalla inteligente de escritorio o mesita de noche.

La aplicación debe permitir consultar:

- Hora y fecha.
- Información del calendario.
- Reproducción de música.
- Información de la canción y su portada.
- Letras de canciones cuando estén disponibles.
- Notificaciones.
- Diferentes presentaciones visuales del reloj.

El proyecto es principalmente de uso personal y recreativo. No se busca crear un producto comercial complejo.

**Principio fundamental: mantener la aplicación sencilla, elegante, funcional y ligera.**

No agregues funcionalidades solamente porque técnicamente sea posible implementarlas.

## 3. NOMBRE Y CONCEPTO VISUAL

Nombre provisional: Standby.

El nombre debe mantenerse centralizado para facilitar su modificación posteriormente.

Concepto visual:

- Minimalista.
- Moderno.
- Elegante.
- Inspiración en Apple StandBy, sin copiar literalmente su interfaz.
- Apariencia premium.
- Adaptación a pantallas AMOLED.
- Uso de fondos oscuros y tonos neutros.
- Tipografía limpia y legible.
- Animaciones sutiles y transiciones fluidas.

La aplicación debe sentirse como una función nativa del teléfono, no como una aplicación convencional abierta en pantalla.

Evita interfaces saturadas, exceso de botones, bordes innecesarios y configuraciones excesivamente detalladas.

## 4. STACK TECNOLÓGICO

Utiliza exclusivamente tecnologías nativas de Android para aprovechar correctamente las capacidades del sistema operativo.

Tecnologías principales:

- Kotlin.
- Jetpack Compose.
- Material 3, con personalización visual.
- Android SDK.
- Coroutines y Flow.
- ViewModel.
- Navigation Compose, únicamente si resulta necesario.
- DataStore para preferencias.
- Media3 y APIs de Android MediaSession para integración multimedia cuando corresponda.
- Android Calendar Provider para consultar eventos.
- NotificationListenerService para recibir notificaciones autorizadas.

Arquitectura:

Utiliza una arquitectura modular y mantenible, preferentemente basada en separación por capas:

- Presentation: interfaces y componentes visuales.
- Domain: modelos y lógica de negocio.
- Data: acceso a información y fuentes de datos.
- Platform: integraciones específicas con Android.

No implementes Clean Architecture de manera exagerada. La arquitectura debe ser proporcional al tamaño del proyecto.

Requisitos:

- Sin backend.
- Sin autenticación.
- Sin registro de usuarios.
- Sin bases de datos remotas.
- Sin dependencias innecesarias.
- Configuración sencilla.
- Compatibilidad desde Android 10 (API 29), salvo que una dependencia justifique otro mínimo.

Utiliza versiones estables y compatibles de las dependencias.

## 5. FUNCIONALIDADES PRINCIPALES

### 5.1. Activación automática del modo Standby

Esta es la funcionalidad central de la aplicación.

La aplicación debe detectar dos condiciones:

1. El dispositivo está conectado a una fuente de alimentación.
2. El dispositivo se encuentra en orientación horizontal.

Cuando ambas condiciones se cumplan, debe activarse la experiencia Standby.

Cuando alguna de las condiciones deje de cumplirse, debe salir del modo Standby o regresar al comportamiento anterior según la configuración del usuario.

Consideraciones:

- Detectar conexión y desconexión del cargador.
- Detectar orientación horizontal y vertical.
- Evitar activaciones accidentales.
- Evitar transiciones repetitivas cuando el dispositivo se mueve ligeramente.
- Permitir activar el modo manualmente desde la aplicación.
- Permitir desactivar la activación automática.
- Respetar las restricciones de ejecución en segundo plano de Android.
- Si Android impide abrir automáticamente la actividad, proporcionar una alternativa compatible y explicar al usuario cómo habilitar el comportamiento disponible en su dispositivo.

No mantengas servicios activos permanentemente sin necesidad.

### 5.2. Experiencia principal: reloj

El reloj será el elemento visual más importante.

Debe contar con diferentes estilos generales de presentación:

- Digital minimalista.
- Digital de números grandes.
- Reloj con tipografía elegante.
- Reloj con fecha y día de la semana.
- Reloj nocturno con tonos rojizos y brillo visual reducido.

Configuraciones permitidas:

- Formato de 12 o 24 horas.
- Mostrar u ocultar fecha.
- Mostrar u ocultar día de la semana.
- Seleccionar entre algunos estilos prediseñados.
- Seleccionar entre algunos colores o temas generales.

No implementar personalización individual de cada dígito, sombras, contornos, gradientes o parámetros tipográficos avanzados.

La configuración debe ser sencilla.

### 5.3. Módulo de música

Crear una vista dedicada a la reproducción multimedia.

La aplicación debe detectar las sesiones multimedia activas de otras aplicaciones compatibles con Android.

Mostrar:

- Portada del álbum.
- Nombre de la canción.
- Artista.
- Nombre de la aplicación reproductora.
- Estado de reproducción.
- Barra de progreso, cuando esté disponible.
- Botón de reproducción y pausa.
- Canción anterior.
- Canción siguiente.

La interfaz debe actualizarse automáticamente cuando cambie la canción.

No desarrollar un reproductor musical propio ni descargar música.

La finalidad es controlar y visualizar la reproducción de aplicaciones externas como Spotify, YouTube Music y otros reproductores compatibles.

#### Letras de canciones

Cuando exista una fuente de letras compatible, mostrar las letras en una interfaz agradable y sincronizada si se dispone de información temporal.

Consideraciones importantes:

- No asumir que todas las aplicaciones multimedia proporcionan letras.
- No intentar extraer información privada de otras aplicaciones.
- No utilizar técnicas de scraping frágiles.
- Si las letras no están disponibles, mostrar una alternativa visual con la portada, el artista y la canción.
- Mantener una arquitectura que permita incorporar posteriormente un proveedor de letras compatible.

Las letras son una funcionalidad complementaria, no una dependencia para que el módulo musical funcione.

### 5.4. Calendario

Implementar una vista de calendario sencilla.

Mostrar:

- Fecha actual.
- Próximo evento.
- Hora del evento.
- Nombre del evento.
- Indicador de eventos próximos.

Permitir consultar los siguientes eventos del calendario del dispositivo.

Utilizar Android Calendar Provider.

Solicitar permisos solamente cuando el usuario active esta funcionalidad.

Si no existen eventos, mostrar un mensaje discreto.

No desarrollar un calendario completo ni permitir administrar eventos desde la aplicación en esta primera versión.

### 5.5. Notificaciones

Implementar un módulo de notificaciones recientes.

Utilizar NotificationListenerService y solicitar al usuario el acceso correspondiente desde los ajustes de Android.

Mostrar:

- Nombre de la aplicación que genera la notificación.
- Icono de la aplicación, cuando esté disponible.
- Título.
- Contenido resumido.
- Hora de recepción.

Permitir:

- Mostrar las notificaciones recientes.
- Ocultar notificaciones.
- Configurar si se muestran o no en Standby.

Privacidad:

- No almacenar permanentemente el contenido de las notificaciones.
- No enviar información a servidores.
- No acceder a contenido que Android no permita consultar.
- Respetar las notificaciones privadas y sus restricciones.
- Permitir desactivar completamente esta funcionalidad.

### 5.6. Información adicional

Dejar preparada la posibilidad de incorporar información meteorológica en el futuro.

No implementar un servicio meteorológico ni integrar APIs externas durante la primera versión.

## 6. DISEÑO Y EXPERIENCIA DE USUARIO

La aplicación tendrá dos contextos principales:

**A. Aplicación de configuración**

Es la interfaz convencional donde el usuario puede:

- Configurar el comportamiento automático.
- Elegir el estilo del reloj.
- Configurar el formato de hora.
- Activar o desactivar módulos.
- Autorizar accesos.
- Consultar el estado de los permisos.

Debe tener un diseño moderno, sencillo y ordenado.

**B. Experiencia Standby**

Es la interfaz ambiental que aparece cuando se cumplen las condiciones de activación.

Debe aprovechar toda la pantalla horizontal.

Diseño esperado:

- Información distribuida de forma equilibrada.
- Reloj grande y legible.
- Widgets de dimensiones proporcionadas.
- Transiciones suaves.
- Fondos oscuros.
- Controles discretos.
- Interacción mediante gestos cuando tenga sentido.

Debe contemplar diferentes tamaños y proporciones de pantalla.

### Distribución de vistas

Implementar inicialmente estas vistas:

1. Clock View: reloj y fecha.
2. Music View: reproducción multimedia y letras.
3. Calendar View: próximos eventos.
4. Notifications View: notificaciones recientes.

Permitir cambiar entre las vistas mediante gestos horizontales o controles discretos.

No es necesario mostrar todas las funcionalidades simultáneamente.

## 7. CONFIGURACIÓN GENERAL

Crear una pantalla de ajustes con las siguientes opciones:

- Activación automática.
- Mantener pantalla encendida.
- Formato de hora.
- Estilo de reloj.
- Tema visual.
- Mostrar calendario.
- Mostrar información musical.
- Mostrar notificaciones.
- Accesos y permisos.
- Restablecer configuración.

Guardar las preferencias localmente.

No crear un panel de configuración excesivamente complejo.

## 8. RENDIMIENTO Y OPTIMIZACIÓN

El rendimiento es una prioridad.

La aplicación debe:

- Evitar procesos en segundo plano innecesarios.
- Evitar consumo excesivo de batería.
- Evitar consultas constantes al sistema.
- Utilizar Flows y observadores cuando corresponda.
- Liberar recursos cuando se abandone el modo Standby.
- Evitar recomposiciones innecesarias en Compose.
- Optimizar imágenes y portadas.
- Evitar fugas de memoria.
- Gestionar correctamente el ciclo de vida de los componentes.

La pantalla debe mantenerse encendida únicamente cuando el modo Standby esté activo y el usuario lo haya permitido.

Implementar una alternativa de brillo nocturno y una opción para apagar la pantalla después de cierto tiempo, si resulta viable.

No asumir que todas las pantallas Android admiten el mismo comportamiento de brillo o atenuación.

## 9. PLAN DE DESARROLLO POR FASES Y SPRINTS

El desarrollo debe ejecutarse por etapas.

No intentes construir todo en una sola ejecución.

Cada sprint debe terminar con una implementación funcional, pruebas y una revisión de calidad.

### FASE 0 — Planificación y arquitectura

Sprint 0.1: análisis técnico.

- Analizar requisitos.
- Identificar limitaciones de Android.
- Definir arquitectura.
- Seleccionar dependencias.
- Definir estructura de paquetes.
- Identificar permisos necesarios.
- Elaborar un plan de implementación.

Entregables:

- Documento de arquitectura.
- Estructura del proyecto.
- Roadmap.
- Lista de dependencias.

No comenzar a desarrollar funcionalidades antes de validar esta estructura.

### FASE 1 — Base de la aplicación y diseño

Sprint 1.1: configuración inicial.

- Crear proyecto Android.
- Configurar Kotlin y Compose.
- Configurar Material 3.
- Crear navegación.
- Definir sistema de temas.
- Implementar componentes reutilizables.

Sprint 1.2: diseño de la experiencia Standby.

- Diseñar Clock View.
- Diseñar Music View con datos simulados.
- Diseñar Calendar View con datos simulados.
- Diseñar Notifications View con datos simulados.
- Implementar transiciones y navegación por gestos.

Criterio de aceptación:

La aplicación debe presentar una experiencia visual completa, aunque todavía utilice datos simulados.

### FASE 2 — Activación automática

Sprint 2.1: detección de condiciones.

- Detectar conexión del cargador.
- Detectar orientación horizontal.
- Implementar un gestor de condiciones.
- Evitar activaciones repetitivas.
- Gestionar los cambios de orientación.

Sprint 2.2: ciclo de vida.

- Activar la experiencia Standby.
- Salir del modo Standby cuando corresponda.
- Mantener pantalla encendida.
- Implementar comportamiento alternativo ante restricciones del sistema.

Criterio de aceptación:

El usuario debe poder colocar el dispositivo horizontalmente mientras se carga y acceder a la experiencia Standby sin tener que navegar manualmente por la aplicación, siempre que las restricciones del dispositivo lo permitan.

### FASE 3 — Integraciones Android

Sprint 3.1: música.

- Detectar sesiones multimedia.
- Obtener metadatos.
- Mostrar portadas.
- Implementar controles.
- Actualizar información en tiempo real.
- Gestionar sesiones no disponibles.

Sprint 3.2: calendario.

- Solicitar permisos.
- Consultar eventos.
- Mostrar próximos eventos.
- Gestionar calendarios vacíos.

Sprint 3.3: notificaciones.

- Implementar NotificationListenerService.
- Gestionar autorización.
- Obtener información disponible.
- Mostrar notificaciones.
- Implementar controles de privacidad.

Criterio de aceptación:

Las tres integraciones deben funcionar con información real del dispositivo.

### FASE 4 — Personalización

Sprint 4.1:

- Implementar estilos de reloj.
- Implementar formato de hora.
- Implementar temas.
- Implementar opciones de visualización.
- Persistir configuraciones mediante DataStore.

Sprint 4.2:

- Integrar letras de canciones cuando exista una fuente viable.
- Implementar estados alternativos.
- Pulir las transiciones.

Criterio de aceptación:

Los cambios realizados en ajustes deben reflejarse correctamente en la experiencia Standby.

### FASE 5 — Pruebas y optimización

Sprint 5.1: pruebas funcionales.

Validar:

- Conexión y desconexión del cargador.
- Cambios de orientación.
- Activación y desactivación.
- Reproducción musical.
- Cambio de canciones.
- Ausencia de metadatos.
- Permisos denegados.
- Calendario sin eventos.
- Notificaciones.
- Persistencia de preferencias.

Sprint 5.2: optimización.

- Revisar consumo de memoria.
- Revisar consumo de batería.
- Detectar errores.
- Corregir problemas visuales.
- Validar distintos tamaños de pantalla.
- Revisar compatibilidad Android.

### FASE 6 — Entrega

Sprint 6.1:

- Generar APK de depuración.
- Generar APK de versión release.
- Revisar configuración de firma.
- Crear documentación.
- Documentar permisos.
- Elaborar instrucciones de instalación.

Entregables finales:

- Código fuente completo.
- APK instalable.
- Documentación técnica.
- Instrucciones de compilación.
- Registro de funcionalidades implementadas.
- Limitaciones conocidas.

## 10. REGLAS DE TRABAJO PARA CLAUDE CODE

Estas instrucciones son obligatorias durante todo el desarrollo:

1. Antes de modificar archivos, analiza la estructura existente del proyecto.
2. No sobrescribas código funcional sin comprenderlo.
3. No generes archivos innecesarios.
4. No implementes funcionalidades fuera del alcance establecido.
5. No utilices datos simulados en las funcionalidades que ya deban conectarse al sistema Android.
6. No declares una funcionalidad como terminada si solamente tiene una interfaz visual.
7. No ocultes errores mediante bloques catch vacíos.
8. Gestiona correctamente permisos, estados nulos y excepciones.
9. Mantén el código legible y modular.
10. Evita abstraer innecesariamente funcionalidades sencillas.
11. Después de cada sprint, compila y ejecuta las pruebas correspondientes.
12. Si algo no es técnicamente viable, explica el motivo y propone la alternativa más sencilla.
13. No avances a una fase posterior si existen errores críticos en la fase actual.
14. Mantén actualizado un archivo PROGRESS.md con las tareas completadas, pendientes y problemas encontrados.
15. Mantén un archivo DECISIONS.md con las decisiones técnicas relevantes.

### Metodología de trabajo

Trabaja en ciclos:

ANALIZAR → PLANIFICAR → IMPLEMENTAR → PROBAR → REVISAR → DOCUMENTAR.

Al comenzar cada sprint:

- Explica brevemente qué vas a construir.
- Identifica los archivos que necesitarás crear o modificar.
- Define los criterios de aceptación.

Al finalizar:

- Resume lo implementado.
- Indica qué pruebas ejecutaste.
- Informa los errores encontrados.
- Actualiza PROGRESS.md.
- Espera autorización antes de comenzar el siguiente sprint.

No solicites confirmación para cada pequeño detalle de implementación. Toma decisiones técnicas razonables dentro del alcance definido.

## 11. CRITERIOS GENERALES DE ACEPTACIÓN

La aplicación se considerará funcionalmente terminada cuando:

- Pueda activarse al conectar el dispositivo a la corriente y colocarlo horizontalmente, dentro de las posibilidades de Android.
- Pueda mostrar diferentes estilos de reloj.
- Pueda mostrar información multimedia de reproductores externos.
- Pueda controlar la reproducción multimedia.
- Pueda mostrar letras cuando estén disponibles.
- Pueda consultar eventos del calendario.
- Pueda mostrar notificaciones autorizadas.
- Pueda mantener preferencias después de cerrar la aplicación.
- Tenga una interfaz consistente y adaptativa.
- No presente errores críticos.
- Pueda instalarse y ejecutarse en un dispositivo Android físico.

## 12. INSTRUCCIÓN INICIAL

Por ahora, NO comiences a escribir toda la aplicación.

Primero analiza este documento y realiza exclusivamente la FASE 0.

Quiero que me entregues:

1. Análisis de viabilidad.
2. Arquitectura propuesta.
3. Estructura de carpetas.
4. Dependencias recomendadas.
5. Permisos necesarios.
6. Limitaciones técnicas identificadas.
7. Roadmap detallado de los sprints.
8. Riesgos técnicos y sus alternativas.

Identifica especialmente las limitaciones relacionadas con la activación automática, reproducción multimedia, acceso a letras y notificaciones.

Una vez presentada la planificación, espera mi autorización para comenzar la FASE 1.

**Recuerda: no estamos construyendo una aplicación enorme. Estamos creando una experiencia StandBy elegante, sencilla y funcional para Android. La calidad de la experiencia importa más que la cantidad de funcionalidades.**