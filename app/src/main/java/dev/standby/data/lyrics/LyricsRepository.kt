package dev.standby.data.lyrics

import dev.standby.domain.model.Lyrics
import dev.standby.domain.model.LyricsTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import java.util.LinkedHashMap

sealed interface LyricsLookupState {
    data object Disabled : LyricsLookupState
    data object Idle : LyricsLookupState
    data object Loading : LyricsLookupState
    data object NoLyrics : LyricsLookupState
    data object Instrumental : LyricsLookupState
    data object Error : LyricsLookupState
    data class Available(val lyrics: Lyrics) : LyricsLookupState
}

class LyricsRepository(
    private val noLyricsProvider: LyricsProvider,
    private val lrclibProvider: LyricsProvider,
) {

    private val cache = object : LinkedHashMap<TrackKey, Lyrics?>(CACHE_CAPACITY, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TrackKey, Lyrics?>?): Boolean =
            size > CACHE_CAPACITY
    }

    fun observeLyrics(
        enabled: Boolean,
        isMusicVisible: Boolean,
        track: LyricsTrack?,
    ): Flow<LyricsLookupState> {
        if (!isMusicVisible) return flowOf(LyricsLookupState.Idle)
        val provider = providerFor(enabled)
        val eligibleTrack = track?.takeIf {
            it.title.isNotBlank() && it.artist.isNotBlank()
        }
        if (!enabled) {
            if (eligibleTrack == null) return flowOf(LyricsLookupState.Disabled)
            return flow {
                provider.find(eligibleTrack)
                emit(LyricsLookupState.Disabled)
            }.flowOn(Dispatchers.IO)
        }
        eligibleTrack ?: return flowOf(LyricsLookupState.Idle)
        val key = TrackKey(eligibleTrack.title, eligibleTrack.artist, eligibleTrack.durationMs)

        return flow {
            val cached = synchronized(cache) {
                if (cache.containsKey(key)) CacheEntry(cache[key]) else null
            }
            if (cached != null) {
                emit(cached.result.toLookupState())
                return@flow
            }

            emit(LyricsLookupState.Loading)
            val lyrics = try {
                provider.find(eligibleTrack)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                emit(LyricsLookupState.Error)
                return@flow
            }
            synchronized(cache) { cache[key] = lyrics }
            emit(lyrics.toLookupState())
        }.flowOn(Dispatchers.IO)
    }

    private fun Lyrics?.toLookupState(): LyricsLookupState = when (this) {
        null -> LyricsLookupState.NoLyrics
        Lyrics.Instrumental -> LyricsLookupState.Instrumental
        is Lyrics.Synced -> LyricsLookupState.Available(this)
        is Lyrics.Plain -> LyricsLookupState.Available(this)
    }

    private fun providerFor(enabled: Boolean): LyricsProvider =
        if (enabled) lrclibProvider else noLyricsProvider

    private data class TrackKey(val title: String, val artist: String, val durationMs: Long?)
    private data class CacheEntry(val result: Lyrics?)

    private companion object {
        const val CACHE_CAPACITY = 20
        const val LOAD_FACTOR = 0.75f
    }
}
