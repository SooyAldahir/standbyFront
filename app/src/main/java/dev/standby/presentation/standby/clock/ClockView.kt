package dev.standby.presentation.standby.clock

import android.text.format.DateFormat
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.presentation.standby.rememberCurrentDateTime
import dev.standby.presentation.theme.Inter
import dev.standby.presentation.theme.NightRed
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.SerifDisplay
import dev.standby.presentation.theme.standbyContentColor
import java.time.LocalDateTime

@Composable
fun ClockView(
    settings: UserSettings,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    nowOverride: LocalDateTime? = null,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val now = rememberCurrentDateTime(isVisible, nowOverride)
    val use24Hour = when (settings.timeFormat) {
        TimeFormat.System -> DateFormat.is24HourFormat(context)
        TimeFormat.H12 -> false
        TimeFormat.H24 -> true
    }
    val timeText = formatClockTime(now.toLocalTime(), use24Hour, locale)
    val period = if (use24Hour) null else formatClockPeriod(now.toLocalTime(), locale)
    val date = now.toLocalDate()
    val weekdayText = formatWeekday(date, locale)
    val dateText = formatCalendarDate(date, locale)
    val fullDescription = if (period == null) {
        androidx.compose.ui.res.stringResource(R.string.clock_time_description_24, timeText)
    } else {
        androidx.compose.ui.res.stringResource(R.string.clock_time_description, timeText, period)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = fullDescription },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = settings.clockStyle,
            animationSpec = tween(durationMillis = 440),
            label = "clockStyle",
        ) { style ->
            val dateFocused = style == ClockStyle.DateFocused &&
                (settings.showWeekday || settings.showDate)
            val clockFontSize = clockFontSize(
                height = maxHeight,
                width = if (dateFocused) maxWidth * 0.52f else maxWidth,
                heightRatio = if (style == ClockStyle.Bold) 0.82f else 0.56f,
                widthEm = when {
                    style == ClockStyle.Bold && period != null -> 3f
                    style == ClockStyle.Bold -> 2.8f
                    dateFocused && period != null -> 3.1f
                    else -> 2.9f
                },
                widthRatio = if (dateFocused) 0.92f else 0.96f,
            )
            val color = standbyContentColor(style, settings.theme)
            val secondaryColor = if (style == ClockStyle.Night) NightRedDim else color.copy(alpha = 0.72f)
            when (style) {
                ClockStyle.Minimal -> StandardClock(
                    timeText = timeText,
                    period = period,
                    weekday = weekdayText,
                    date = dateText,
                    showWeekday = settings.showWeekday,
                    showDate = settings.showDate,
                    fontSize = clockFontSize,
                    fontFamily = Inter,
                    fontWeight = FontWeight.Light,
                    color = color,
                    secondaryColor = secondaryColor,
                )

                ClockStyle.Bold -> StandardClock(
                    timeText = timeText,
                    period = period,
                    weekday = weekdayText,
                    date = dateText,
                    showWeekday = settings.showWeekday,
                    showDate = settings.showDate,
                    fontSize = clockFontSize,
                    fontFamily = Inter,
                    fontWeight = FontWeight.Black,
                    color = color,
                    secondaryColor = secondaryColor,
                )

                ClockStyle.Elegant -> StandardClock(
                    timeText = timeText,
                    period = period,
                    weekday = weekdayText,
                    date = dateText,
                    showWeekday = settings.showWeekday,
                    showDate = settings.showDate,
                    fontSize = clockFontSize,
                    fontFamily = SerifDisplay,
                    fontWeight = FontWeight.Normal,
                    color = color,
                    secondaryColor = secondaryColor,
                )

                ClockStyle.DateFocused -> DateFocusedClock(
                    timeText = timeText,
                    period = period,
                    weekday = weekdayText,
                    date = dateText,
                    showWeekday = settings.showWeekday,
                    showDate = settings.showDate,
                    fontSize = clockFontSize,
                    color = color,
                    secondaryColor = secondaryColor,
                )

                ClockStyle.Night -> StandardClock(
                    timeText = timeText,
                    period = period,
                    weekday = weekdayText,
                    date = dateText,
                    showWeekday = settings.showWeekday,
                    showDate = settings.showDate,
                    fontSize = clockFontSize,
                    fontFamily = Inter,
                    fontWeight = FontWeight.Light,
                    color = NightRed,
                    secondaryColor = NightRedDim,
                )
            }
        }
    }
}

@Composable
private fun StandardClock(
    timeText: String,
    period: String?,
    weekday: String,
    date: String,
    showWeekday: Boolean,
    showDate: Boolean,
    fontSize: TextUnit,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    color: androidx.compose.ui.graphics.Color,
    secondaryColor: androidx.compose.ui.graphics.Color,
) {
    val metadata = buildList {
        if (showWeekday) add(weekday)
        if (showDate) add(date)
    }.joinToString("  ·  ")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TimeLine(
            timeText = timeText,
            period = period,
            fontSize = fontSize,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            color = color,
            secondaryColor = secondaryColor,
        )
        if (metadata.isNotEmpty()) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = metadata,
                color = secondaryColor,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DateFocusedClock(
    timeText: String,
    period: String?,
    weekday: String,
    date: String,
    showWeekday: Boolean,
    showDate: Boolean,
    fontSize: TextUnit,
    color: androidx.compose.ui.graphics.Color,
    secondaryColor: androidx.compose.ui.graphics.Color,
) {
    if (!showWeekday && !showDate) {
        StandardClock(
            timeText = timeText,
            period = period,
            weekday = weekday,
            date = date,
            showWeekday = false,
            showDate = false,
            fontSize = fontSize,
            fontFamily = Inter,
            fontWeight = FontWeight.Light,
            color = color,
            secondaryColor = secondaryColor,
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        TimeLine(
            modifier = Modifier.weight(1.25f),
            timeText = timeText,
            period = period,
            fontSize = fontSize,
            fontFamily = Inter,
            fontWeight = FontWeight.Light,
            color = color,
            secondaryColor = secondaryColor,
        )
        Spacer(Modifier.width(44.dp))
        Column(
            modifier = Modifier.weight(0.9f),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            if (showWeekday) {
                Text(
                    text = weekday,
                    color = secondaryColor,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                )
            }
            if (showDate) {
                Text(
                    text = date,
                    color = color,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TimeLine(
    timeText: String,
    period: String?,
    fontSize: TextUnit,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    color: androidx.compose.ui.graphics.Color,
    secondaryColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = timeText,
            color = color,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                fontSize = fontSize,
                lineHeight = fontSize,
            ),
        )
        if (period != null) {
            Text(
                modifier = Modifier.padding(start = 10.dp, bottom = 12.dp),
                text = period,
                color = secondaryColor,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun clockFontSize(
    height: Dp,
    width: Dp,
    heightRatio: Float,
    widthEm: Float,
    widthRatio: Float,
): TextUnit {
    // The display clock ignores system font scaling so its geometry stays balanced across devices.
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(0.5f)
    val heightBoundSp = height.value * heightRatio / fontScale
    val widthBoundSp = width.value * widthRatio / widthEm / fontScale
    return minOf(heightBoundSp, widthBoundSp).sp
}
