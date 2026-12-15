package dev.standby.domain

import dev.standby.domain.model.HourlyWeatherForecast
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.WeatherCondition
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.round
import kotlin.math.roundToInt

/** Maps Open-Meteo WMO weather interpretation codes into domain [WeatherCondition] values. */
fun mapWmoWeatherCode(code: Int): WeatherCondition = when (code) {
    0 -> WeatherCondition.Clear
    1, 2 -> WeatherCondition.PartlyCloudy
    3 -> WeatherCondition.Cloudy
    45, 48 -> WeatherCondition.Fog
    51, 53, 55 -> WeatherCondition.Drizzle
    56, 57, 66, 67 -> WeatherCondition.FreezingRain
    61, 63, 65 -> WeatherCondition.Rain
    71, 73, 75, 77, 85, 86 -> WeatherCondition.Snow
    80, 81, 82 -> WeatherCondition.Showers
    95, 96, 99 -> WeatherCondition.Thunderstorm
    else -> WeatherCondition.Unknown
}

/** Rounds a geographic coordinate to 2 decimal places (~1.1 km precision) for privacy. */
fun roundCoordinate(value: Double): Double {
    if (!value.isFinite()) return 0.0
    val rounded = round(value * 100.0) / 100.0
    return if (rounded == 0.0) 0.0 else rounded
}

fun convertTemperature(celsius: Double, unit: TemperatureUnit): Int = when (unit) {
    TemperatureUnit.Celsius -> celsius.roundToInt()
    TemperatureUnit.Fahrenheit -> (celsius * 9.0 / 5.0 + 32.0).roundToInt()
}

fun formatTemperature(celsius: Double, unit: TemperatureUnit): String =
    "${convertTemperature(celsius, unit)}°"

/**
 * Selects the next [count] hourly forecast entries strictly after the current hour.
 */
fun selectUpcomingHourlyForecast(
    currentTime: LocalDateTime,
    entries: List<HourlyWeatherForecast>,
    count: Int = 5,
): List<HourlyWeatherForecast> {
    if (count <= 0) return emptyList()
    val nextHourStart = currentTime.truncatedTo(ChronoUnit.HOURS).plusHours(1)
    return entries
        .asSequence()
        .filter { !it.time.isBefore(nextHourStart) }
        .sortedBy(HourlyWeatherForecast::time)
        .take(count)
        .toList()
}
