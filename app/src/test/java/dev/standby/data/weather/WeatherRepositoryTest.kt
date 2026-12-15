package dev.standby.data.weather

import dev.standby.domain.model.HourlyWeatherForecast
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.WeatherCondition
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDateTime

class WeatherRepositoryTest {

    @Test
    fun disabledRequest_doesNotCallLocationOrNetwork() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val client = FakeWeatherClient()
        val locationProvider = FakeApproximateLocationProvider(ApproximateCoordinates(40.42, -3.70))
        val repository = WeatherRepository(
            weatherClient = client,
            approximateLocationProvider = locationProvider,
            dispatcher = dispatcher,
        )

        val state = repository.observeWeather(
            WeatherRequest(
                enabled = false,
                useApproximateLocation = true,
                savedLocation = SavedWeatherLocation("Madrid", 40.42, -3.70),
            ),
        ).first()

        assertEquals(WeatherRepositoryState.Disabled, state)
        assertEquals(0, client.forecastCalls)
        assertEquals(0, locationProvider.calls)
    }

    @Test
    fun missingCityAndLocation_returnsNoLocation() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val client = FakeWeatherClient()
        val locationProvider = FakeApproximateLocationProvider(null)
        val repository = WeatherRepository(
            weatherClient = client,
            approximateLocationProvider = locationProvider,
            dispatcher = dispatcher,
        )

        val state = repository.observeWeather(
            WeatherRequest(
                enabled = true,
                useApproximateLocation = true,
                savedLocation = null,
            ),
        ).first()

        assertEquals(WeatherRepositoryState.NoLocation, state)
        assertEquals(0, client.forecastCalls)
        assertEquals(1, locationProvider.calls)
    }

    @Test
    fun cachesWithin30MinutesAndRefreshesAfterWindow() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var nowMillis = 1_000_000L
        val client = FakeWeatherClient()
        val repository = WeatherRepository(
            weatherClient = client,
            approximateLocationProvider = FakeApproximateLocationProvider(null),
            nowMillisProvider = { nowMillis },
            refreshIntervalMillis = 30L * 60L * 1_000L,
            dispatcher = dispatcher,
        )
        val request = WeatherRequest(
            enabled = true,
            useApproximateLocation = false,
            savedLocation = SavedWeatherLocation("Madrid", 40.42, -3.70),
        )

        val firstVisit = repository.observeWeather(request).take(2).toList()
        assertEquals(WeatherRepositoryState.Loading(null), firstVisit[0])
        assertTrue(firstVisit[1] is WeatherRepositoryState.Available)
        assertEquals(1, client.forecastCalls)

        // Return 10 minutes later -> served from memory without network fetch
        nowMillis += 10L * 60L * 1_000L
        val secondVisit = repository.observeWeather(request).take(1).toList()
        assertTrue(secondVisit.single() is WeatherRepositoryState.Available)
        assertEquals(1, client.forecastCalls)

        // Return 31 minutes after initial fetch -> refreshes
        nowMillis += 21L * 60L * 1_000L
        val staleVisit = repository.observeWeather(request).take(2).toList()
        assertTrue(staleVisit[0] is WeatherRepositoryState.Loading)
        assertTrue(staleVisit[1] is WeatherRepositoryState.Available)
        assertEquals(2, client.forecastCalls)
    }

    @Test
    fun approximateLocationFallsBackToSavedCityWhenUnavailable() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val client = FakeWeatherClient()
        val locationProvider = FakeApproximateLocationProvider(ApproximateCoordinates(19.4326, -99.1332))
        val repository = WeatherRepository(
            weatherClient = client,
            approximateLocationProvider = locationProvider,
            dispatcher = dispatcher,
        )
        val savedCity = SavedWeatherLocation("Madrid", 40.42, -3.70)
        val request = WeatherRequest(
            enabled = true,
            useApproximateLocation = true,
            savedLocation = savedCity,
        )

        val fromApprox = repository.observeWeather(request).take(2).last() as WeatherRepositoryState.Available
        assertNull(fromApprox.snapshot.locationName)
        assertEquals(19.43 to -99.13, client.lastRequestedCoordinates)

        // Approximate location unavailable -> falls back to saved city
        locationProvider.coordinates = null
        val fromCity = repository.observeWeather(request).take(2).last() as WeatherRepositoryState.Available
        assertEquals("Madrid", fromCity.snapshot.locationName)
        assertEquals(40.42 to -3.7, client.lastRequestedCoordinates)
    }

    @Test
    fun networkFailurePreservesLastKnownSnapshot() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var nowMillis = 10_000L
        val client = FakeWeatherClient()
        val repository = WeatherRepository(
            weatherClient = client,
            approximateLocationProvider = FakeApproximateLocationProvider(null),
            nowMillisProvider = { nowMillis },
            refreshIntervalMillis = 30L * 60L * 1_000L,
            dispatcher = dispatcher,
        )
        val request = WeatherRequest(
            enabled = true,
            useApproximateLocation = false,
            savedLocation = SavedWeatherLocation("Madrid", 40.42, -3.70),
        )

        val initial = repository.observeWeather(request).take(2).last() as WeatherRepositoryState.Available
        assertEquals(10_000L, initial.snapshot.updatedAtMillis)

        nowMillis += 31L * 60L * 1_000L
        client.failForecast = true
        val afterFailure = repository.observeWeather(request).take(2).last() as WeatherRepositoryState.Error
        assertEquals(initial.snapshot, afterFailure.lastKnown)
    }

    @Test
    fun geocodeCity_mapsFoundNotFoundAndError() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val client = FakeWeatherClient()
        val repository = WeatherRepository(
            weatherClient = client,
            approximateLocationProvider = FakeApproximateLocationProvider(null),
            dispatcher = dispatcher,
        )

        assertEquals(GeocodingResult.NotFound, repository.geocodeCity("   "))

        val foundLocation = SavedWeatherLocation("Sevilla", 37.39, -5.98)
        client.geocodingResult = foundLocation
        assertEquals(GeocodingResult.Found(foundLocation), repository.geocodeCity("Sevilla"))

        client.geocodingResult = null
        assertEquals(GeocodingResult.NotFound, repository.geocodeCity("CiudadInexistente"))

        client.failGeocoding = true
        assertEquals(GeocodingResult.Error, repository.geocodeCity("Madrid"))
    }

    private class FakeApproximateLocationProvider(
        var coordinates: ApproximateCoordinates?,
    ) : ApproximateLocationProvider {
        var calls = 0
            private set

        override suspend fun getApproximateLocation(): ApproximateCoordinates? {
            calls++
            return coordinates
        }
    }

    private class FakeWeatherClient : WeatherClient {
        var forecastCalls = 0
            private set
        var lastRequestedCoordinates: Pair<Double, Double>? = null
            private set
        var failForecast = false
        var failGeocoding = false
        var geocodingResult: SavedWeatherLocation? = null

        override suspend fun fetchForecast(latitude: Double, longitude: Double): OpenMeteoForecast {
            forecastCalls++
            lastRequestedCoordinates = latitude to longitude
            if (failForecast) throw IOException("offline")
            return OpenMeteoForecast(
                temperatureCelsius = 18.4,
                highCelsius = 21.0,
                lowCelsius = 11.5,
                condition = WeatherCondition.PartlyCloudy,
                isDay = true,
                hourly = listOf(
                    HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 16, 0), 19.0, WeatherCondition.Clear),
                    HourlyWeatherForecast(LocalDateTime.of(2026, 12, 15, 17, 0), 18.0, WeatherCondition.PartlyCloudy),
                ),
            )
        }

        override suspend fun geocodeCity(query: String): SavedWeatherLocation? {
            if (failGeocoding) throw IOException("offline")
            return geocodingResult
        }
    }
}
