package dev.standby.data.lyrics

import dev.standby.domain.model.Lyrics
import dev.standby.domain.model.LyricsTrack
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsRepositoryTest {

    @Test
    fun disabledOrInvisibleDoesNotCallLrclib() = runTest {
        val lrclib = FakeLyricsProvider(null)
        val repository = LyricsRepository(NoLyricsProvider(), lrclib)

        val disabled = repository.observeLyrics(enabled = false, isMusicVisible = true, track = track()).toList()
        val hidden = repository.observeLyrics(enabled = true, isMusicVisible = false, track = track()).toList()

        assertEquals(listOf(LyricsLookupState.Disabled), disabled)
        assertEquals(listOf(LyricsLookupState.Idle), hidden)
        assertEquals(0, lrclib.calls)
    }

    @Test
    fun missingTitleOrArtistDoesNotCallLrclib() = runTest {
        val lrclib = FakeLyricsProvider(null)
        val repository = LyricsRepository(NoLyricsProvider(), lrclib)

        val result = repository.observeLyrics(
            enabled = true,
            isMusicVisible = true,
            track = track().copy(artist = ""),
        ).toList()

        assertEquals(listOf(LyricsLookupState.Idle), result)
        assertEquals(0, lrclib.calls)
    }

    @Test
    fun cachesAvailableAndNegativeResultsInMemory() = runTest {
        val lyrics = Lyrics.Plain("A line")
        val positiveProvider = FakeLyricsProvider(lyrics)
        val positiveRepository = LyricsRepository(NoLyricsProvider(), positiveProvider)
        val positiveFirst = positiveRepository.observeLyrics(true, true, track()).toList()
        val positiveSecond = positiveRepository.observeLyrics(true, true, track()).toList()

        assertEquals(listOf(LyricsLookupState.Loading, LyricsLookupState.Available(lyrics)), positiveFirst)
        assertEquals(listOf(LyricsLookupState.Available(lyrics)), positiveSecond)
        assertEquals(1, positiveProvider.calls)

        val negativeProvider = FakeLyricsProvider(null)
        val negativeRepository = LyricsRepository(NoLyricsProvider(), negativeProvider)
        val negativeFirst = negativeRepository.observeLyrics(true, true, track()).toList()
        val negativeSecond = negativeRepository.observeLyrics(true, true, track()).toList()

        assertEquals(listOf(LyricsLookupState.Loading, LyricsLookupState.NoLyrics), negativeFirst)
        assertEquals(listOf(LyricsLookupState.NoLyrics), negativeSecond)
        assertEquals(1, negativeProvider.calls)
    }

    @Test
    fun providerExceptionBecomesErrorAndIsNotCached() = runTest {
        val provider = FakeLyricsProvider(null, shouldFail = true)
        val repository = LyricsRepository(NoLyricsProvider(), provider)

        val first = repository.observeLyrics(true, true, track()).toList()
        val second = repository.observeLyrics(true, true, track()).toList()

        assertEquals(listOf(LyricsLookupState.Loading, LyricsLookupState.Error), first)
        assertEquals(listOf(LyricsLookupState.Loading, LyricsLookupState.Error), second)
        assertEquals(2, provider.calls)
    }

    private fun track() = LyricsTrack(
        title = "Track",
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
    )

    private class FakeLyricsProvider(
        private val result: Lyrics?,
        private val shouldFail: Boolean = false,
    ) : LyricsProvider {
        var calls = 0
            private set

        @Suppress("UNUSED_PARAMETER")
        override suspend fun find(track: LyricsTrack): Lyrics? {
            calls++
            if (shouldFail) throw IllegalStateException("network unavailable")
            return result
        }
    }
}
