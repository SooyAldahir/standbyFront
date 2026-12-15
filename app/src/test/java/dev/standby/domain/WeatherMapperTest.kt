package dev.standby.domain

import dev.standby.domain.model.HourlyWeatherForecast
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class WeatherMapperTest {

    @Test
    fun mapWmoWeatherCode_mapsStandardWmoGroupsAndUnknowns() {
        assertEquals(WeatherCondition.Clear, mapWmoWeatherCode(0))
        assertEquals(WeatherCondition.PartlyCloudy, mapWmoWeatherCode(1))
        assertEquals(WeatherCondition.PartlyCloudy, mapWmoWeatherCode(2))
        assertEquals(WeatherCondition.Cloudy, mapWmoWeatherCode(3))
        assertEquals(WeatherCondition.Fog, mapWmoWeatherCode(45))
        assertEquals(WeatherCondition.Fog, mapWmoWeatherCode(48))
        listOf(51, 53, 55).forEach { code ->
            assertEquals(WeatherCondition.Drizzle, mapWmoWeatherCode(code))
        }
        listOf(56, 57, 66, 67).forEach { code ->
            assertEquals(WeatherCondition.FreezingRain, mapWmoWeatherCode(code))
        }
        listOf(61, 63, 65).forEach { code ->
            assertEquals(WeatherCondition.Rain, mapWmoWeatherCode(code))
        }
        listOf(71, 73, 75, 77, 85, 86).forEach { code ->
            assertEquals(WeatherCondition.Snow, mapWmoWeatherCode(code))
        }
        listOf(80, 81, 82).forEach { code ->
            assertEquals(WeatherCondition.Showers, mapWmoWeatherCode(code))
        }
        listOf(95, 96, 99).forEach { code ->
            assertEquals(WeatherCondition.Thunderstorm, mapWmoWeatherCode(code))
        }
        assertEquals(WeatherCondition.Unknown, mapWmoWeatherCode(-1))
        assertEquals(WeatherCondition.Unknown, mapWmoWeatherCode(42))
    }

    @Test
    fun roundCoordinate_limitsToTwoDecimalsAndNormalizesNegativeZero() {
        assertEquals(40.42, roundCoordinate(40.41678), 0.0001)
        assertEquals(-3.7, roundCoordinate(-3.70379), 0.0001)
        assertEquals(0.0, roundCoordinate(-0.001), 0.0)
        assertEquals(0.0, roundCoordinate(Double.NaN), 0.0)
        assertEquals(0.0, roundCoordinate(Double.POSITIVE_INFINITY), 0.0)
    }

    @Test
    fun temperatureConversionAndFormatting_supportCelsiusAndFahrenheit() {
        assertEquals(0, convertTemperature(0.0, TemperatureUnit.Celsius))
        assertEquals(32, convertTemperature(0.0, TemperatureUnit.Fahrenheit))
        assertEquals(68, convertTemperature(20.0, TemperatureUnit.Fahrenheit))
        assertEquals(14, convertTemperature(-10.0, TemperatureUnit.Fahrenheit))
        assertEquals("21°", formatTemperature(20.6, TemperatureUnit.Celsius))
        assertEquals("70°", formatTemperature(21.1, TemperatureUnit.Fahrenheit))
    }

    @Test
    fun selectUpcomingHourlyForecast_picksNextHoursAfterCurrentHourAcrossMidnight() {
        val current = LocalDateTime.of(2026, 12, 15, 22, 15)
        val entries = listOf(
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 21, 0), 10.0, WeatherCondition.Clear),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 22, 0), 11.0, WeatherCondition.Clear),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 23, 0), 12.0, WeatherCondition.PartlyCloudy),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 16, 0, 0), 11.0, WeatherCondition.Cloudy),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 16, 1, 0), 10.0, WeatherCondition.Rain),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 16, 2, 0), 9.0, WeatherCondition.Rain),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 16, 3, 0), 8.0, WeatherCondition.Fog),
            HourlyWeatherForecast(LocalDateTime.of(2026, 12, 16, 4, 0), 8.0, WeatherCondition.Fog),
        )

        val selected = selectUpcomingHourlyForecast(current, entries, count = 5)
        assertEquals(5, selected.size)
        assertEquals(
            listOf(23, 0, 1, 2, 3),
            selected.map { it.time.hour },
        )
    }
}
