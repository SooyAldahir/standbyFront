package dev.standby.presentation.standby.photos

import android.text.format.DateFormat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import dev.standby.R
import dev.standby.domain.PhotoRotation
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.presentation.standby.clock.formatCalendarDate
import dev.standby.presentation.standby.clock.formatClockPeriod
import dev.standby.presentation.standby.clock.formatClockTime
import dev.standby.presentation.standby.clock.formatWeekday
import dev.standby.presentation.standby.rememberCurrentDateTime
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.Inter
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRed
import dev.standby.presentation.theme.NightRedDim
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import kotlin.random.Random

private const val PHOTO_INTERVAL_MS = 30_000L
private const val PHOTO_CROSSFADE_MS = 1_200
private const val NIGHT_SCRIM_ALPHA = 0.92f

private data class DecodedPhoto(
    val uri: String,
    val bitmap: ImageBitmap,
)

private data class PhotoDisplayState(
    val photo: DecodedPhoto,
    val position: Int,
    val total: Int,
)

@Composable
fun PhotosView(
    settings: UserSettings,
    isVisible: Boolean,
    decode: suspend (uri: String, width: Int, height: Int) -> ImageBitmap?,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    nowOverride: LocalDateTime? = null,
    previewPhoto: ImageBitmap? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val effectivelyVisible = isVisible && lifecycleState.isAtLeast(Lifecycle.State.STARTED)

    val latestDecode by rememberUpdatedState(decode)
    val rotation = remember(settings.photoUris) {
        PhotoRotation(settings.photoUris, Random.Default)
    }
    val advanceRequests = remember(rotation) { Channel<Unit>(Channel.CONFLATED) }

    var loadedState by remember { mutableStateOf<PhotoDisplayState?>(null) }
    var isExhausted by remember(rotation) { mutableStateOf(rotation.isEmpty) }

    DisposableEffect(Unit) {
        onDispose { loadedState = null }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Black),
    ) {
        val boxWidth = constraints.maxWidth
        val boxHeight = constraints.maxHeight

        if (previewPhoto == null) {
            LaunchedEffect(effectivelyVisible, rotation, boxWidth, boxHeight) {
                if (!effectivelyVisible) {
                    loadedState = null
                    return@LaunchedEffect
                }
                if (rotation.isEmpty) {
                    loadedState = null
                    isExhausted = true
                    return@LaunchedEffect
                }
                if (boxWidth <= 0 || boxHeight <= 0) return@LaunchedEffect

                suspend fun decodeCurrentValid(): PhotoDisplayState? {
                    while (!rotation.isEmpty) {
                        val uri = rotation.current ?: return null
                        val bitmap = latestDecode(uri, boxWidth, boxHeight)
                        if (bitmap != null) {
                            return PhotoDisplayState(
                                photo = DecodedPhoto(uri = uri, bitmap = bitmap),
                                position = rotation.currentIndex + 1,
                                total = rotation.size,
                            )
                        }
                        rotation.remove(uri)
                    }
                    return null
                }

                suspend fun preloadNextValid(currentUri: String): DecodedPhoto? {
                    while (rotation.size > 1) {
                        val nextUri = rotation.peekNext() ?: return null
                        if (nextUri == currentUri) return null
                        val bitmap = latestDecode(nextUri, boxWidth, boxHeight)
                        if (bitmap != null) {
                            return DecodedPhoto(uri = nextUri, bitmap = bitmap)
                        }
                        rotation.remove(nextUri)
                    }
                    return null
                }

                var active: PhotoDisplayState = decodeCurrentValid() ?: run {
                    loadedState = null
                    isExhausted = true
                    return@LaunchedEffect
                }
                loadedState = active
                isExhausted = false

                while (advanceRequests.tryReceive().isSuccess) {
                    // Drop taps queued before the first photo appeared.
                }

                while (rotation.size > 1) {
                    val preloadJob = async { preloadNextValid(active.photo.uri) }
                    withTimeoutOrNull(PHOTO_INTERVAL_MS) {
                        advanceRequests.receive()
                    }
                    val preloaded = preloadJob.await()

                    val nextUri = rotation.next()
                    if (nextUri == null) {
                        loadedState = null
                        isExhausted = true
                        return@LaunchedEffect
                    }
                    if (nextUri == active.photo.uri && rotation.size <= 1) {
                        active = active.copy(position = 1, total = 1)
                        loadedState = active
                        return@LaunchedEffect
                    }

                    val nextState = if (preloaded != null && preloaded.uri == nextUri) {
                        PhotoDisplayState(
                            photo = preloaded,
                            position = rotation.currentIndex + 1,
                            total = rotation.size,
                        )
                    } else {
                        decodeCurrentValid()
                    }
                    if (nextState == null) {
                        loadedState = null
                        isExhausted = true
                        return@LaunchedEffect
                    }
                    active = nextState
                    loadedState = active
                }
            }
        }

        val displayedState = remember(previewPhoto, loadedState) {
            if (previewPhoto != null) {
                PhotoDisplayState(
                    photo = DecodedPhoto(uri = "preview", bitmap = previewPhoto),
                    position = 1,
                    total = 1,
                )
            } else {
                loadedState
            }
        }
        val showEmpty = previewPhoto == null && isExhausted && displayedState == null

        if (showEmpty) {
            EmptyPhotosView(onOpenSettings = onOpenSettings)
        } else {
            val isNightMode = LocalStandbyNightMode.current || settings.clockStyle == ClockStyle.Night
            val nightScrimAlpha by animateFloatAsState(
                targetValue = if (isNightMode) NIGHT_SCRIM_ALPHA else 0f,
                animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
                label = "photoNightScrim",
            )
            val nextActionLabel = stringResource(R.string.photos_action_next)
            val photoDescription = displayedState?.let { state ->
                stringResource(R.string.photos_photo_description, state.position, state.total)
            }
            val canAdvance = previewPhoto == null && (displayedState?.total ?: 0) > 1

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(canAdvance, advanceRequests) {
                        if (!canAdvance) return@pointerInput
                        detectTapGestures(
                            onTap = { advanceRequests.trySend(Unit) },
                        )
                    }
                    .semantics {
                        if (photoDescription != null) {
                            contentDescription = photoDescription
                        }
                        if (canAdvance) {
                            customActions = listOf(
                                CustomAccessibilityAction(nextActionLabel) {
                                    advanceRequests.trySend(Unit)
                                    true
                                },
                            )
                        }
                    },
            ) {
                Crossfade(
                    targetState = displayedState?.photo,
                    animationSpec = tween(durationMillis = PHOTO_CROSSFADE_MS),
                    label = "photoCrossfade",
                ) { photo ->
                    if (photo != null) {
                        Image(
                            bitmap = photo.bitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Black),
                        )
                    }
                }

                // Subtle bottom readability gradient so white text stays legible on bright photos.
                if (displayedState != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(148.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)),
                                ),
                            ),
                    )
                }

                if (nightScrimAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Black.copy(alpha = nightScrimAlpha)),
                    )
                }

                PhotoClockOverlay(
                    settings = settings,
                    isVisible = effectivelyVisible,
                    isNightMode = isNightMode,
                    nowOverride = nowOverride,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 36.dp, bottom = 32.dp, end = 36.dp),
                )
            }
        }
    }
}

@Composable
private fun PhotoClockOverlay(
    settings: UserSettings,
    isVisible: Boolean,
    isNightMode: Boolean,
    nowOverride: LocalDateTime?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val now = rememberCurrentDateTime(isVisible = isVisible, nowOverride = nowOverride)
    val use24Hour = when (settings.timeFormat) {
        TimeFormat.System -> DateFormat.is24HourFormat(context)
        TimeFormat.H12 -> false
        TimeFormat.H24 -> true
    }
    val timeText = formatClockTime(now.toLocalTime(), use24Hour, locale)
    val period = if (use24Hour) null else formatClockPeriod(now.toLocalTime(), locale)
    val date = now.toLocalDate()
    val dateMetadata = buildList {
        if (settings.showWeekday) add(formatWeekday(date, locale))
        if (settings.showDate) add(formatCalendarDate(date, locale))
    }.joinToString("  ·  ")

    val primaryColor by animateColorAsState(
        targetValue = if (isNightMode) NightRed else Color.White,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "photoOverlayPrimary",
    )
    val secondaryColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim else Color.White.copy(alpha = 0.88f),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "photoOverlaySecondary",
    )
    val textShadow = if (isNightMode) {
        null
    } else {
        Shadow(
            color = Color.Black.copy(alpha = 0.65f),
            offset = Offset(0f, 2f),
            blurRadius = 12f,
        )
    }

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = timeText,
                color = primaryColor,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 48.sp,
                    lineHeight = 52.sp,
                    letterSpacing = (-1.2).sp,
                    fontFeatureSettings = "tnum",
                    shadow = textShadow,
                ),
                maxLines = 1,
            )
            if (period != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = period,
                    color = secondaryColor,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        shadow = textShadow,
                    ),
                    modifier = Modifier.padding(bottom = 7.dp),
                    maxLines = 1,
                )
            }
        }
        if (dateMetadata.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = dateMetadata,
                color = secondaryColor,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    shadow = textShadow,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyPhotosView(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.photos_empty_title),
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        TextButton(
            onClick = onOpenSettings,
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Text(stringResource(R.string.action_pick_photos))
        }
    }
}
