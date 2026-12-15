package dev.standby.platform.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import dev.standby.domain.MediaSessionCandidate
import dev.standby.domain.model.PlaybackStatus
import dev.standby.domain.selectPreferredMediaSession
import dev.standby.platform.notifications.StandbyNotificationListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

sealed interface MediaSessionSourceState {
    data object NoPermission : MediaSessionSourceState
    data object NoSession : MediaSessionSourceState
    data class Active(val session: MediaSessionSnapshot) : MediaSessionSourceState
}

data class MediaSessionSnapshot(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val playback: PlaybackStatus,
    val positionMs: Long?,
    val durationMs: Long?,
    val lastPositionUpdateTimeMs: Long?,
    val speed: Float?,
    val artwork: Bitmap?,
    val canPlayPause: Boolean,
    val canSkipPrevious: Boolean,
    val canSkipNext: Boolean,
)

/** Observes active media only for as long as a repository collector needs it. */
class MediaSessionSource(context: Context) {

    private val appContext = context.applicationContext
    @Volatile
    private var activeController: MediaController? = null

    fun observe(): Flow<MediaSessionSourceState> = callbackFlow {
        val manager = appContext.getSystemService(MediaSessionManager::class.java)
        val notificationListener = ComponentName(appContext, StandbyNotificationListener::class.java)
        val handler = Handler(Looper.getMainLooper())
        var controllers = emptyList<MediaController>()
        val callbacks = LinkedHashMap<MediaController, MediaController.Callback>()

        fun publishCurrentSessions() {
            trySend(MediaSessionsEvent.Sessions(controllers.toList()))
        }

        fun replaceControllers(updated: List<MediaController>) {
            val removed = callbacks.keys.filterNot(updated::contains)
            removed.forEach { controller ->
                callbacks.remove(controller)?.let(controller::unregisterCallback)
            }
            controllers = updated
            try {
                updated.filterNot(callbacks::containsKey).forEach { controller ->
                    val callback = object : MediaController.Callback() {
                        override fun onMetadataChanged(metadata: MediaMetadata?) = publishCurrentSessions()
                        override fun onPlaybackStateChanged(state: PlaybackState?) = publishCurrentSessions()
                        override fun onSessionDestroyed() = publishCurrentSessions()
                    }
                    controller.registerCallback(callback, handler)
                    callbacks[controller] = callback
                }
                publishCurrentSessions()
            } catch (error: SecurityException) {
                activeController = null
                trySend(MediaSessionsEvent.NoPermission)
            } catch (error: RuntimeException) {
                activeController = null
                Log.w(TAG, "Could not observe active media sessions", error)
                trySend(MediaSessionsEvent.NoSession)
            }
        }

        val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { active ->
            replaceControllers(active.orEmpty())
        }

        try {
            manager.addOnActiveSessionsChangedListener(sessionListener, notificationListener, handler)
            replaceControllers(manager.getActiveSessions(notificationListener))
        } catch (error: SecurityException) {
            activeController = null
            trySend(MediaSessionsEvent.NoPermission)
        } catch (error: RuntimeException) {
            activeController = null
            Log.w(TAG, "Could not query active media sessions", error)
            trySend(MediaSessionsEvent.NoSession)
        }

        awaitClose {
            runCatching { manager.removeOnActiveSessionsChangedListener(sessionListener) }
                .onFailure { error -> Log.w(TAG, "Could not unregister media session listener", error) }
            callbacks.forEach { (controller, callback) ->
                runCatching { controller.unregisterCallback(callback) }
                    .onFailure { error -> Log.w(TAG, "Could not unregister media controller callback", error) }
            }
            if (activeController?.let(controllers::contains) == true) activeController = null
        }
    }.map(::mapMediaSessionsEvent).flowOn(Dispatchers.IO)

    private fun mapMediaSessionsEvent(event: MediaSessionsEvent): MediaSessionSourceState = when (event) {
        MediaSessionsEvent.NoPermission -> MediaSessionSourceState.NoPermission.also { activeController = null }
        MediaSessionsEvent.NoSession -> MediaSessionSourceState.NoSession.also { activeController = null }
        is MediaSessionsEvent.Sessions -> try {
            val preferredIndex = selectPreferredMediaSession(
                event.controllers.mapIndexed { index, controller ->
                    MediaSessionCandidate(index.toString(), controller.playbackState.toPlaybackStatus())
                },
            )?.toIntOrNull()
            val controller = preferredIndex?.let(event.controllers::getOrNull)
            if (controller == null) {
                activeController = null
                MediaSessionSourceState.NoSession
            } else {
                activeController = controller
                MediaSessionSourceState.Active(controller.snapshot())
            }
        } catch (error: SecurityException) {
            activeController = null
            MediaSessionSourceState.NoPermission
        } catch (error: RuntimeException) {
            activeController = null
            Log.w(TAG, "Could not read the active media session", error)
            MediaSessionSourceState.NoSession
        }
    }

    fun playPause() {
        runControllerAction("play or pause") {
            val controller = activeController ?: return@runControllerAction
            val state = controller.playbackState ?: return@runControllerAction
            val actions = state.actions
            when {
                state.state == PlaybackState.STATE_PLAYING &&
                    (actions.has(PlaybackState.ACTION_PAUSE) || actions.has(PlaybackState.ACTION_PLAY_PAUSE)) ->
                    controller.transportControls.pause()
                state.state != PlaybackState.STATE_PLAYING &&
                    (actions.has(PlaybackState.ACTION_PLAY) || actions.has(PlaybackState.ACTION_PLAY_PAUSE)) ->
                    controller.transportControls.play()
            }
        }
    }

    fun skipToPrevious() = runIfSupported(PlaybackState.ACTION_SKIP_TO_PREVIOUS, "skip to previous") {
        it.transportControls.skipToPrevious()
    }

    fun skipToNext() = runIfSupported(PlaybackState.ACTION_SKIP_TO_NEXT, "skip to next") {
        it.transportControls.skipToNext()
    }

    private fun runIfSupported(action: Long, label: String, operation: (MediaController) -> Unit) {
        val controller = activeController ?: return
        runControllerAction(label) {
            if (controller.playbackState?.actions?.has(action) == true) operation(controller)
        }
    }

    private fun runControllerAction(label: String, action: () -> Unit) {
        try {
            action()
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied the media control action: $label", error)
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not send the media control action: $label", error)
        }
    }

    private fun MediaController.snapshot(): MediaSessionSnapshot {
        val mediaMetadata = this.metadata
        val state = playbackState
        val playback = state.toPlaybackStatus()
        val duration = mediaMetadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0L }
        return MediaSessionSnapshot(
            packageName = packageName,
            title = mediaMetadata?.getString(MediaMetadata.METADATA_KEY_TITLE),
            artist = mediaMetadata?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            album = mediaMetadata?.getString(MediaMetadata.METADATA_KEY_ALBUM),
            playback = playback,
            positionMs = state?.position?.takeIf { it >= 0L },
            durationMs = duration,
            lastPositionUpdateTimeMs = state?.lastPositionUpdateTime?.takeIf { it > 0L },
            speed = state?.playbackSpeed,
            artwork = mediaMetadata?.loadArtwork(),
            canPlayPause = when (playback) {
                PlaybackStatus.Playing -> state?.actions?.has(PlaybackState.ACTION_PAUSE) == true ||
                    state?.actions?.has(PlaybackState.ACTION_PLAY_PAUSE) == true
                PlaybackStatus.Paused,
                PlaybackStatus.Stopped -> state?.actions?.has(PlaybackState.ACTION_PLAY) == true ||
                    state?.actions?.has(PlaybackState.ACTION_PLAY_PAUSE) == true
            },
            canSkipPrevious = state?.actions?.has(PlaybackState.ACTION_SKIP_TO_PREVIOUS) == true,
            canSkipNext = state?.actions?.has(PlaybackState.ACTION_SKIP_TO_NEXT) == true,
        )
    }

    private fun MediaMetadata.loadArtwork(): Bitmap? {
        val bitmap = getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (bitmap != null) return bitmap.scaledToArtworkLimit()

        listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_ART_URI,
        ).forEach { key ->
            val uri = getString(key)?.takeIf(String::isNotBlank)?.let(Uri::parse) ?: return@forEach
            decodeArtworkSafely(uri)?.let { return it }
        }

        val displayIcon = getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        if (displayIcon != null) return displayIcon.scaledToArtworkLimit()
        val displayIconUri = getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            ?.takeIf(String::isNotBlank)
            ?.let(Uri::parse)
            ?: return null
        return decodeArtworkSafely(displayIconUri)
    }

    private fun decodeArtworkSafely(uri: Uri): Bitmap? = try {
        decodeArtwork(uri)
    } catch (error: SecurityException) {
        Log.w(TAG, "Android denied access to media artwork")
        null
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not decode media artwork", error)
        null
    }

    private fun decodeArtwork(uri: Uri): Bitmap? {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_ARTWORK_SIZE * 2 ||
            bounds.outHeight / sampleSize > MAX_ARTWORK_SIZE * 2
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        return decoded.scaledToArtworkLimit()
    }

    private fun Bitmap.scaledToArtworkLimit(): Bitmap {
        val longestSide = maxOf(width, height)
        if (longestSide <= MAX_ARTWORK_SIZE) return this
        val ratio = MAX_ARTWORK_SIZE.toFloat() / longestSide.toFloat()
        return Bitmap.createScaledBitmap(
            this,
            (width * ratio).toInt().coerceAtLeast(1),
            (height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun PlaybackState?.toPlaybackStatus(): PlaybackStatus = when (this?.state) {
        PlaybackState.STATE_PLAYING -> PlaybackStatus.Playing
        PlaybackState.STATE_PAUSED,
        PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_CONNECTING,
        PlaybackState.STATE_FAST_FORWARDING,
        PlaybackState.STATE_REWINDING -> PlaybackStatus.Paused
        else -> PlaybackStatus.Stopped
    }

    private fun Long.has(action: Long): Boolean = (this and action) != 0L

    private companion object {
        const val TAG = "StandbyMedia"
        const val MAX_ARTWORK_SIZE = 512
    }

    private sealed interface MediaSessionsEvent {
        data object NoPermission : MediaSessionsEvent
        data object NoSession : MediaSessionsEvent
        data class Sessions(val controllers: List<MediaController>) : MediaSessionsEvent
    }
}
