package dev.standby.presentation.standby.music

import androidx.compose.ui.graphics.ImageBitmap
import dev.standby.domain.model.MediaInfo

data class MusicUiState(
    val mediaInfo: MediaInfo?,
    val artwork: ImageBitmap?,
)

data class MusicControlCallbacks(
    val onPrevious: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onNext: () -> Unit = {},
)
