package dev.standby.presentation.standby.music

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.R
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.PlaybackStatus
import dev.standby.domain.calculatePlaybackPositionMs
import dev.standby.presentation.theme.Surface1
import dev.standby.presentation.theme.TextSecondary
import kotlinx.coroutines.delay
import android.os.SystemClock

@Composable
fun MusicView(
    state: MusicUiState,
    callbacks: MusicControlCallbacks,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val mediaInfo = state.mediaInfo
    if (mediaInfo == null || state.availability != MusicAvailability.Available) {
        EmptyMusicView(state.availability, mediaInfo?.appName, callbacks, modifier)
        return
    }

    val elapsedRealtime by produceState(
        initialValue = SystemClock.elapsedRealtime(),
        key1 = isVisible,
        key2 = mediaInfo.playback,
        key3 = lifecycleOwner,
    ) {
        if (!isVisible || mediaInfo.playback != PlaybackStatus.Playing) return@produceState
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            value = SystemClock.elapsedRealtime()
            while (true) {
                delay(1_000L)
                value = SystemClock.elapsedRealtime()
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 30.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            artwork = state.artwork,
            mediaInfo = mediaInfo,
            modifier = Modifier
                .weight(0.9f)
                .fillMaxHeight(),
        )
        Spacer(Modifier.width(44.dp))
        Column(
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            val primaryTitle = mediaInfo.title?.takeIf(String::isNotBlank)
                ?: mediaInfo.album?.takeIf(String::isNotBlank)
                ?: mediaInfo.appName.orEmpty()
            Text(
                text = primaryTitle,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.headlineLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            mediaInfo.artist?.takeIf(String::isNotBlank)?.let { artist ->
                Text(
                    text = artist,
                    color = TextSecondary,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            mediaInfo.appName?.takeIf(String::isNotBlank)?.let { appName ->
                Text(
                    modifier = Modifier.padding(top = 3.dp),
                    text = appName,
                    color = TextSecondary.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            PlaybackProgress(
                mediaInfo = mediaInfo,
                state = state,
                nowElapsedRealtimeMs = elapsedRealtime,
                isVisible = isVisible,
            )
            PlaybackControls(state = state, mediaInfo = mediaInfo, callbacks = callbacks)
        }
    }
}

@Composable
private fun Artwork(artwork: ImageBitmap?, mediaInfo: MediaInfo, modifier: Modifier = Modifier) {
    val placeholderDescription = stringResource(R.string.music_artwork_placeholder)
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val artworkSize = minOf(maxHeight * 0.86f, maxWidth * 0.94f)
        val shape = RoundedCornerShape(26.dp)
        if (artwork != null) {
            Image(
                bitmap = artwork,
                contentDescription = stringResource(
                    R.string.music_artwork_description,
                    mediaInfo.title ?: mediaInfo.album ?: mediaInfo.appName.orEmpty(),
                ),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(artworkSize)
                    .clip(shape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(artworkSize)
                    .clip(shape)
                    .background(Surface1)
                    .semantics { contentDescription = placeholderDescription },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = TextSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaybackProgress(
    mediaInfo: MediaInfo,
    state: MusicUiState,
    nowElapsedRealtimeMs: Long,
    isVisible: Boolean,
) {
    val anchor = state.progressAnchor
    val position = calculatePlaybackPositionMs(
        positionMs = mediaInfo.positionMs,
        lastPositionUpdateTimeMs = anchor?.lastPositionUpdateTimeMs,
        nowElapsedRealtimeMs = nowElapsedRealtimeMs,
        speed = anchor?.speed,
        isPlaying = isVisible && mediaInfo.playback == PlaybackStatus.Playing,
        durationMs = mediaInfo.durationMs,
    )
    val duration = mediaInfo.durationMs
    if (position == null || duration == null || duration <= 0L) return

    val progress = (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val progressColor = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp)
            .height(2.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
            },
    ) {
        val radius = size.height / 2f
        drawRoundRect(
            color = TextSecondary.copy(alpha = 0.22f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
        )
        drawRoundRect(
            color = progressColor.copy(alpha = 0.9f),
            size = androidx.compose.ui.geometry.Size(size.width * progress, size.height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
        )
    }
}

@Composable
private fun PlaybackControls(state: MusicUiState, mediaInfo: MediaInfo, callbacks: MusicControlCallbacks) {
    val mainActionDescription = stringResource(
        if (mediaInfo.playback == PlaybackStatus.Playing) R.string.music_pause else R.string.music_play,
    )
    Row(
        modifier = Modifier.padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        IconButton(
            onClick = callbacks.onPrevious,
            enabled = state.canSkipPrevious,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_previous),
                contentDescription = stringResource(R.string.music_previous),
                tint = if (state.canSkipPrevious) TextSecondary else TextSecondary.copy(alpha = 0.32f),
            )
        }
        IconButton(
            onClick = callbacks.onPlayPause,
            enabled = state.canPlayPause,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
        ) {
            Icon(
                painter = painterResource(
                    if (mediaInfo.playback == PlaybackStatus.Playing) R.drawable.ic_pause else R.drawable.ic_play,
                ),
                contentDescription = mainActionDescription,
                tint = if (state.canPlayPause) MaterialTheme.colorScheme.primary else TextSecondary.copy(alpha = 0.32f),
                modifier = Modifier.size(25.dp),
            )
        }
        IconButton(
            onClick = callbacks.onNext,
            enabled = state.canSkipNext,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_next),
                contentDescription = stringResource(R.string.music_next),
                tint = if (state.canSkipNext) TextSecondary else TextSecondary.copy(alpha = 0.32f),
            )
        }
    }
}

@Composable
private fun EmptyMusicView(
    availability: MusicAvailability,
    appName: String?,
    callbacks: MusicControlCallbacks,
    modifier: Modifier = Modifier,
) {
    val message = when (availability) {
        MusicAvailability.NoPermission -> R.string.music_permission_required
        MusicAvailability.NoMetadata -> R.string.music_no_metadata
        MusicAvailability.NoSession,
        MusicAvailability.Available -> R.string.music_empty_title
    }
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_music_note),
            contentDescription = null,
            tint = TextSecondary.copy(alpha = 0.48f),
            modifier = Modifier.size(30.dp),
        )
        Text(
            modifier = Modifier.padding(top = 14.dp),
            text = stringResource(message),
            color = TextSecondary,
            style = MaterialTheme.typography.titleMedium,
        )
        if (availability == MusicAvailability.NoMetadata) {
            appName?.takeIf(String::isNotBlank)?.let { name ->
                Text(
                    modifier = Modifier.padding(top = 5.dp),
                    text = name,
                    color = TextSecondary.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (availability == MusicAvailability.NoPermission) {
            TextButton(
                onClick = callbacks.onOpenNotificationSettings,
                modifier = Modifier.padding(top = 5.dp),
            ) {
                Text(stringResource(R.string.action_allow_notifications))
            }
        }
    }
}
