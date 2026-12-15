package dev.standby.data.media

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.ExperimentalCoroutinesApi
import dev.standby.domain.MediaMetadataValues
import dev.standby.domain.PlaybackProgressAnchor
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.toMediaInfo
import dev.standby.platform.media.MediaSessionSource
import dev.standby.platform.media.MediaSessionSourceState
import dev.standby.platform.notifications.NotificationAccessState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

sealed interface MediaRepositoryState {
    data object NoPermission : MediaRepositoryState
    data object NoSession : MediaRepositoryState
    data class Session(
        val mediaInfo: MediaInfo,
        val artwork: Bitmap?,
        val progressAnchor: PlaybackProgressAnchor?,
        val canPlayPause: Boolean,
        val canSkipPrevious: Boolean,
        val canSkipNext: Boolean,
        val hasMetadata: Boolean,
    ) : MediaRepositoryState
}

class MediaRepository(
    context: Context,
    private val source: MediaSessionSource,
    private val notificationAccessState: NotificationAccessState,
) {

    private val appContext = context.applicationContext

    @OptIn(ExperimentalCoroutinesApi::class)
    val media: Flow<MediaRepositoryState> = notificationAccessState.granted
        .flatMapLatest { hasAccess ->
            if (hasAccess) source.observe() else flowOf(MediaSessionSourceState.NoPermission)
        }
        .map { state ->
            when (state) {
                MediaSessionSourceState.NoPermission -> MediaRepositoryState.NoPermission
                MediaSessionSourceState.NoSession -> MediaRepositoryState.NoSession
                is MediaSessionSourceState.Active -> state.session.toRepositoryState()
            }
        }

    fun playPause() = source.playPause()
    fun skipToPrevious() = source.skipToPrevious()
    fun skipToNext() = source.skipToNext()

    private fun dev.standby.platform.media.MediaSessionSnapshot.toRepositoryState(): MediaRepositoryState.Session {
        val metadata = MediaMetadataValues(
            title = title,
            artist = artist,
            album = album,
            packageName = packageName,
            playback = playback,
            positionMs = positionMs,
            durationMs = durationMs,
        )
        val info = metadata.toMediaInfo(resolveAppName(packageName))
        return MediaRepositoryState.Session(
            mediaInfo = info,
            artwork = artwork,
            progressAnchor = positionMs?.let { position ->
                lastPositionUpdateTimeMs?.let { updateTime ->
                    speed?.let { playbackSpeed -> PlaybackProgressAnchor(position, updateTime, playbackSpeed) }
                }
            },
            canPlayPause = canPlayPause,
            canSkipPrevious = canSkipPrevious,
            canSkipNext = canSkipNext,
            hasMetadata = !info.title.isNullOrBlank() || !info.artist.isNullOrBlank() ||
                !info.album.isNullOrBlank() || artwork != null,
        )
    }

    private fun resolveAppName(packageName: String): String? = try {
        val applicationInfo = appContext.packageManager.getApplicationInfo(packageName, 0)
        appContext.packageManager.getApplicationLabel(applicationInfo).toString()
    } catch (error: PackageManager.NameNotFoundException) {
        Log.w(TAG, "Could not resolve the media app label")
        null
    } catch (error: SecurityException) {
        Log.w(TAG, "Android denied access to the media app label")
        null
    }

    private companion object {
        const val TAG = "StandbyMedia"
    }
}
