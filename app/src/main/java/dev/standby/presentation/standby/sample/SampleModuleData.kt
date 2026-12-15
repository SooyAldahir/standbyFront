// Datos exclusivos para @Preview. Standby en ejecución siempre usa repositorios del sistema.
package dev.standby.presentation.standby.sample

import dev.standby.domain.model.CalendarEvent
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.PlaybackStatus
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.music.MusicUiState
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
        canPlayPause = true,
        canSkipPrevious = true,
        canSkipNext = true,
    )

    val calendar = CalendarUiState(
        upcomingEvents = sampleEvents(),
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

}
