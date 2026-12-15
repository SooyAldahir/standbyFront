package dev.standby.domain.model

import java.time.LocalDateTime

enum class TemperatureUnit { Celsius, Fahrenheit }

data class SavedWeatherLocation(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
)

enum class WeatherCondition {
    Clear,
    PartlyCloudy,
    Cloudy,
    Fog,
    Drizzle,
    Rain,
    FreezingRain,
    Snow,
    Showers,
    Thunderstorm,
    Unknown,
}

data class HourlyWeatherForecast(
    val time: LocalDateTime,
    val temperatureCelsius: Double,
    val condition: WeatherCondition,
)

data class WeatherSnapshot(
    /** Null when coordinates came from device approximate location rather than a named city. */
    val locationName: String?,
    val temperatureCelsius: Double,
    val highCelsius: Double,
    val lowCelsius: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val hourly: List<HourlyWeatherForecast>,
    val updatedAtMillis: Long,
)
