package dev.standby.presentation.standby.music

import androidx.compose.ui.graphics.ImageBitmap
import dev.standby.domain.PlaybackProgressAnchor
import dev.standby.domain.model.Lyrics
import dev.standby.domain.model.MediaInfo

enum class MusicAvailability { NoPermission, NoSession, NoMetadata, Available }

data class MusicUiState(
    val mediaInfo: MediaInfo?,
    val artwork: ImageBitmap?,
    val blurredArtwork: ImageBitmap? = null,
    val availability: MusicAvailability = if (mediaInfo == null) MusicAvailability.NoSession else MusicAvailability.Available,
    val progressAnchor: PlaybackProgressAnchor? = null,
    val canPlayPause: Boolean = false,
    val canSkipPrevious: Boolean = false,
    val canSkipNext: Boolean = false,
    val lyricsEnabled: Boolean = false,
    val lyricsState: MusicLyricsState = MusicLyricsState.Disabled,
    val showLyrics: Boolean = false,
)

sealed interface MusicLyricsState {
    data object Disabled : MusicLyricsState
    data object Idle : MusicLyricsState
    data object Loading : MusicLyricsState
    data object NoLyrics : MusicLyricsState
    data object Instrumental : MusicLyricsState
    data object Error : MusicLyricsState
    data class Available(val lyrics: Lyrics) : MusicLyricsState
}

data class MusicControlCallbacks(
    val onPrevious: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onToggleLyrics: () -> Unit = {},
    val onOpenNotificationSettings: () -> Unit = {},
)
