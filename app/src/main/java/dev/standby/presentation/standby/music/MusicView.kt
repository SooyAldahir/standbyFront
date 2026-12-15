package dev.standby.presentation.standby.music

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.R
import dev.standby.domain.activeLyricLineIndex
import dev.standby.domain.calculatePlaybackPositionMs
import dev.standby.domain.model.LyricLine
import dev.standby.domain.model.Lyrics
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.PlaybackStatus
import dev.standby.domain.model.UserSettings
import dev.standby.presentation.theme.Surface1
import dev.standby.presentation.theme.StandbyTheme
import dev.standby.presentation.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun MusicView(
    state: MusicUiState,
    callbacks: MusicControlCallbacks,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    onVisibilityChanged: (Boolean) -> Unit = {},
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(isVisible, onVisibilityChanged, lifecycleOwner) {
        fun reportVisibility() {
            onVisibilityChanged(
                isVisible && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
            )
        }
        val observer = LifecycleEventObserver { _, _ -> reportVisibility() }
        lifecycleOwner.lifecycle.addObserver(observer)
        reportVisibility()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onVisibilityChanged(false)
        }
    }

    val mediaInfo = state.mediaInfo
    val elapsedRealtime by produceState(
        initialValue = SystemClock.elapsedRealtime(),
        key1 = isVisible,
        key2 = mediaInfo?.playback,
        key3 = lifecycleOwner,
    ) {
        if (!isVisible || mediaInfo?.playback != PlaybackStatus.Playing) return@produceState
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            value = SystemClock.elapsedRealtime()
            while (true) {
                delay(1_000L)
                value = SystemClock.elapsedRealtime()
            }
        }
    }

    var showingLyrics by remember(mediaInfo?.title, mediaInfo?.artist, mediaInfo?.durationMs) {
        mutableStateOf(false)
    }
    var lastAvailableState by remember { mutableStateOf<MusicUiState?>(null) }
    val isAvailable = mediaInfo != null && state.availability == MusicAvailability.Available
    SideEffect {
        if (isAvailable) lastAvailableState = state
    }
    val renderedState = if (isAvailable) state else lastAvailableState
    val currentLyrics = (state.lyricsState as? MusicLyricsState.Available)?.lyrics
    val hasDisplayableLyrics = state.lyricsEnabled && currentLyrics.isDisplayable()
    val targetMode = when {
        !isAvailable -> MusicContentMode.Empty(state.availability, mediaInfo?.appName)
        showingLyrics && hasDisplayableLyrics -> MusicContentMode.Lyrics
        else -> MusicContentMode.Artwork
    }

    Crossfade(
        targetState = targetMode,
        modifier = modifier.fillMaxSize(),
        animationSpec = tween(durationMillis = 260),
        label = "musicContent",
    ) { mode ->
        when (mode) {
            is MusicContentMode.Empty -> EmptyMusicView(
                availability = mode.availability,
                appName = mode.appName,
                callbacks = callbacks,
                modifier = Modifier.fillMaxSize(),
            )

            MusicContentMode.Artwork,
            MusicContentMode.Lyrics -> {
                val displayState = renderedState
                if (displayState?.mediaInfo == null) {
                    EmptyMusicView(
                        availability = state.availability,
                        appName = state.mediaInfo?.appName,
                        callbacks = callbacks,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val displayLyrics = (displayState.lyricsState as? MusicLyricsState.Available)?.lyrics
                    val showLyricsPane = mode == MusicContentMode.Lyrics && displayLyrics.isDisplayable()
                    MusicPlayerContent(
                        state = displayState,
                        callbacks = callbacks,
                        nowElapsedRealtimeMs = elapsedRealtime,
                        isVisible = isVisible,
                        showingLyrics = showLyricsPane,
                        onToggleLyrics = { showingLyrics = !showingLyrics },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicPlayerContent(
    state: MusicUiState,
    callbacks: MusicControlCallbacks,
    nowElapsedRealtimeMs: Long,
    isVisible: Boolean,
    showingLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mediaInfo = state.mediaInfo ?: return
    val lyrics = (state.lyricsState as? MusicLyricsState.Available)?.lyrics
        ?.takeIf { it.isDisplayable() }
    val positionMs = currentPlaybackPositionMs(state, nowElapsedRealtimeMs, isVisible)

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 30.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showingLyrics && lyrics != null) {
            LyricsPanel(
                lyrics = lyrics,
                positionMs = positionMs ?: 0L,
                isVisible = isVisible,
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight(),
            )
        } else {
            Artwork(
                artwork = state.artwork,
                mediaInfo = mediaInfo,
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight(),
            )
        }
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

            if (state.lyricsEnabled && lyrics == null) {
                LyricsStatusMessage(state.lyricsState)
            }
            if (state.lyricsEnabled && lyrics != null) {
                TextButton(
                    onClick = onToggleLyrics,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Text(stringResource(if (showingLyrics) R.string.music_show_artwork else R.string.music_show_lyrics))
                }
            }

            PlaybackProgress(
                mediaInfo = mediaInfo,
                positionMs = positionMs,
            )
            PlaybackControls(state = state, mediaInfo = mediaInfo, callbacks = callbacks)
        }
    }
}

@Composable
private fun LyricsStatusMessage(state: MusicLyricsState) {
    val message = when (state) {
        MusicLyricsState.Loading -> R.string.music_lyrics_searching
        MusicLyricsState.NoLyrics -> R.string.music_lyrics_not_found
        MusicLyricsState.Instrumental -> R.string.music_lyrics_instrumental
        MusicLyricsState.Error -> R.string.music_lyrics_error
        MusicLyricsState.Disabled,
        MusicLyricsState.Idle,
        is MusicLyricsState.Available -> return
    }
    Crossfade(targetState = message, animationSpec = tween(180), label = "lyricsStatus") { stringId ->
        Text(
            text = stringResource(stringId),
            modifier = Modifier.padding(top = 5.dp),
            color = TextSecondary.copy(alpha = 0.78f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LyricsPanel(
    lyrics: Lyrics,
    positionMs: Long,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    when (lyrics) {
        is Lyrics.Synced -> SyncedLyricsPanel(lyrics, positionMs, isVisible, modifier)
        is Lyrics.Plain -> PlainLyricsPanel(lyrics, modifier)
        Lyrics.Instrumental -> Unit
    }
}

@Composable
private fun SyncedLyricsPanel(
    lyrics: Lyrics.Synced,
    positionMs: Long,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val activeIndex = activeLyricLineIndex(lyrics.lines, positionMs)
    androidx.compose.runtime.LaunchedEffect(lyrics, activeIndex, isVisible) {
        if (isVisible && activeIndex != null) {
            withFrameNanos { }
            val viewportHeight = listState.layoutInfo.viewportSize.height
            if (viewportHeight > 0) {
                listState.animateScrollToItem(activeIndex, scrollOffset = -(viewportHeight / 2))
            }
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 86.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        itemsIndexed(lyrics.lines, key = { index, _ -> index }) { index, line ->
            SyncedLyricLine(line, isActive = index == activeIndex)
        }
    }
}

@Composable
private fun SyncedLyricLine(line: LyricLine, isActive: Boolean) {
    val color by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primary else TextSecondary.copy(alpha = 0.63f),
        animationSpec = tween(durationMillis = 240),
        label = "lyricLineColor",
    )
    Text(
        text = line.text.ifEmpty { " " },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        color = color,
        style = if (isActive) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun PlainLyricsPanel(lyrics: Lyrics.Plain, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = lyrics.text,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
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
    positionMs: Long?,
) {
    val duration = mediaInfo.durationMs
    if (positionMs == null || duration == null || duration <= 0L) return

    val progress = (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val progressColor = MaterialTheme.colorScheme.primary
    Canvas(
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

private fun Lyrics?.isDisplayable(): Boolean = this is Lyrics.Synced || this is Lyrics.Plain

private fun currentPlaybackPositionMs(
    state: MusicUiState,
    nowElapsedRealtimeMs: Long,
    isVisible: Boolean,
): Long? {
    val mediaInfo = state.mediaInfo ?: return null
    val anchor = state.progressAnchor
    return calculatePlaybackPositionMs(
        positionMs = mediaInfo.positionMs,
        lastPositionUpdateTimeMs = anchor?.lastPositionUpdateTimeMs,
        nowElapsedRealtimeMs = nowElapsedRealtimeMs,
        speed = anchor?.speed,
        isPlaying = isVisible && mediaInfo.playback == PlaybackStatus.Playing,
        durationMs = mediaInfo.durationMs,
    )
}

private sealed interface MusicContentMode {
    data class Empty(val availability: MusicAvailability, val appName: String?) : MusicContentMode
    data object Artwork : MusicContentMode
    data object Lyrics : MusicContentMode
}

@Preview(name = "Letras sincronizadas · nocturno", widthDp = 891, heightDp = 411)
@Composable
private fun SyncedMusicLyricsPreview() {
    val lyrics = Lyrics.Synced(
        listOf(
            LyricLine(0L, "La primera línea de la canción"),
            LyricLine(6_000L, "Sigue la melodía"),
            LyricLine(12_000L, "Y llega el estribillo"),
            LyricLine(18_000L, "La música continúa"),
        ),
    )
    val state = MusicUiState(
        mediaInfo = MediaInfo(
            title = "Canción de muestra",
            artist = "Artista de muestra",
            album = "Álbum de muestra",
            appName = "Reproductor",
            packageName = "dev.sample.player",
            playback = PlaybackStatus.Playing,
            positionMs = 12_000L,
            durationMs = 180_000L,
        ),
        artwork = null,
        availability = MusicAvailability.Available,
        lyricsEnabled = true,
        lyricsState = MusicLyricsState.Available(lyrics),
    )
    StandbyTheme(UserSettings(clockStyle = dev.standby.domain.model.ClockStyle.Night)) {
        MusicPlayerContent(
            state = state,
            callbacks = MusicControlCallbacks(),
            nowElapsedRealtimeMs = 12_000L,
            isVisible = false,
            showingLyrics = true,
            onToggleLyrics = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}
