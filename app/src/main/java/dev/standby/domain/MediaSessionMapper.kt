package dev.standby.domain

import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.PlaybackStatus

data class MediaSessionCandidate(
    val id: String,
    val playback: PlaybackStatus,
)

/** Keeps Android session selection rules testable without framework types. */
fun selectPreferredMediaSession(candidates: List<MediaSessionCandidate>): String? =
    candidates.firstOrNull { it.playback == PlaybackStatus.Playing }?.id
        ?: candidates.firstOrNull()?.id

data class MediaMetadataValues(
    val title: String?,
    val artist: String?,
    val album: String?,
    val packageName: String,
    val playback: PlaybackStatus,
    val positionMs: Long?,
    val durationMs: Long?,
)

fun MediaMetadataValues.toMediaInfo(appName: String?): MediaInfo = MediaInfo(
    title = title?.takeIf(String::isNotBlank),
    artist = artist?.takeIf(String::isNotBlank),
    album = album?.takeIf(String::isNotBlank),
    appName = appName?.takeIf(String::isNotBlank),
    packageName = packageName,
    playback = playback,
    positionMs = positionMs?.coerceAtLeast(0L),
    durationMs = durationMs?.takeIf { it > 0L },
)

data class PlaybackProgressAnchor(
    val positionMs: Long,
    val lastPositionUpdateTimeMs: Long,
    val speed: Float,
)

/** Estimates position from the platform playback anchor. Call only while the music page is visible. */
fun calculatePlaybackPositionMs(
    positionMs: Long?,
    lastPositionUpdateTimeMs: Long?,
    nowElapsedRealtimeMs: Long,
    speed: Float?,
    isPlaying: Boolean,
    durationMs: Long?,
): Long? {
    val basePosition = positionMs ?: return null
    val estimated = if (isPlaying && lastPositionUpdateTimeMs != null && speed?.isFinite() == true) {
        val elapsed = (nowElapsedRealtimeMs - lastPositionUpdateTimeMs).coerceAtLeast(0L)
        (basePosition.toDouble() + elapsed.toDouble() * speed.toDouble())
            .coerceIn(0.0, Long.MAX_VALUE.toDouble())
            .toLong()
    } else {
        basePosition
    }
    val nonNegative = estimated.coerceAtLeast(0L)
    return durationMs?.takeIf { it > 0L }?.let(nonNegative::coerceAtMost) ?: nonNegative
}

/** Formats milliseconds as `m:ss`, or `h:mm:ss` when 1 hour or longer. */
fun formatPlaybackTime(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    val paddedSeconds = seconds.toString().padStart(2, '0')
    return if (hours > 0L) {
        val paddedMinutes = minutes.toString().padStart(2, '0')
        "$hours:$paddedMinutes:$paddedSeconds"
    } else {
        "$minutes:$paddedSeconds"
    }
}
