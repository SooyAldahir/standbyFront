// TEMPORAL — se elimina en Sprints 3.1/3.2/3.3
package dev.standby.presentation.standby.sample

import dev.standby.domain.model.CalendarEvent
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.PlaybackStatus
import dev.standby.domain.model.StandbyNotification
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.notifications.NotificationUiItem
import dev.standby.presentation.standby.notifications.NotificationsUiState
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

object SampleModuleData {
    val music = MusicUiState(
        mediaInfo = MediaInfo(
            title = "Niebla de cobre",
            artist = "Dúo Horizonte",
            album = "Mapas para volver",
            appName = "Reproductor local",
            packageName = "dev.standby.sampleplayer",
            playback = PlaybackStatus.Paused,
            positionMs = 81_000L,
            durationMs = 214_000L,
        ),
        artwork = null,
    )

    val calendar = CalendarUiState(
        upcomingEvents = sampleEvents(),
    )

    val notifications = NotificationsUiState(
        notifications = sampleNotifications(),
    )

    private fun sampleEvents(): List<CalendarEvent> {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val allDayStart = now.toLocalDate().plusDays(2).atStartOfDay(zone).toInstant()
        return listOf(
            CalendarEvent(
                id = 1L,
                title = "Revisión del espacio",
                start = now.plusMinutes(48).toInstant(),
                end = now.plusMinutes(108).toInstant(),
                allDay = false,
                colorArgb = 0xFF9A85F8.toInt(),
            ),
            CalendarEvent(
                id = 2L,
                title = "Pausa y café",
                start = now.plusHours(3).toInstant(),
                end = now.plusHours(4).toInstant(),
                allDay = false,
                colorArgb = 0xFF72C5AA.toInt(),
            ),
            CalendarEvent(
                id = 3L,
                title = "Taller de ideas",
                start = now.plusDays(1).withHour(10).withMinute(30).withSecond(0).withNano(0).toInstant(),
                end = now.plusDays(1).withHour(11).withMinute(30).withSecond(0).withNano(0).toInstant(),
                allDay = false,
                colorArgb = 0xFFF0B56B.toInt(),
            ),
            CalendarEvent(
                id = 4L,
                title = "Día de lectura",
                start = allDayStart,
                end = allDayStart.plusSeconds(86_400),
                allDay = true,
                colorArgb = 0xFF83B7ED.toInt(),
            ),
        )
    }

    private fun sampleNotifications(): List<NotificationUiItem> {
        val now = Instant.now()
        return listOf(
            StandbyNotification(
                key = "sample:message",
                packageName = "dev.standby.samplemessages",
                appName = "Mensajes",
                title = "Elena",
                text = "¿Te parece si nos vemos un poco más tarde?",
                postedAt = now.minusSeconds(4 * 60L),
            ),
            StandbyNotification(
                key = "sample:home",
                packageName = "dev.standby.samplehome",
                appName = "Casa",
                title = "Rutina de tarde",
                text = "Las luces del salón están listas para encenderse.",
                postedAt = now.minusSeconds(17 * 60L),
            ),
            StandbyNotification(
                key = "sample:reminder",
                packageName = "dev.standby.samplereminders",
                appName = "Recordatorios",
                title = "Una pausa breve",
                text = "Tómate unos minutos antes de continuar.",
                postedAt = now.minusSeconds(41 * 60L),
            ),
            StandbyNotification(
                key = "sample:mail",
                packageName = "dev.standby.samplemail",
                appName = "Correo",
                title = "Resumen semanal",
                text = "Tu resumen está listo para cuando tengas tiempo.",
                postedAt = now.minusSeconds(68 * 60L),
            ),
            StandbyNotification(
                key = "sample:weather",
                packageName = "dev.standby.sampleweather",
                appName = "Tiempo",
                title = "Tarde templada",
                text = "El resto del día se mantiene estable.",
                postedAt = now.minusSeconds(2 * 60 * 60L),
            ),
        ).map { NotificationUiItem(notification = it, appIcon = null) }
    }
}
