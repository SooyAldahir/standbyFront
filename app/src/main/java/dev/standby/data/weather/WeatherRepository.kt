package dev.standby.data.weather

import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.WeatherSnapshot
import dev.standby.domain.roundCoordinate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface WeatherRepositoryState {
    data object Disabled : WeatherRepositoryState
    data object NoLocation : WeatherRepositoryState
    data class Loading(val cached: WeatherSnapshot? = null) : WeatherRepositoryState
    data class Available(val snapshot: WeatherSnapshot) : WeatherRepositoryState
    data class Error(val lastKnown: WeatherSnapshot? = null) : WeatherRepositoryState
}

sealed interface GeocodingResult {
    data class Found(val location: SavedWeatherLocation) : GeocodingResult
    data object NotFound : GeocodingResult
    data object Error : GeocodingResult
}

data class WeatherRequest(
    val enabled: Boolean,
    val useApproximateLocation: Boolean,
    val savedLocation: SavedWeatherLocation?,
)

/**
 * Fetches weather from Open-Meteo only when opted in and actively collected.
 * Keeps the last successful forecast in memory and refreshes every 30 minutes while observed.
 */
class WeatherRepository(
    private val weatherClient: WeatherClient,
    private val approximateLocationProvider: ApproximateLocationProvider,
    private val nowMillisProvider: () -> Long = System::currentTimeMillis,
    private val refreshIntervalMillis: Long = DEFAULT_REFRESH_INTERVAL_MILLIS,
    private val errorRetryIntervalMillis: Long = DEFAULT_ERROR_RETRY_INTERVAL_MILLIS,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val cacheLock = Any()
    private var cachedEntry: CachedWeather? = null

    fun observeWeather(request: WeatherRequest): Flow<WeatherRepositoryState> {
        if (!request.enabled) return flowOf(WeatherRepositoryState.Disabled)

        return flow {
            while (true) {
                val target = resolveTargetLocation(request)
                if (target == null) {
                    emit(WeatherRepositoryState.NoLocation)
                    return@flow
                }

                val key = CacheKey(target.latitude, target.longitude)
                val cached = readCached(key)
                val now = nowMillisProvider()
                if (cached != null) {
                    val ageMillis = (now - cached.snapshot.updatedAtMillis).coerceAtLeast(0L)
                    if (ageMillis < refreshIntervalMillis) {
                        val snapshotWithName = cached.snapshot.copy(locationName = target.locationName)
                        emit(WeatherRepositoryState.Available(snapshotWithName))
                        delay(refreshIntervalMillis - ageMillis)
                        continue
                    }
                }

                val staleSnapshot = cached?.snapshot?.copy(locationName = target.locationName)
                emit(WeatherRepositoryState.Loading(cached = staleSnapshot))

                val freshSnapshot = try {
                    val forecast = weatherClient.fetchForecast(target.latitude, target.longitude)
                    WeatherSnapshot(
                        locationName = target.locationName,
                        temperatureCelsius = forecast.temperatureCelsius,
                        highCelsius = forecast.highCelsius,
                        lowCelsius = forecast.lowCelsius,
                        condition = forecast.condition,
                        isDay = forecast.isDay,
                        hourly = forecast.hourly,
                        updatedAtMillis = nowMillisProvider(),
                    )
                } catch (error: CancellationException) {
                    throw error
                } catch (_: IOException) {
                    emit(WeatherRepositoryState.Error(lastKnown = staleSnapshot))
                    delay(errorRetryIntervalMillis)
                    continue
                } catch (_: RuntimeException) {
                    emit(WeatherRepositoryState.Error(lastKnown = staleSnapshot))
                    delay(errorRetryIntervalMillis)
                    continue
                }

                writeCached(key, freshSnapshot)
                emit(WeatherRepositoryState.Available(freshSnapshot))
                delay(refreshIntervalMillis)
            }
        }.flowOn(dispatcher)
    }

    suspend fun geocodeCity(query: String): GeocodingResult {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return GeocodingResult.NotFound
        return withContext(dispatcher) {
            try {
                val location = weatherClient.geocodeCity(trimmed)
                if (location != null) GeocodingResult.Found(location) else GeocodingResult.NotFound
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                GeocodingResult.Error
            } catch (_: RuntimeException) {
                GeocodingResult.Error
            }
        }
    }

    fun clearCache() {
        synchronized(cacheLock) {
            cachedEntry = null
        }
    }

    private suspend fun resolveTargetLocation(request: WeatherRequest): TargetLocation? {
        if (request.useApproximateLocation) {
            val approximate = try {
                approximateLocationProvider.getApproximateLocation()
            } catch (error: CancellationException) {
                throw error
            } catch (_: RuntimeException) {
                null
            }
            if (approximate != null) {
                return TargetLocation(
                    locationName = null,
                    latitude = roundCoordinate(approximate.latitude),
                    longitude = roundCoordinate(approximate.longitude),
                )
            }
        }
        val saved = request.savedLocation ?: return null
        return TargetLocation(
            locationName = saved.cityName,
            latitude = roundCoordinate(saved.latitude),
            longitude = roundCoordinate(saved.longitude),
        )
    }

    private fun readCached(key: CacheKey): CachedWeather? = synchronized(cacheLock) {
        cachedEntry?.takeIf { it.key == key }
    }

    private fun writeCached(key: CacheKey, snapshot: WeatherSnapshot) {
        synchronized(cacheLock) {
            cachedEntry = CachedWeather(key, snapshot)
        }
    }

    private data class TargetLocation(
        val locationName: String?,
        val latitude: Double,
        val longitude: Double,
    )

    private data class CacheKey(val latitude: Double, val longitude: Double)
    private data class CachedWeather(val key: CacheKey, val snapshot: WeatherSnapshot)

    companion object {
        const val DEFAULT_REFRESH_INTERVAL_MILLIS = 30L * 60L * 1_000L
        const val DEFAULT_ERROR_RETRY_INTERVAL_MILLIS = 5L * 60L * 1_000L
    }
}
