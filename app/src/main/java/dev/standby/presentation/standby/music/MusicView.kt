package dev.standby.presentation.standby.music

import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.R
import dev.standby.domain.CharTiming
import dev.standby.domain.KARAOKE_PENDING_ALPHA
import dev.standby.domain.KARAOKE_REVEAL_GLOW_MS
import dev.standby.domain.WaveformAmplitudes
import dev.standby.domain.activeLyricLineIndex
import dev.standby.domain.calculatePlaybackPositionMs
import dev.standby.domain.charRevealState
import dev.standby.domain.computeLineCharTimings
import dev.standby.domain.deterministicWaveformAmplitudes
import dev.standby.domain.formatPlaybackTime
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.LyricLine
import dev.standby.domain.model.Lyrics
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.PlaybackStatus
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.UserSettings
import dev.standby.domain.resolveLineEndMs
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRed
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.StandbyTheme
import dev.standby.presentation.theme.Surface1
import dev.standby.presentation.theme.TextPrimary
import dev.standby.presentation.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs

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

    val isNightMode = LocalStandbyNightMode.current
    val nightFraction by animateFloatAsState(
        targetValue = if (isNightMode) 1f else 0f,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "musicNightPalette",
    )
    val palette = remember(nightFraction) { interpolateMusicPalette(nightFraction) }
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

    var lastAvailableState by remember { mutableStateOf<MusicUiState?>(null) }
    val isAvailable = mediaInfo != null && state.availability == MusicAvailability.Available
    SideEffect {
        if (isAvailable) lastAvailableState = state
    }
    val renderedState = if (isAvailable) state else lastAvailableState
    val backgroundArtwork = if (isNightMode || !isAvailable) null else state.blurredArtwork

    val targetMode = when {
        !isAvailable -> MusicContentMode.Empty(state.availability, mediaInfo?.appName)
        state.lyricsEnabled && state.showLyrics -> MusicContentMode.Lyrics
        else -> MusicContentMode.Artwork
    }

    Box(modifier = modifier.fillMaxSize()) {
        BlurredMusicBackground(
            blurredArtwork = backgroundArtwork,
            modifier = Modifier.fillMaxSize(),
        )

        Crossfade(
            targetState = targetMode,
            modifier = Modifier.fillMaxSize(),
            animationSpec = tween(durationMillis = 260),
            label = "musicContent",
        ) { mode ->
            when (mode) {
                is MusicContentMode.Empty -> EmptyMusicView(
                    availability = mode.availability,
                    appName = mode.appName,
                    palette = palette,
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
                            palette = palette,
                            callbacks = callbacks,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        MusicPlayerContent(
                            state = displayState,
                            callbacks = callbacks,
                            nowElapsedRealtimeMs = elapsedRealtime,
                            isVisible = isVisible,
                            showingLyrics = mode == MusicContentMode.Lyrics && displayState.lyricsEnabled,
                            palette = palette,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlurredMusicBackground(
    blurredArtwork: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    Crossfade(
        targetState = blurredArtwork,
        modifier = modifier,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "musicBackground",
    ) { bitmap ->
        if (bitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Black),
            )
        } else {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(20.dp, BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier
            }
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(blurModifier),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Black.copy(alpha = BACKGROUND_SCRIM_ALPHA)),
                )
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
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val mediaInfo = state.mediaInfo ?: return
    val positionMs = currentPlaybackPositionMs(state, nowElapsedRealtimeMs, isVisible)
    val waveformAmplitudes = remember(mediaInfo.title, mediaInfo.artist) {
        deterministicWaveformAmplitudes(mediaInfo.title, mediaInfo.artist)
    }

    if (showingLyrics) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerControlColumn(
                state = state,
                mediaInfo = mediaInfo,
                positionMs = positionMs,
                isVisible = isVisible,
                showingLyrics = true,
                waveformAmplitudes = waveformAmplitudes,
                palette = palette,
                callbacks = callbacks,
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
            ) {
                CompactTrackHeader(
                    artwork = state.artwork,
                    mediaInfo = mediaInfo,
                    thumbnailSize = 60.dp,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(28.dp))
            LyricsPane(
                state = state,
                nowElapsedRealtimeMs = nowElapsedRealtimeMs,
                isVisible = isVisible,
                palette = palette,
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight(),
            )
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 30.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(
                artwork = state.artwork,
                mediaInfo = mediaInfo,
                palette = palette,
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight(),
            )
            Spacer(Modifier.width(44.dp))
            PlayerControlColumn(
                state = state,
                mediaInfo = mediaInfo,
                positionMs = positionMs,
                isVisible = isVisible,
                showingLyrics = false,
                waveformAmplitudes = waveformAmplitudes,
                palette = palette,
                callbacks = callbacks,
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight(),
            ) {
                TrackMetadataHeader(
                    mediaInfo = mediaInfo,
                    palette = palette,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PlayerControlColumn(
    state: MusicUiState,
    mediaInfo: MediaInfo,
    positionMs: Long?,
    isVisible: Boolean,
    showingLyrics: Boolean,
    waveformAmplitudes: WaveformAmplitudes,
    palette: MusicPalette,
    callbacks: MusicControlCallbacks,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
) {
    val displayableLyrics = (state.lyricsState as? MusicLyricsState.Available)?.lyrics
        ?.takeIf { it.isDisplayable() }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        header()

        PlaybackWaveformRow(
            mediaInfo = mediaInfo,
            positionMs = positionMs,
            isVisible = isVisible,
            amplitudes = waveformAmplitudes,
            palette = palette,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
        )

        PlaybackControls(
            state = state,
            mediaInfo = mediaInfo,
            palette = palette,
            callbacks = callbacks,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
        )

        if (state.lyricsEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    showingLyrics || displayableLyrics != null -> {
                        val toggleLabel = stringResource(
                            if (showingLyrics) R.string.music_show_artwork else R.string.music_show_lyrics,
                        )
                        TextButton(
                            onClick = callbacks.onToggleLyrics,
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.primary),
                        ) {
                            Text(
                                text = toggleLabel,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    else -> LyricsStatusMessage(state = state.lyricsState, palette = palette)
                }
            }
        }
    }
}

@Composable
private fun TrackMetadataHeader(
    mediaInfo: MediaInfo,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val primaryTitle = mediaInfo.title?.takeIf(String::isNotBlank)
        ?: mediaInfo.album?.takeIf(String::isNotBlank)
        ?: mediaInfo.appName.orEmpty()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = primaryTitle,
            color = palette.primary,
            style = MaterialTheme.typography.headlineLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        mediaInfo.artist?.takeIf(String::isNotBlank)?.let { artist ->
            Text(
                text = artist,
                color = palette.secondary,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        mediaInfo.appName?.takeIf(String::isNotBlank)?.let { appName ->
            Text(
                text = appName,
                modifier = Modifier.padding(top = 3.dp),
                color = palette.tertiary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Artwork(
    artwork: ImageBitmap?,
    mediaInfo: MediaInfo,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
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
                    .background(palette.placeholderSurface)
                    .semantics { contentDescription = placeholderDescription },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = palette.secondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp),
                )
            }
        }
    }
}

@Composable
private fun CompactTrackHeader(
    artwork: ImageBitmap?,
    mediaInfo: MediaInfo,
    thumbnailSize: Dp,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val primaryTitle = mediaInfo.title?.takeIf(String::isNotBlank)
        ?: mediaInfo.album?.takeIf(String::isNotBlank)
        ?: mediaInfo.appName.orEmpty()

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkThumbnail(
            artwork = artwork,
            mediaInfo = mediaInfo,
            size = thumbnailSize,
            palette = palette,
        )
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = primaryTitle,
                color = palette.primary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            mediaInfo.artist?.takeIf(String::isNotBlank)?.let { artist ->
                Text(
                    text = artist,
                    modifier = Modifier.padding(top = 2.dp),
                    color = palette.secondary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            mediaInfo.appName?.takeIf(String::isNotBlank)?.let { appName ->
                Text(
                    text = appName,
                    modifier = Modifier.padding(top = 2.dp),
                    color = palette.tertiary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ArtworkThumbnail(
    artwork: ImageBitmap?,
    mediaInfo: MediaInfo,
    size: Dp,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    if (artwork != null) {
        val description = stringResource(
            R.string.music_artwork_description,
            mediaInfo.title ?: mediaInfo.album ?: mediaInfo.appName.orEmpty(),
        )
        Image(
            bitmap = artwork,
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape),
        )
    } else {
        val placeholderDescription = stringResource(R.string.music_artwork_placeholder)
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(palette.placeholderSurface)
                .semantics { contentDescription = placeholderDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                tint = palette.secondary.copy(alpha = 0.72f),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun PlaybackWaveformRow(
    mediaInfo: MediaInfo,
    positionMs: Long?,
    isVisible: Boolean,
    amplitudes: WaveformAmplitudes,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val duration = mediaInfo.durationMs
    if (positionMs == null || duration == null || duration <= 0L) return

    val progress = (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val elapsedText = formatPlaybackTime(positionMs)
    val durationText = formatPlaybackTime(duration)
    val progressDescription = stringResource(R.string.music_progress_description, elapsedText, durationText)
    val isPlaying = mediaInfo.playback == PlaybackStatus.Playing
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = elapsedText,
            color = palette.secondary,
            style = timeStyle,
            maxLines = 1,
        )
        Spacer(Modifier.width(12.dp))
        WaveformProgressBar(
            progress = progress,
            isPlaying = isPlaying,
            isVisible = isVisible,
            amplitudes = amplitudes,
            playedColor = palette.waveformPlayed,
            pendingColor = palette.waveformPending,
            thumbColor = palette.primary,
            progressDescription = progressDescription,
            modifier = Modifier
                .weight(1f)
                .height(26.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = durationText,
            color = palette.secondary,
            style = timeStyle,
            maxLines = 1,
        )
    }
}

@Composable
private fun WaveformProgressBar(
    progress: Float,
    isPlaying: Boolean,
    isVisible: Boolean,
    amplitudes: WaveformAmplitudes,
    playedColor: Color,
    pendingColor: Color,
    thumbColor: Color,
    progressDescription: String,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var wavePhase by remember(amplitudes) { mutableFloatStateOf(0f) }

    LaunchedEffect(isVisible, isPlaying, lifecycleOwner) {
        if (!isVisible || !isPlaying) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = System.nanoTime()
            while (true) {
                delay(WAVE_TICK_INTERVAL_MS)
                val nowNanos = System.nanoTime()
                val dtSeconds = ((nowNanos - lastNanos) / 1_000_000_000f)
                    .coerceIn(0f, WAVE_MAX_DELTA_SECONDS)
                lastNanos = nowNanos
                wavePhase = (wavePhase + dtSeconds * WAVE_ANGULAR_SPEED_RAD_PER_SEC) % TWO_PI
            }
        }
    }

    Canvas(
        modifier = modifier.semantics {
            contentDescription = progressDescription
            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
        },
    ) {
        val thumbRadius = 4.5.dp.toPx()
        val usableWidth = (size.width - thumbRadius * 2f).coerceAtLeast(1f)
        val startX = thumbRadius
        val barWidth = 2.5.dp.toPx()
        val barStep = 5.5.dp.toPx()
        val barCount = (usableWidth / barStep).toInt().coerceIn(MIN_WAVE_BARS, MAX_WAVE_BARS)
        val spacing = if (barCount > 1) (usableWidth - barWidth) / (barCount - 1).toFloat() else 0f
        val maxBarHeight = (size.height - 4.dp.toPx()).coerceAtLeast(4.dp.toPx())
        val centerY = size.height / 2f
        val thumbX = startX + usableWidth * progress
        val samples = amplitudes.sample(barCount, wavePhase)
        val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (index in 0 until barCount) {
            val barLeft = startX + index * spacing
            val barCenterX = barLeft + barWidth / 2f
            val barHeight = (maxBarHeight * samples[index]).coerceAtLeast(barWidth)
            val color = if (barCenterX <= thumbX) playedColor else pendingColor
            drawRoundRect(
                color = color,
                topLeft = Offset(barLeft, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = cornerRadius,
            )
        }

        drawCircle(
            color = thumbColor,
            radius = thumbRadius,
            center = Offset(thumbX, centerY),
        )
    }
}

@Composable
private fun PlaybackControls(
    state: MusicUiState,
    mediaInfo: MediaInfo,
    palette: MusicPalette,
    callbacks: MusicControlCallbacks,
    modifier: Modifier = Modifier,
) {
    val mainActionDescription = stringResource(
        if (mediaInfo.playback == PlaybackStatus.Playing) R.string.music_pause else R.string.music_play,
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
    ) {
        IconButton(
            onClick = callbacks.onPrevious,
            enabled = state.canSkipPrevious,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_skip_previous),
                contentDescription = stringResource(R.string.music_previous),
                tint = if (state.canSkipPrevious) palette.primary.copy(alpha = 0.86f) else palette.disabledControl,
                modifier = Modifier.size(26.dp),
            )
        }
        IconButton(
            onClick = callbacks.onPlayPause,
            enabled = state.canPlayPause,
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(palette.controlSurface),
        ) {
            Icon(
                painter = painterResource(
                    if (mediaInfo.playback == PlaybackStatus.Playing) R.drawable.ic_pause else R.drawable.ic_play,
                ),
                contentDescription = mainActionDescription,
                tint = if (state.canPlayPause) palette.primary else palette.disabledControl,
                modifier = Modifier.size(30.dp),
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
                tint = if (state.canSkipNext) palette.primary.copy(alpha = 0.86f) else palette.disabledControl,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun LyricsPane(
    state: MusicUiState,
    nowElapsedRealtimeMs: Long,
    isVisible: Boolean,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    Crossfade(
        targetState = state.lyricsState,
        modifier = modifier,
        animationSpec = tween(durationMillis = 220),
        label = "lyricsPane",
    ) { lyricsState ->
        when (lyricsState) {
            is MusicLyricsState.Available -> when (val lyrics = lyricsState.lyrics) {
                is Lyrics.Synced -> SyncedLyricsPanel(
                    lyrics = lyrics,
                    state = state,
                    nowElapsedRealtimeMs = nowElapsedRealtimeMs,
                    isVisible = isVisible,
                    palette = palette,
                    modifier = Modifier.fillMaxSize(),
                )

                is Lyrics.Plain -> PlainLyricsPanel(
                    lyrics = lyrics,
                    palette = palette,
                    modifier = Modifier.fillMaxSize(),
                )

                Lyrics.Instrumental -> CenteredLyricsStatus(
                    messageRes = R.string.music_lyrics_instrumental,
                    palette = palette,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            MusicLyricsState.Loading -> CenteredLyricsStatus(
                messageRes = R.string.music_lyrics_searching,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )

            MusicLyricsState.NoLyrics,
            MusicLyricsState.Idle -> CenteredLyricsStatus(
                messageRes = R.string.music_lyrics_not_found,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )

            MusicLyricsState.Instrumental -> CenteredLyricsStatus(
                messageRes = R.string.music_lyrics_instrumental,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )

            MusicLyricsState.Error -> CenteredLyricsStatus(
                messageRes = R.string.music_lyrics_error,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )

            MusicLyricsState.Disabled -> Unit
        }
    }
}

@Composable
private fun CenteredLyricsStatus(
    messageRes: Int,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(messageRes),
            color = palette.secondary,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LyricsStatusMessage(
    state: MusicLyricsState,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val message = when (state) {
        MusicLyricsState.Loading -> R.string.music_lyrics_searching
        MusicLyricsState.NoLyrics -> R.string.music_lyrics_not_found
        MusicLyricsState.Instrumental -> R.string.music_lyrics_instrumental
        MusicLyricsState.Error -> R.string.music_lyrics_error
        MusicLyricsState.Disabled,
        MusicLyricsState.Idle,
        is MusicLyricsState.Available -> return
    }
    Crossfade(
        targetState = message,
        modifier = modifier,
        animationSpec = tween(180),
        label = "lyricsStatus",
    ) { stringId ->
        Text(
            text = stringResource(stringId),
            modifier = Modifier.padding(vertical = 8.dp),
            color = palette.tertiary,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SyncedLyricsPanel(
    lyrics: Lyrics.Synced,
    state: MusicUiState,
    nowElapsedRealtimeMs: Long,
    isVisible: Boolean,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentState by rememberUpdatedState(state)
    val mediaInfo = state.mediaInfo
    val isPlaying = mediaInfo?.playback == PlaybackStatus.Playing
    val staticPositionMs = currentPlaybackPositionMs(state, nowElapsedRealtimeMs, isVisible) ?: 0L

    // High-frequency position clock active only while this synced lyrics panel is visible and playing.
    val karaokePositionState = produceState(
        initialValue = staticPositionMs,
        key1 = isVisible,
        key2 = isPlaying,
        key3 = Triple(state.progressAnchor, mediaInfo?.positionMs, mediaInfo?.durationMs),
    ) {
        value = currentPlaybackPositionMs(currentState, SystemClock.elapsedRealtime(), isVisible) ?: 0L
        if (!isVisible || !isPlaying) return@produceState
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                withFrameNanos {
                    value = currentPlaybackPositionMs(currentState, SystemClock.elapsedRealtime(), true) ?: 0L
                }
            }
        }
    }

    val effectivePositionProvider = remember(isPlaying, isVisible, staticPositionMs, karaokePositionState) {
        { if (isVisible && isPlaying) karaokePositionState.value else staticPositionMs }
    }

    val lineTimings = remember(lyrics, mediaInfo?.durationMs) {
        lyrics.lines.mapIndexed { index, line ->
            val endMs = resolveLineEndMs(lyrics.lines, index, mediaInfo?.durationMs)
            computeLineCharTimings(line, endMs)
        }
    }

    val activeIndex by remember(lyrics, effectivePositionProvider) {
        derivedStateOf { activeLyricLineIndex(lyrics.lines, effectivePositionProvider()) }
    }

    val listState = rememberLazyListState()
    val viewportHeight by remember(listState) {
        derivedStateOf { listState.layoutInfo.viewportSize.height }
    }

    LaunchedEffect(lyrics, activeIndex, isVisible, viewportHeight) {
        val targetIndex = activeIndex ?: return@LaunchedEffect
        if (!isVisible || viewportHeight <= 0 || targetIndex !in lyrics.lines.indices) return@LaunchedEffect

        // Wait a frame so the newly active line is composed and measured with its active style.
        withFrameNanos { }

        suspend fun centerOnItem(index: Int) {
            val layoutInfo = listState.layoutInfo
            if (layoutInfo.viewportSize.height <= 0) return
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            val itemSize = visibleItem?.size
                ?: layoutInfo.visibleItemsInfo.takeIf { it.isNotEmpty() }
                    ?.let { items -> items.sumOf { it.size } / items.size }
                ?: 0
            val targetScrollOffset = centeredLyricScrollOffset(
                viewportStartOffset = layoutInfo.viewportStartOffset,
                viewportEndOffset = layoutInfo.viewportEndOffset,
                itemSize = itemSize,
            )
            if (visibleItem != null && abs(visibleItem.offset + targetScrollOffset) <= 1) return
            listState.animateScrollToItem(index = index, scrollOffset = targetScrollOffset)
        }

        centerOnItem(targetIndex)
        withFrameNanos { }
        centerOnItem(targetIndex)

        var lastMeasuredSize = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == targetIndex }
            ?.size
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == targetIndex }
                ?.size
        }.collect { measuredSize ->
            if (measuredSize != null && measuredSize != lastMeasuredSize) {
                lastMeasuredSize = measuredSize
                centerOnItem(targetIndex)
            }
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val verticalPadding = if (constraints.hasBoundedHeight) maxHeight / 2 else 86.dp
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(lyrics.lines, key = { index, _ -> index }) { index, line ->
                val currentActive = activeIndex
                when {
                    index == currentActive -> ActiveKaraokeLyricLine(
                        line = line,
                        timings = lineTimings[index],
                        positionProvider = effectivePositionProvider,
                        palette = palette,
                    )

                    currentActive != null && index < currentActive -> StaticLyricLine(
                        text = line.text,
                        color = palette.sungLyric,
                    )

                    else -> StaticLyricLine(
                        text = line.text,
                        color = palette.pendingLyric,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveKaraokeLyricLine(
    line: LyricLine,
    timings: List<CharTiming>,
    positionProvider: () -> Long,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    val positionMs = positionProvider()
    val styledText = buildKaraokeAnnotatedString(
        text = line.text,
        timings = timings,
        positionMs = positionMs,
        palette = palette,
    )
    Text(
        text = styledText,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun StaticLyricLine(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.ifEmpty { " " },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = color,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Normal,
        textAlign = TextAlign.Center,
    )
}

private fun buildKaraokeAnnotatedString(
    text: String,
    timings: List<CharTiming>,
    positionMs: Long,
    palette: MusicPalette,
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString(" ")
    if (timings.size != text.length) {
        return AnnotatedString(text, spanStyle = SpanStyle(color = palette.primary))
    }

    return buildAnnotatedString {
        append(text)
        var solidEnd = 0
        while (solidEnd < timings.size && positionMs >= timings[solidEnd].endMs + KARAOKE_REVEAL_GLOW_MS) {
            solidEnd++
        }
        if (solidEnd > 0) {
            addStyle(SpanStyle(color = palette.primary), start = 0, end = solidEnd)
        }

        var cursor = solidEnd
        while (cursor < timings.size && positionMs > timings[cursor].startMs) {
            val reveal = charRevealState(timings[cursor], positionMs)
            val shadow = if (reveal.glow > 0.01f) {
                Shadow(
                    color = palette.glow.copy(alpha = reveal.glow * 0.65f),
                    blurRadius = 10f * reveal.glow,
                )
            } else {
                null
            }
            addStyle(
                SpanStyle(
                    color = palette.primary.copy(alpha = reveal.alpha),
                    shadow = shadow,
                ),
                start = cursor,
                end = cursor + 1,
            )
            cursor++
        }

        if (cursor < timings.size) {
            addStyle(SpanStyle(color = palette.pendingLyric), start = cursor, end = timings.size)
        }
    }
}

@Composable
private fun PlainLyricsPanel(
    lyrics: Lyrics.Plain,
    palette: MusicPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = lyrics.text,
            color = palette.primary.copy(alpha = 0.9f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyMusicView(
    availability: MusicAvailability,
    appName: String?,
    palette: MusicPalette,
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
            tint = palette.secondary.copy(alpha = 0.48f),
            modifier = Modifier.size(30.dp),
        )
        Text(
            modifier = Modifier.padding(top = 14.dp),
            text = stringResource(message),
            color = palette.secondary,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (availability == MusicAvailability.NoMetadata) {
            appName?.takeIf(String::isNotBlank)?.let { name ->
                Text(
                    modifier = Modifier.padding(top = 5.dp),
                    text = name,
                    color = palette.tertiary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (availability == MusicAvailability.NoPermission) {
            TextButton(
                onClick = callbacks.onOpenNotificationSettings,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.primary),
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

private data class MusicPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val pendingLyric: Color,
    val sungLyric: Color,
    val glow: Color,
    val waveformPlayed: Color,
    val waveformPending: Color,
    val controlSurface: Color,
    val disabledControl: Color,
    val placeholderSurface: Color,
)

private val DayMusicPalette = MusicPalette(
    primary = TextPrimary,
    secondary = TextSecondary,
    tertiary = TextPrimary.copy(alpha = 0.56f),
    pendingLyric = TextPrimary.copy(alpha = KARAOKE_PENDING_ALPHA),
    sungLyric = TextPrimary.copy(alpha = 0.72f),
    glow = Color.White,
    waveformPlayed = TextPrimary,
    waveformPending = TextPrimary.copy(alpha = 0.28f),
    controlSurface = Color.White.copy(alpha = 0.16f),
    disabledControl = TextPrimary.copy(alpha = 0.28f),
    placeholderSurface = Surface1,
)

private val NightMusicPalette = MusicPalette(
    primary = NightRed,
    secondary = NightRed.copy(alpha = 0.68f),
    tertiary = NightRed.copy(alpha = 0.50f),
    pendingLyric = NightRed.copy(alpha = KARAOKE_PENDING_ALPHA),
    sungLyric = NightRed.copy(alpha = 0.72f),
    glow = NightRed,
    waveformPlayed = NightRed,
    waveformPending = NightRed.copy(alpha = 0.28f),
    controlSurface = NightRed.copy(alpha = 0.18f),
    disabledControl = NightRed.copy(alpha = 0.28f),
    placeholderSurface = NightRedDim.copy(alpha = 0.30f),
)

private fun interpolateMusicPalette(nightFraction: Float): MusicPalette = when {
    nightFraction <= 0f -> DayMusicPalette
    nightFraction >= 1f -> NightMusicPalette
    else -> MusicPalette(
        primary = lerp(DayMusicPalette.primary, NightMusicPalette.primary, nightFraction),
        secondary = lerp(DayMusicPalette.secondary, NightMusicPalette.secondary, nightFraction),
        tertiary = lerp(DayMusicPalette.tertiary, NightMusicPalette.tertiary, nightFraction),
        pendingLyric = lerp(DayMusicPalette.pendingLyric, NightMusicPalette.pendingLyric, nightFraction),
        sungLyric = lerp(DayMusicPalette.sungLyric, NightMusicPalette.sungLyric, nightFraction),
        glow = lerp(DayMusicPalette.glow, NightMusicPalette.glow, nightFraction),
        waveformPlayed = lerp(DayMusicPalette.waveformPlayed, NightMusicPalette.waveformPlayed, nightFraction),
        waveformPending = lerp(DayMusicPalette.waveformPending, NightMusicPalette.waveformPending, nightFraction),
        controlSurface = lerp(DayMusicPalette.controlSurface, NightMusicPalette.controlSurface, nightFraction),
        disabledControl = lerp(DayMusicPalette.disabledControl, NightMusicPalette.disabledControl, nightFraction),
        placeholderSurface = lerp(
            DayMusicPalette.placeholderSurface,
            NightMusicPalette.placeholderSurface,
            nightFraction,
        ),
    )
}

internal fun centeredLyricScrollOffset(
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    itemSize: Int,
): Int {
    val viewportCenterOffset = (viewportStartOffset + viewportEndOffset) / 2
    return -(viewportCenterOffset - itemSize / 2)
}

private sealed interface MusicContentMode {
    data class Empty(val availability: MusicAvailability, val appName: String?) : MusicContentMode
    data object Artwork : MusicContentMode
    data object Lyrics : MusicContentMode
}

private const val BACKGROUND_SCRIM_ALPHA = 0.60f
private const val MIN_WAVE_BARS = 24
private const val MAX_WAVE_BARS = 56
private const val WAVE_TICK_INTERVAL_MS = 33L
private const val WAVE_MAX_DELTA_SECONDS = 0.1f
private const val WAVE_ANGULAR_SPEED_RAD_PER_SEC = 2.6f
private const val TWO_PI = (2.0 * PI).toFloat()

@Preview(name = "Modo portada · acento ámbar ignorado", widthDp = 891, heightDp = 411)
@Composable
private fun ArtworkMusicPreview() {
    val state = MusicUiState(
        mediaInfo = MediaInfo(
            title = "Niebla de cobre",
            artist = "Dúo Horizonte",
            album = "Mapas para volver",
            appName = "Spotify",
            packageName = "dev.sample.player",
            playback = PlaybackStatus.Playing,
            positionMs = 81_000L,
            durationMs = 214_000L,
        ),
        artwork = null,
        availability = MusicAvailability.Available,
        canPlayPause = true,
        canSkipPrevious = true,
        canSkipNext = true,
        lyricsEnabled = true,
        lyricsState = MusicLyricsState.Available(Lyrics.Plain("Texto de ejemplo")),
        showLyrics = false,
    )
    StandbyTheme(UserSettings(clockStyle = ClockStyle.Minimal, theme = ThemeOption.Amber)) {
        MusicView(
            state = state,
            callbacks = MusicControlCallbacks(),
            isVisible = false,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Karaoke sincronizado · normal", widthDp = 891, heightDp = 411)
@Composable
private fun SyncedMusicKaraokePreview() {
    val lyrics = Lyrics.Synced(
        listOf(
            LyricLine(0L, "La primera línea de la canción"),
            LyricLine(6_000L, "Sigue la melodía"),
            LyricLine(12_000L, "Y llega el estribillo brillante"),
            LyricLine(18_000L, "La música continúa"),
        ),
    )
    val state = MusicUiState(
        mediaInfo = MediaInfo(
            title = "Canción de muestra",
            artist = "Artista de muestra",
            album = "Álbum de muestra",
            appName = "YouTube Music",
            packageName = "dev.sample.player",
            playback = PlaybackStatus.Playing,
            positionMs = 14_400L,
            durationMs = 180_000L,
        ),
        artwork = null,
        availability = MusicAvailability.Available,
        canPlayPause = true,
        canSkipPrevious = true,
        canSkipNext = true,
        lyricsEnabled = true,
        lyricsState = MusicLyricsState.Available(lyrics),
        showLyrics = true,
    )
    StandbyTheme(UserSettings(clockStyle = ClockStyle.Minimal, theme = ThemeOption.Mint)) {
        MusicView(
            state = state,
            callbacks = MusicControlCallbacks(),
            isVisible = false,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Karaoke sincronizado · nocturno", widthDp = 891, heightDp = 411)
@Composable
private fun SyncedMusicLyricsNightPreview() {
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
            positionMs = 13_800L,
            durationMs = 180_000L,
        ),
        artwork = null,
        availability = MusicAvailability.Available,
        canPlayPause = true,
        canSkipPrevious = true,
        canSkipNext = true,
        lyricsEnabled = true,
        lyricsState = MusicLyricsState.Available(lyrics),
        showLyrics = true,
    )
    StandbyTheme(UserSettings(clockStyle = ClockStyle.Night)) {
        MusicView(
            state = state,
            callbacks = MusicControlCallbacks(),
            isVisible = false,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Preview(name = "Modo letra cargando · cambio de pista", widthDp = 891, heightDp = 411)
@Composable
private fun LyricsLoadingModePreview() {
    val state = MusicUiState(
        mediaInfo = MediaInfo(
            title = "Siguiente pista",
            artist = "Nuevo artista",
            album = "Nuevo álbum",
            appName = "Spotify",
            packageName = "dev.sample.player",
            playback = PlaybackStatus.Playing,
            positionMs = 4_000L,
            durationMs = 3_725_000L,
        ),
        artwork = null,
        availability = MusicAvailability.Available,
        canPlayPause = true,
        canSkipPrevious = true,
        canSkipNext = true,
        lyricsEnabled = true,
        lyricsState = MusicLyricsState.Loading,
        showLyrics = true,
    )
    StandbyTheme {
        MusicView(
            state = state,
            callbacks = MusicControlCallbacks(),
            isVisible = false,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
