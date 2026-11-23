package dev.standby.domain.model

data class MediaInfo(
    val title: String?,
    val artist: String?,
    val album: String?,
    val appName: String?,
    val packageName: String,
    val playback: PlaybackStatus,
    val positionMs: Long?,
    val durationMs: Long?,
)

enum class PlaybackStatus { Playing, Paused, Stopped }
