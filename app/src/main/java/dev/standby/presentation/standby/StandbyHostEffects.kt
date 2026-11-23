package dev.standby.presentation.standby

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.domain.PixelShiftSequence
import dev.standby.domain.model.ScreenOffDelay
import kotlinx.coroutines.delay

@Composable
fun StandbyHostSurface(
    screenOffDelay: ScreenOffDelay,
    timerEnabled: Boolean = true,
    onUserInteraction: () -> Unit = {},
    onScreenOff: () -> Unit,
    content: @Composable () -> Unit,
) {
    var interactionCount by remember { mutableIntStateOf(0) }
    val currentOnUserInteraction by rememberUpdatedState(onUserInteraction)
    val onInteraction by rememberUpdatedState {
        interactionCount++
        currentOnUserInteraction()
    }

    ScreenOffTimerEffect(
        delay = screenOffDelay,
        enabled = timerEnabled,
        interactionCount = interactionCount,
        onElapsed = onScreenOff,
    )

    PixelShiftSurface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                    onInteraction()
                    var pressed: Boolean
                    do {
                        pressed = awaitPointerEvent(pass = PointerEventPass.Initial)
                            .changes.any { it.pressed }
                    } while (pressed)
                }
            },
        content = content,
    )
}

@Composable
private fun ScreenOffTimerEffect(
    delay: ScreenOffDelay,
    enabled: Boolean,
    interactionCount: Int,
    onElapsed: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnElapsed by rememberUpdatedState(onElapsed)
    val durationMillis = when (delay) {
        ScreenOffDelay.Never -> 0L
        ScreenOffDelay.Minutes30 -> 30L * 60L * 1_000L
        ScreenOffDelay.Hour1 -> 60L * 60L * 1_000L
        ScreenOffDelay.Hours2 -> 2L * 60L * 60L * 1_000L
    }

    LaunchedEffect(lifecycleOwner, durationMillis, enabled, interactionCount) {
        if (!enabled || durationMillis == 0L) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(durationMillis)
            currentOnElapsed()
        }
    }
}

@Composable
private fun PixelShiftSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var step by remember { mutableIntStateOf(0) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(PIXEL_SHIFT_INTERVAL_MILLIS)
                step = (step + 1) % PixelShiftSequence.size()
            }
        }
    }

    val position = remember(step) { PixelShiftSequence.positionAt(step) }
    val offsetX by animateDpAsState(position.xDp.dp, tween(1_200), label = "pixelShiftX")
    val offsetY by animateDpAsState(position.yDp.dp, tween(1_200), label = "pixelShiftY")

    Box(
        modifier.fillMaxSize().offset {
            IntOffset(offsetX.roundToPx(), offsetY.roundToPx())
        },
    ) {
        content()
    }
}

private const val PIXEL_SHIFT_INTERVAL_MILLIS = 3L * 60L * 1_000L
