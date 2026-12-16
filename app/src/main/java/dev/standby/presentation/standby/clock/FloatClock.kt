package dev.standby.presentation.standby.clock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.domain.computeFloatDigitTransform
import dev.standby.domain.splitFloatClockDigits
import dev.standby.platform.device.AnimationScaleMonitor
import dev.standby.presentation.theme.FloatDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

private const val FLOAT_PHASE_WRAP_SECONDS = 3_600f
private const val FLOAT_TICK_INTERVAL_MS = 33L
private const val FLOAT_MAX_DELTA_SECONDS = 0.1f
private const val DIGIT_ENTER_MS = 380
private const val DIGIT_EXIT_MS = 320

/**
 * Float clock style: oversized, heavily rounded solid-accent numerals that gently drift and tilt
 * with staggered 8-12 s cycles. The floating phase is read exclusively inside [graphicsLayer] so
 * no recomposition occurs per frame, pauses immediately when invisible or stopped, and stays still
 * when system animations are disabled (ANIMATOR_DURATION_SCALE == 0).
 */
@Composable
internal fun FloatClock(
    timeText: String,
    period: String?,
    weekday: String,
    date: String,
    alarmText: String?,
    showWeekday: Boolean,
    showDate: Boolean,
    fontSize: TextUnit,
    color: Color,
    secondaryColor: Color,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    reducedMotionOverride: Boolean? = null,
) {
    val reducedMotion = rememberReducedMotion(
        isVisible = isVisible,
        override = reducedMotionOverride,
    )
    val isInspection = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val phaseSeconds = remember { mutableFloatStateOf(0f) }
    val shouldAnimate = isVisible && !reducedMotion && !isInspection

    LaunchedEffect(shouldAnimate, reducedMotion, lifecycleOwner) {
        if (reducedMotion) {
            phaseSeconds.floatValue = 0f
            return@LaunchedEffect
        }
        if (!shouldAnimate) return@LaunchedEffect

        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = System.nanoTime()
            while (true) {
                delay(FLOAT_TICK_INTERVAL_MS)
                val nowNanos = System.nanoTime()
                val deltaSeconds = ((nowNanos - lastNanos) / 1_000_000_000f)
                    .coerceIn(0f, FLOAT_MAX_DELTA_SECONDS)
                lastNanos = nowNanos
                phaseSeconds.floatValue = (phaseSeconds.floatValue + deltaSeconds) % FLOAT_PHASE_WRAP_SECONDS
            }
        }
    }

    val digitSlots = remember(timeText) { splitFloatClockDigits(timeText) }
    val metadata = buildList {
        if (showWeekday) add(weekday)
        if (showDate) add(date)
    }.joinToString("  ·  ")

    val digitStyle = TextStyle(
        fontFamily = FloatDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        lineHeight = fontSize,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy((-2).dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                digitSlots.forEachIndexed { index, slot ->
                    key(slot.key) {
                        FloatingDigitSlot(
                            char = slot.char,
                            slotIndex = index,
                            isColon = slot.isColon,
                            phaseSeconds = phaseSeconds,
                            reducedMotion = reducedMotion,
                            isInspection = isInspection,
                            textStyle = digitStyle,
                            color = color,
                        )
                    }
                }
            }
            if (period != null) {
                Text(
                    modifier = Modifier.padding(start = 8.dp, bottom = 18.dp),
                    text = period,
                    color = secondaryColor,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (metadata.isNotEmpty() || alarmText != null) {
            Spacer(Modifier.height(2.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (metadata.isNotEmpty()) {
                    Text(
                        text = metadata,
                        color = secondaryColor,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                }
                if (alarmText != null) {
                    NextAlarmIndicator(
                        alarmText = alarmText,
                        color = secondaryColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingDigitSlot(
    char: Char,
    slotIndex: Int,
    isColon: Boolean,
    phaseSeconds: FloatState,
    reducedMotion: Boolean,
    isInspection: Boolean,
    textStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.graphicsLayer {
            val effectiveReduced = reducedMotion || isInspection
            val transform = computeFloatDigitTransform(
                slotIndex = slotIndex,
                isColon = isColon,
                elapsedSeconds = phaseSeconds.floatValue,
                reducedMotion = effectiveReduced,
            )
            translationX = transform.offsetXDp.dp.toPx()
            translationY = transform.offsetYDp.dp.toPx()
            rotationZ = transform.rotationDegrees
        },
        contentAlignment = Alignment.Center,
    ) {
        if (isColon) {
            Text(
                text = char.toString(),
                color = color,
                style = textStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        } else {
            AnimatedContent(
                targetState = char,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (
                            slideInVertically(
                                animationSpec = tween(
                                    durationMillis = DIGIT_ENTER_MS,
                                    easing = FastOutSlowInEasing,
                                ),
                                initialOffsetY = { fullHeight -> (fullHeight * 0.24f).toInt() },
                            ) + fadeIn(tween(durationMillis = DIGIT_ENTER_MS - 60))
                            ) togetherWith (
                            slideOutVertically(
                                animationSpec = tween(
                                    durationMillis = DIGIT_EXIT_MS,
                                    easing = FastOutSlowInEasing,
                                ),
                                targetOffsetY = { fullHeight -> -(fullHeight * 0.24f).toInt() },
                            ) + fadeOut(tween(durationMillis = DIGIT_EXIT_MS - 60))
                            ) using SizeTransform(clip = false)
                    }
                },
                contentAlignment = Alignment.Center,
                label = "floatDigit",
            ) { targetChar ->
                Text(
                    text = targetChar.toString(),
                    color = color,
                    style = textStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun rememberReducedMotion(
    isVisible: Boolean,
    override: Boolean? = null,
): Boolean {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val reducedFlow = remember(context, isVisible, isInspection, override) {
        when {
            override != null -> flowOf(override)
            !isVisible || isInspection -> flowOf(false)
            else -> AnimationScaleMonitor.observeReducedMotion(context)
        }
    }
    val initial = remember(context, isInspection, override) {
        when {
            override != null -> override
            isInspection -> false
            else -> AnimationScaleMonitor.isReducedMotion(context)
        }
    }
    return reducedFlow.collectAsStateWithLifecycle(
        initialValue = initial,
        minActiveState = Lifecycle.State.STARTED,
    ).value
}
