package dev.standby.data.weather

import dev.standby.AppConfig
import dev.standby.domain.mapWmoWeatherCode
import dev.standby.domain.model.HourlyWeatherForecast
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.roundCoordinate
import dev.standby.domain.selectUpcomingHourlyForecast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** HTTP client for Open-Meteo forecast and city geocoding using standard HttpURLConnection + org.json. */
class OpenMeteoClient(private val versionName: String) : WeatherClient {

    override suspend fun fetchForecast(latitude: Double, longitude: Double): OpenMeteoForecast =
        withContext(Dispatchers.IO) {
            val roundedLat = roundCoordinate(latitude)
            val roundedLon = roundCoordinate(longitude)
            val url = buildForecastUrl(roundedLat, roundedLon)
            val response = request(url)
            if (response.statusCode !in 200..299) {
                throw IOException("Open-Meteo forecast request failed (${response.statusCode})")
            }
            parseForecast(response.body)
        }

    override suspend fun geocodeCity(query: String): SavedWeatherLocation? =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext null
            val url = "$GEOCODING_API_BASE?name=${URLEncoder.encode(trimmed, "UTF-8")}&count=1&language=es"
            val response = request(url)
            if (response.statusCode !in 200..299) {
                throw IOException("Open-Meteo geocoding request failed (${response.statusCode})")
            }
            parseGeocodingResult(response.body)
        }

    private fun buildForecastUrl(latitude: Double, longitude: Double): String {
        val latText = String.format(Locale.US, "%.2f", latitude)
        val lonText = String.format(Locale.US, "%.2f", longitude)
        return "$FORECAST_API_BASE?" +
            "latitude=$latText" +
            "&longitude=$lonText" +
            "&current=temperature_2m,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code" +
            "&daily=temperature_2m_max,temperature_2m_min" +
            "&timezone=auto" +
            "&forecast_days=2"
    }

    private suspend fun request(url: String): HttpResponse = coroutineScope {
        val connectionRef = AtomicReference<HttpURLConnection?>(null)
        val cancellationRequested = AtomicBoolean(false)
        val requestJob = async(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            connectionRef.set(connection)
            try {
                if (cancellationRequested.get()) throw CancellationException()
                connection.requestMethod = "GET"
                connection.connectTimeout = REQUEST_TIMEOUT_MS
                connection.readTimeout = REQUEST_TIMEOUT_MS
                connection.useCaches = false
                connection.instanceFollowRedirects = true
                connection.setRequestProperty(
                    "User-Agent",
                    "${AppConfig.APP_NAME}/$versionName (https://github.com/SooyAldahir/standbyFront)",
                )
                val statusCode = connection.responseCode
                val body = if (statusCode in 200..299) {
                    connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else {
                    ""
                }
                HttpResponse(statusCode, body)
            } finally {
                connectionRef.compareAndSet(connection, null)
                connection.disconnect()
            }
        }

        try {
            requestJob.await()
        } catch (error: CancellationException) {
            cancellationRequested.set(true)
            connectionRef.get()?.disconnect()
            requestJob.cancel()
            throw error
        }
    }

    private fun parseForecast(body: String): OpenMeteoForecast {
        val root = try {
            JSONObject(body)
        } catch (error: JSONException) {
            throw IOException("Malformed Open-Meteo forecast JSON", error)
        }

        val current = root.optJSONObject("current")
            ?: throw IOException("Missing current weather object in Open-Meteo response")
        val currentTemperature = current.optDouble("temperature_2m", Double.NaN)
        if (!currentTemperature.isFinite()) {
            throw IOException("Missing current temperature in Open-Meteo response")
        }
        val currentCode = if (current.has("weather_code") && !current.isNull("weather_code")) {
            current.optInt("weather_code", -1)
        } else {
            -1
        }
        val isDay = current.optInt("is_day", 1) != 0
        val currentTime = parseLocalDateTime(current.optString("time"))
            ?: throw IOException("Missing current timestamp in Open-Meteo response")

        val (highCelsius, lowCelsius) = parseTodayHighLow(
            daily = root.optJSONObject("daily"),
            todayDateText = currentTime.toLocalDate().toString(),
            fallbackTemperature = currentTemperature,
        )
        val hourlyEntries = parseHourlyEntries(root.optJSONObject("hourly"))
        val upcomingHourly = selectUpcomingHourlyForecast(
            currentTime = currentTime,
            entries = hourlyEntries,
            count = HOURLY_SLOTS_COUNT,
        )

        return OpenMeteoForecast(
            temperatureCelsius = currentTemperature,
            highCelsius = highCelsius,
            lowCelsius = lowCelsius,
            condition = mapWmoWeatherCode(currentCode),
            isDay = isDay,
            hourly = upcomingHourly,
        )
    }

    private fun parseTodayHighLow(
        daily: JSONObject?,
        todayDateText: String,
        fallbackTemperature: Double,
    ): Pair<Double, Double> {
        if (daily == null) return fallbackTemperature to fallbackTemperature
        val times = daily.optJSONArray("time")
        val maxValues = daily.optJSONArray("temperature_2m_max")
        val minValues = daily.optJSONArray("temperature_2m_min")
        var targetIndex = 0
        if (times != null) {
            for (index in 0 until times.length()) {
                if (times.optString(index) == todayDateText) {
                    targetIndex = index
                    break
                }
            }
        }
        val high = maxValues?.optDouble(targetIndex, Double.NaN)?.takeIf(Double::isFinite)
            ?: fallbackTemperature
        val low = minValues?.optDouble(targetIndex, Double.NaN)?.takeIf(Double::isFinite)
            ?: fallbackTemperature
        return high to low
    }

    private fun parseHourlyEntries(hourly: JSONObject?): List<HourlyWeatherForecast> {
        if (hourly == null) return emptyList()
        val times = hourly.optJSONArray("time") ?: return emptyList()
        val temps = hourly.optJSONArray("temperature_2m") ?: return emptyList()
        val codes = hourly.optJSONArray("weather_code") ?: return emptyList()
        val count = minOf(times.length(), temps.length(), codes.length())
        val entries = ArrayList<HourlyWeatherForecast>(count)
        for (index in 0 until count) {
            val time = parseLocalDateTime(times.optString(index)) ?: continue
            val temp = temps.optDouble(index, Double.NaN)
            if (!temp.isFinite()) continue
            val code = if (!codes.isNull(index)) codes.optInt(index, -1) else -1
            entries += HourlyWeatherForecast(
                time = time,
                temperatureCelsius = temp,
                condition = mapWmoWeatherCode(code),
            )
        }
        return entries
    }

    private fun parseGeocodingResult(body: String): SavedWeatherLocation? {
        val root = try {
            JSONObject(body)
        } catch (error: JSONException) {
            throw IOException("Malformed Open-Meteo geocoding JSON", error)
        }
        val results = root.optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.optJSONObject(0) ?: return null
        val name = first.optString("name").trim()
        val latitude = first.optDouble("latitude", Double.NaN)
        val longitude = first.optDouble("longitude", Double.NaN)
        if (name.isEmpty() || !latitude.isFinite() || !longitude.isFinite()) return null
        return SavedWeatherLocation(
            cityName = name,
            latitude = roundCoordinate(latitude),
            longitude = roundCoordinate(longitude),
        )
    }

    private fun parseLocalDateTime(raw: String?): LocalDateTime? {
        val text = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
        return try {
            LocalDateTime.parse(text)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private data class HttpResponse(val statusCode: Int, val body: String)

    private companion object {
        const val FORECAST_API_BASE = "https://api.open-meteo.com/v1/forecast"
        const val GEOCODING_API_BASE = "https://geocoding-api.open-meteo.com/v1/search"
        const val REQUEST_TIMEOUT_MS = 5_000
        const val HOURLY_SLOTS_COUNT = 5
    }
}
