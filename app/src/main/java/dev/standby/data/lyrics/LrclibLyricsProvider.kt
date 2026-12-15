package dev.standby.data.lyrics

import dev.standby.domain.LrcParser
import dev.standby.AppConfig
import dev.standby.domain.model.Lyrics
import dev.standby.domain.model.LyricsTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class LrclibLyricsProvider(private val versionName: String) : LyricsProvider {

    override suspend fun find(track: LyricsTrack): Lyrics? = withContext(Dispatchers.IO) {
        val title = track.title.takeIf(String::isNotBlank) ?: return@withContext null
        val artist = track.artist.takeIf(String::isNotBlank) ?: return@withContext null
        val getUrl = buildUrl(
            "/get",
            buildList {
                add("track_name" to title)
                add("artist_name" to artist)
                track.album?.takeIf(String::isNotBlank)?.let { add("album_name" to it) }
                track.durationMs?.takeIf { it > 0L }?.let { add("duration" to (it / 1_000.0).toString()) }
            },
        )

        val getResponse = try {
            request(getUrl)
        } catch (error: CancellationException) {
            throw error
        } catch (_: IOException) {
            null
        }
        if (getResponse?.statusCode == HttpURLConnection.HTTP_NOT_FOUND) return@withContext null
        if (getResponse != null && getResponse.statusCode in 200..299) {
            parseObjectLyrics(getResponse.body)?.let { return@withContext it }
        }

        val searchUrl = buildUrl(
            "/search",
            listOf("track_name" to title, "artist_name" to artist),
        )
        val searchResponse = try {
            request(searchUrl)
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            throw error
        }
        if (searchResponse.statusCode !in 200..299) throw IOException("LRCLIB search request failed")
        parseSearchLyrics(searchResponse.body, track.durationMs)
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

    private fun parseObjectLyrics(body: String): Lyrics? = try {
        parseLyrics(JSONObject(body))
    } catch (_: JSONException) {
        null
    }

    private fun parseSearchLyrics(body: String, durationMs: Long?): Lyrics? {
        val targetDurationSeconds = durationMs?.takeIf { it > 0L }?.div(1_000.0) ?: return null
        val results = try {
            JSONArray(body)
        } catch (_: JSONException) {
            return null
        }
        val closest = (0 until results.length())
            .mapNotNull { index -> results.optJSONObject(index) }
            .mapNotNull { result ->
                val duration = result.optNumber("duration")?.toDouble()
                    ?.takeIf { it.isFinite() } ?: return@mapNotNull null
                result to kotlin.math.abs(duration - targetDurationSeconds)
            }
            .minByOrNull { result -> result.second }
            ?: return null
        if (closest.second > MAX_SEARCH_DURATION_DIFFERENCE_SECONDS) return null
        return parseLyrics(closest.first)
    }

    private fun parseLyrics(json: JSONObject): Lyrics? {
        if (json.optBoolean("instrumental", false)) return Lyrics.Instrumental

        val synced = json.optString("syncedLyrics")
            .takeUnless { it == "null" }
            ?.takeIf(String::isNotBlank)
        if (synced != null) LrcParser.parse(synced)?.let { return it }

        val plain = json.optString("plainLyrics")
            .takeUnless { it == "null" }
            ?.trim()
            ?.takeIf(String::isNotBlank)
        return plain?.let { Lyrics.Plain(it) }
    }

    private fun buildUrl(path: String, parameters: List<Pair<String, String>>): String =
        "$API_BASE$path?" + parameters.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JSONObject.optNumber(name: String): Number? {
        val value: Any? = opt(name)
        return when (value) {
            is Number -> value
            is String -> value.toDoubleOrNull()
            else -> null
        }
    }

    private data class HttpResponse(val statusCode: Int, val body: String)

    private companion object {
        const val API_BASE = "https://lrclib.net/api"
        const val REQUEST_TIMEOUT_MS = 5_000
        const val MAX_SEARCH_DURATION_DIFFERENCE_SECONDS = 3.0
    }
}
