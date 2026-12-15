package dev.standby.domain

import dev.standby.domain.model.PlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaSessionMapperTest {

    @Test
    fun prefersPlayingSessionAndKeepsPriorityOrderOtherwise() {
        val candidates = listOf(
            MediaSessionCandidate("paused", PlaybackStatus.Paused),
            MediaSessionCandidate("playing", PlaybackStatus.Playing),
            MediaSessionCandidate("stopped", PlaybackStatus.Stopped),
        )

        assertEquals("playing", selectPreferredMediaSession(candidates))
        assertEquals("paused", selectPreferredMediaSession(listOf(candidates[0], candidates[2])))
    }

    @Test
    fun returnsNullWhenThereAreNoSessions() {
        assertNull(selectPreferredMediaSession(emptyList()))
    }

    @Test
    fun mediaMappingKeepsOptionalFieldsOptionalAndNormalizesInvalidNumbers() {
        val info = MediaMetadataValues(
            title = " ",
            artist = null,
            album = "Álbum",
            packageName = "example.player",
            playback = PlaybackStatus.Paused,
            positionMs = -5L,
            durationMs = 0L,
        ).toMediaInfo(appName = "Player")

        assertNull(info.title)
        assertNull(info.artist)
        assertEquals("Álbum", info.album)
        assertEquals("Player", info.appName)
        assertEquals(0L, info.positionMs)
        assertNull(info.durationMs)
    }
}
