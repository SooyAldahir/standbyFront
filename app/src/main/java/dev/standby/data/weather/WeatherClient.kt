package dev.standby.data.weather

import dev.standby.domain.model.HourlyWeatherForecast
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.WeatherCondition

data class ApproximateCoordinates(
    val latitude: Double,
    val longitude: Double,
)

interface ApproximateLocationProvider {
    suspend fun getApproximateLocation(): ApproximateCoordinates?
}

data class OpenMeteoForecast(
    val temperatureCelsius: Double,
    val highCelsius: Double,
    val lowCelsius: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val hourly: List<HourlyWeatherForecast>,
)

interface WeatherClient {
    suspend fun fetchForecast(latitude: Double, longitude: Double): OpenMeteoForecast
    suspend fun geocodeCity(query: String): SavedWeatherLocation?
}
