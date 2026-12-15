package dev.standby.presentation.standby.widgets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.standby.R
import dev.standby.domain.computeAnalogClockAngles
import dev.standby.domain.model.ThemeOption
import dev.standby.presentation.standby.clock.formatClockPeriod
import dev.standby.presentation.standby.clock.formatClockTime
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRed
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.Outline
import dev.standby.presentation.theme.Surface2
import dev.standby.presentation.theme.TextPrimary
import dev.standby.presentation.theme.TextTertiary
import dev.standby.presentation.theme.accent
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class AnalogClockWidgetState(
    val hour: Int,
    val minute: Int,
    val second: Int,
    val showSeconds: Boolean,
    val use24Hour: Boolean,
    val accentTheme: ThemeOption,
    val isNightStyle: Boolean,
)

@Composable
fun AnalogClockWidget(
    state: AnalogClockWidgetState,
    modifier: Modifier = Modifier,
) {
    val isNightMode = LocalStandbyNightMode.current || state.isNightStyle
    val locale = LocalConfiguration.current.locales[0]
    val localTime = LocalTime.of(
        state.hour.coerceIn(0, 23),
        state.minute.coerceIn(0, 59),
        state.second.coerceIn(0, 59),
    )
    val timeLabel = if (state.use24Hour) {
        formatClockTime(localTime, use24Hour = true, locale = locale)
    } else {
        val base = formatClockTime(localTime, use24Hour = false, locale = locale)
        val period = formatClockPeriod(localTime, locale)
        "$base $period"
    }
    val accessibilityLabel = stringResource(R.string.widget_analog_clock_description, timeLabel)

    val handAccentColor by animateColorAsState(
        targetValue = if (isNightMode) NightRed else state.accentTheme.accent(),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "analogClockAccent",
    )
    val dialBackgroundColor by animateColorAsState(
        targetValue = if (isNightMode) Black else Surface2,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "analogClockDialBg",
    )
    val dialRingColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.55f) else Outline.copy(alpha = 0.7f),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "analogClockDialRing",
    )
    val majorTickColor by animateColorAsState(
        targetValue = if (isNightMode) NightRed.copy(alpha = 0.85f) else TextPrimary.copy(alpha = 0.85f),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "analogClockMajorTicks",
    )
    val minorTickColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.5f) else TextTertiary.copy(alpha = 0.65f),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "analogClockMinorTicks",
    )
    val centerPinColor by animateColorAsState(
        targetValue = if (isNightMode) Black else Surface2,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "analogClockCenterPin",
    )

    val angles = computeAnalogClockAngles(
        hour = state.hour,
        minute = state.minute,
        second = state.second,
        includeSeconds = state.showSeconds,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(22.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
            },
        contentAlignment = Alignment.Center,
    ) {
        val dialSize = min(maxWidth, maxHeight)
        Box(
            modifier = Modifier.size(dialSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f
                val strokeScale = (radius / 110f).coerceIn(0.65f, 1.5f)

                drawCircle(
                    color = dialBackgroundColor,
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    color = dialRingColor,
                    radius = radius - strokeScale,
                    center = center,
                    style = Stroke(width = 1.5f * strokeScale),
                )

                val tickOuter = radius * 0.89f
                for (tick in 0 until 60) {
                    val isCardinal = tick % 15 == 0
                    val isHourTick = tick % 5 == 0
                    val angleRad = (tick * 6.0 - 90.0) * (PI / 180.0)
                    val tickLength = when {
                        isCardinal -> radius * 0.14f
                        isHourTick -> radius * 0.105f
                        else -> radius * 0.045f
                    }
                    val tickInner = tickOuter - tickLength
                    val start = Offset(
                        x = center.x + (cos(angleRad) * tickInner).toFloat(),
                        y = center.y + (sin(angleRad) * tickInner).toFloat(),
                    )
                    val end = Offset(
                        x = center.x + (cos(angleRad) * tickOuter).toFloat(),
                        y = center.y + (sin(angleRad) * tickOuter).toFloat(),
                    )
                    drawLine(
                        color = when {
                            isCardinal -> handAccentColor
                            isHourTick -> majorTickColor
                            else -> minorTickColor
                        },
                        start = start,
                        end = end,
                        strokeWidth = when {
                            isCardinal -> 3.4f * strokeScale
                            isHourTick -> 2.4f * strokeScale
                            else -> 1.1f * strokeScale
                        },
                        cap = StrokeCap.Round,
                    )
                }

                // Hour hand
                val hourRad = (angles.hourDegrees - 90.0) * (PI / 180.0)
                drawLine(
                    color = handAccentColor,
                    start = Offset(
                        x = center.x - (cos(hourRad) * radius * 0.10f).toFloat(),
                        y = center.y - (sin(hourRad) * radius * 0.10f).toFloat(),
                    ),
                    end = Offset(
                        x = center.x + (cos(hourRad) * radius * 0.48f).toFloat(),
                        y = center.y + (sin(hourRad) * radius * 0.48f).toFloat(),
                    ),
                    strokeWidth = 5.4f * strokeScale,
                    cap = StrokeCap.Round,
                )

                // Minute hand
                val minuteRad = (angles.minuteDegrees - 90.0) * (PI / 180.0)
                drawLine(
                    color = handAccentColor.copy(alpha = 0.92f),
                    start = Offset(
                        x = center.x - (cos(minuteRad) * radius * 0.12f).toFloat(),
                        y = center.y - (sin(minuteRad) * radius * 0.12f).toFloat(),
                    ),
                    end = Offset(
                        x = center.x + (cos(minuteRad) * radius * 0.72f).toFloat(),
                        y = center.y + (sin(minuteRad) * radius * 0.72f).toFloat(),
                    ),
                    strokeWidth = 3.6f * strokeScale,
                    cap = StrokeCap.Round,
                )

                // Optional second hand
                if (state.showSeconds) {
                    val secondRad = (angles.secondDegrees - 90.0) * (PI / 180.0)
                    drawLine(
                        color = handAccentColor.copy(alpha = 0.78f),
                        start = Offset(
                            x = center.x - (cos(secondRad) * radius * 0.18f).toFloat(),
                            y = center.y - (sin(secondRad) * radius * 0.18f).toFloat(),
                        ),
                        end = Offset(
                            x = center.x + (cos(secondRad) * radius * 0.78f).toFloat(),
                            y = center.y + (sin(secondRad) * radius * 0.78f).toFloat(),
                        ),
                        strokeWidth = 1.6f * strokeScale,
                        cap = StrokeCap.Round,
                    )
                }

                // Center hub
                drawCircle(
                    color = handAccentColor,
                    radius = 5.5f * strokeScale,
                    center = center,
                )
                drawCircle(
                    color = centerPinColor,
                    radius = 2.2f * strokeScale,
                    center = center,
                )
            }
        }
    }
}
