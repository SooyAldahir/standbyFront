package dev.standby.data.lyrics

import dev.standby.domain.model.Lyrics
import dev.standby.domain.model.LyricsTrack

interface LyricsProvider {
    suspend fun find(track: LyricsTrack): Lyrics?
}

class NoLyricsProvider : LyricsProvider {
    @Suppress("UNUSED_PARAMETER")
    override suspend fun find(track: LyricsTrack): Lyrics? = null
}
