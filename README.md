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