// Datos exclusivos para @Preview. Standby en ejecución siempre usa repositorios del sistema.
package dev.standby.presentation.standby.sample

import dev.standby.domain.model.BatteryChargingState
import dev.standby.domain.model.BatteryStatus
import dev.standby.domain.model.CalendarEvent
import dev.standby.domain.model.ChargingSource
import dev.standby.domain.model.HourlyWeatherForecast
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.PlaybackStatus
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.WeatherCondition
import dev.standby.domain.model.WeatherSnapshot
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.widgets.WeatherUiState
import java.time.LocalDateTime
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

    val battery = BatteryStatus(
        levelPercent = 84,
        chargingState = BatteryChargingState.ChargingWireless,
        chargingSource = ChargingSource.Wireless,
    )

    val weatherSnapshot = WeatherSnapshot(
        locationName = "Madrid",
        temperatureCelsius = 18.4,
        highCelsius = 21.0,
        lowCelsius = 10.5,
        condition = WeatherCondition.PartlyCloudy,
        isDay = true,
        hourly = listOf(
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 16, 0), 19.0, WeatherCondition.Clear),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 17, 0), 18.0, WeatherCondition.PartlyCloudy),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 18, 0), 16.0, WeatherCondition.Cloudy),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 19, 0), 14.0, WeatherCondition.Rain),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 20, 0), 13.0, WeatherCondition.Rain),
        ),
        updatedAtMillis = LocalDateTime.of(2026, 12, 15, 15, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli(),
    )

    val weather = WeatherUiState.Available(
        snapshot = weatherSnapshot,
        unit = TemperatureUnit.Celsius,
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
