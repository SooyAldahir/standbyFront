package dev.standby.presentation.standby.clock

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.domain.CYCLABLE_CLOCK_STYLES
import dev.standby.domain.SolarPalette
import dev.standby.domain.formatNextAlarm
import dev.standby.domain.isCyclableClockStyle
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.NextAlarm
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.presentation.settings.labelRes
import dev.standby.presentation.standby.rememberCurrentDateTime
import dev.standby.presentation.theme.Inter
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRed
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.SerifDisplay
import dev.standby.presentation.theme.standbyContentColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

private const val STYLE_INDICATOR_HIDE_DELAY_MS = 2_000L
private const val PENDING_STYLE_TIMEOUT_MS = 1_500L

@Composable
fun ClockView(
    settings: UserSettings,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    nextAlarm: NextAlarm? = null,
    nowOverride: LocalDateTime? = null,
    zoneIdOverride: ZoneId? = null,
    solarPaletteOverride: SolarPalette? = null,
    reducedMotionOverride: Boolean? = null,
    initialColorPickerOpen: Boolean = false,
    onClockStyleSelected: ((ClockStyle) -> Unit)? = null,
    onThemeSelected: ((ThemeOption) -> Unit)? = null,
    onColorPickerVisibleChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val isNightMode = LocalStandbyNightMode.current
    val now = rememberCurrentDateTime(isVisible, nowOverride)
    val zoneId = zoneIdOverride ?: ZoneId.systemDefault()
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
    val tomorrowLabel = stringResource(R.string.clock_alarm_tomorrow)
    val alarmText = if (settings.showNextAlarm) {
        formatNextAlarm(
            alarm = nextAlarm,
            nowMillis = now.atZone(zoneId).toInstant().toEpochMilli(),
            use24Hour = use24Hour,
            zoneId = zoneId,
            locale = locale,
            tomorrowLabel = tomorrowLabel,
        )
    } else {
        null
    }
    val fullDescription = if (period == null) {
        stringResource(R.string.clock_time_description_24, timeText)
    } else {
        stringResource(R.string.clock_time_description, timeText, period)
    }

    val canCycleStyles = onClockStyleSelected != null && isCyclableClockStyle(settings.clockStyle)
    val canOpenColorPicker = (onThemeSelected != null || initialColorPickerOpen) &&
        settings.clockStyle != ClockStyle.Night
    var isColorPickerOpen by remember { mutableStateOf(initialColorPickerOpen) }
    val latestOnColorPickerChanged by rememberUpdatedState(onColorPickerVisibleChanged)

    LaunchedEffect(isColorPickerOpen) {
        latestOnColorPickerChanged(isColorPickerOpen)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnColorPickerChanged(false) }
    }
    LaunchedEffect(isVisible, canOpenColorPicker) {
        if ((!isVisible || !canOpenColorPicker) && !initialColorPickerOpen) {
            isColorPickerOpen = false
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (canCycleStyles) {
            InteractiveClockStylePager(
                settings = settings,
                now = now,
                zoneId = zoneId,
                timeText = timeText,
                period = period,
                weekdayText = weekdayText,
                dateText = dateText,
                alarmText = alarmText,
                isVisible = isVisible,
                isNightMode = isNightMode,
                isColorPickerOpen = isColorPickerOpen,
                canOpenColorPicker = canOpenColorPicker,
                fullDescription = fullDescription,
                solarPaletteOverride = solarPaletteOverride,
                reducedMotionOverride = reducedMotionOverride,
                onClockStyleSelected = onClockStyleSelected,
                onOpenColorPicker = { isColorPickerOpen = true },
            )
        } else {
            val changeColorLabel = stringResource(R.string.clock_action_change_color)
            val haptics = LocalHapticFeedback.current
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(canOpenColorPicker) {
                        if (!canOpenColorPicker) return@pointerInput
                        detectTapGestures(
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                isColorPickerOpen = true
                            },
                        )
                    }
                    .semantics {
                        contentDescription = fullDescription
                        if (canOpenColorPicker) {
                            customActions = listOf(
                                CustomAccessibilityAction(changeColorLabel) {
                                    isColorPickerOpen = true
                                    true
                                },
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = settings.clockStyle,
                    animationSpec = tween(durationMillis = 440),
                    label = "clockStyle",
                ) { style ->
                    ClockStyleContent(
                        style = style,
                        settings = settings,
                        now = now,
                        zoneId = zoneId,
                        timeText = timeText,
                        period = period,
                        weekdayText = weekdayText,
                        dateText = dateText,
                        alarmText = alarmText,
                        maxWidth = maxWidth,
                        maxHeight = maxHeight,
                        isVisible = isVisible,
                        isNightMode = isNightMode,
                        solarPaletteOverride = solarPaletteOverride,
                        reducedMotionOverride = reducedMotionOverride,
                    )
                }
            }
        }

        if (canOpenColorPicker) {
            ClockColorPickerOverlay(
                visible = isColorPickerOpen,
                selectedTheme = settings.theme,
                onSelectTheme = { theme -> onThemeSelected?.invoke(theme) },
                onDismiss = { isColorPickerOpen = false },
            )
        }
    }
}

@Composable
private fun InteractiveClockStylePager(
    settings: UserSettings,
    now: LocalDateTime,
    zoneId: ZoneId,
    timeText: String,
    period: String?,
    weekdayText: String,
    dateText: String,
    alarmText: String?,
    isVisible: Boolean,
    isNightMode: Boolean,
    isColorPickerOpen: Boolean,
    canOpenColorPicker: Boolean,
    fullDescription: String,
    solarPaletteOverride: SolarPalette?,
    reducedMotionOverride: Boolean?,
    onClockStyleSelected: (ClockStyle) -> Unit,
    onOpenColorPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialIndex = remember {
        CYCLABLE_CLOCK_STYLES.indexOf(settings.clockStyle).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { CYCLABLE_CLOCK_STYLES.size },
    )
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val latestSettingsStyle by rememberUpdatedState(settings.clockStyle)
    val latestOnStyleSelected by rememberUpdatedState(onClockStyleSelected)
    var lastPersistedFromPager by remember { mutableStateOf<ClockStyle?>(null) }
    var indicatorRequest by remember { mutableIntStateOf(0) }
    var showIndicator by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settledIndex ->
                val settledStyle = CYCLABLE_CLOCK_STYLES.getOrNull(settledIndex) ?: return@collect
                if (settledStyle != latestSettingsStyle) {
                    lastPersistedFromPager = settledStyle
                    latestOnStyleSelected(settledStyle)
                }
            }
    }

    LaunchedEffect(lastPersistedFromPager) {
        if (lastPersistedFromPager != null) {
            delay(PENDING_STYLE_TIMEOUT_MS)
            lastPersistedFromPager = null
        }
    }

    LaunchedEffect(settings.clockStyle) {
        val targetIndex = CYCLABLE_CLOCK_STYLES.indexOf(settings.clockStyle)
        if (targetIndex < 0) return@LaunchedEffect
        val pending = lastPersistedFromPager
        if (pending != null) {
            if (settings.clockStyle == pending) {
                lastPersistedFromPager = null
            }
            return@LaunchedEffect
        }
        if (pagerState.currentPage != targetIndex && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    LaunchedEffect(pagerState.isScrollInProgress, indicatorRequest) {
        if (pagerState.isScrollInProgress) {
            showIndicator = true
        } else if (showIndicator || indicatorRequest > 0) {
            showIndicator = true
            delay(STYLE_INDICATOR_HIDE_DELAY_MS)
            showIndicator = false
            indicatorRequest = 0
        }
    }

    val changeColorLabel = stringResource(R.string.clock_action_change_color)
    val nextStyleLabel = stringResource(R.string.clock_action_next_style)
    val previousStyleLabel = stringResource(R.string.clock_action_previous_style)
    val currentStyle = CYCLABLE_CLOCK_STYLES.getOrElse(pagerState.currentPage) { settings.clockStyle }
    val currentStyleLabel = stringResource(currentStyle.labelRes())
    val indicatorDescription = stringResource(
        R.string.clock_style_indicator,
        pagerState.currentPage + 1,
        CYCLABLE_CLOCK_STYLES.size,
        currentStyleLabel,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = fullDescription
                customActions = buildList {
                    if (canOpenColorPicker) {
                        add(
                            CustomAccessibilityAction(changeColorLabel) {
                                onOpenColorPicker()
                                true
                            },
                        )
                    }
                    add(
                        CustomAccessibilityAction(nextStyleLabel) {
                            val nextIndex = (pagerState.currentPage + 1) % CYCLABLE_CLOCK_STYLES.size
                            indicatorRequest++
                            coroutineScope.launch { pagerState.animateScrollToPage(nextIndex) }
                            true
                        },
                    )
                    add(
                        CustomAccessibilityAction(previousStyleLabel) {
                            val previousIndex =
                                (pagerState.currentPage - 1 + CYCLABLE_CLOCK_STYLES.size) %
                                    CYCLABLE_CLOCK_STYLES.size
                            indicatorRequest++
                            coroutineScope.launch { pagerState.animateScrollToPage(previousIndex) }
                            true
                        },
                    )
                }
            },
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { index -> CYCLABLE_CLOCK_STYLES[index].name },
            userScrollEnabled = !isColorPickerOpen,
        ) { pageIndex ->
            val style = CYCLABLE_CLOCK_STYLES[pageIndex]
            val isStylePageVisible = isVisible &&
                (pagerState.currentPage == pageIndex || pagerState.targetPage == pageIndex)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(canOpenColorPicker, isColorPickerOpen) {
                        if (!canOpenColorPicker || isColorPickerOpen) return@pointerInput
                        detectTapGestures(
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenColorPicker()
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                ClockStyleContent(
                    style = style,
                    settings = settings,
                    now = now,
                    zoneId = zoneId,
                    timeText = timeText,
                    period = period,
                    weekdayText = weekdayText,
                    dateText = dateText,
                    alarmText = alarmText,
                    maxWidth = maxWidth,
                    maxHeight = maxHeight,
                    isVisible = isStylePageVisible,
                    isNightMode = isNightMode,
                    solarPaletteOverride = solarPaletteOverride,
                    reducedMotionOverride = reducedMotionOverride,
                )
            }
        }

        AnimatedVisibility(
            visible = showIndicator && !isColorPickerOpen,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            enter = fadeIn(animationSpec = tween(durationMillis = 180)),
            exit = fadeOut(animationSpec = tween(durationMillis = 500)),
        ) {
            Column(
                modifier = Modifier.semantics { contentDescription = indicatorDescription },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CYCLABLE_CLOCK_STYLES.indices.forEach { index ->
                    if (index > 0) Spacer(Modifier.height(6.dp))
                    val isCurrent = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(if (isCurrent) 6.dp else 4.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (isCurrent) 0.65f else 0.24f,
                                ),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockStyleContent(
    style: ClockStyle,
    settings: UserSettings,
    now: LocalDateTime,
    zoneId: ZoneId,
    timeText: String,
    period: String?,
    weekdayText: String,
    dateText: String,
    alarmText: String?,
    maxWidth: Dp,
    maxHeight: Dp,
    isVisible: Boolean,
    isNightMode: Boolean,
    solarPaletteOverride: SolarPalette?,
    reducedMotionOverride: Boolean?,
) {
    val hasMetadata = settings.showWeekday || settings.showDate || alarmText != null
    val dateFocused = style == ClockStyle.DateFocused &&
        (settings.showWeekday || settings.showDate)
    val clockFontSize = clockFontSize(
        height = maxHeight,
        width = if (dateFocused) maxWidth * 0.52f else maxWidth,
        heightRatio = when (style) {
            ClockStyle.Float -> if (hasMetadata) 0.78f else 0.88f
            ClockStyle.Bold -> 0.82f
            ClockStyle.Solar -> 0.62f
            ClockStyle.Minimal,
            ClockStyle.Elegant,
            ClockStyle.DateFocused,
            ClockStyle.Night -> 0.56f
        },
        widthEm = when {
            style == ClockStyle.Float && period != null -> 3.05f
            style == ClockStyle.Float -> 2.72f
            style == ClockStyle.Bold && period != null -> 3f
            style == ClockStyle.Bold -> 2.8f
            style == ClockStyle.Solar && period != null -> 3.0f
            style == ClockStyle.Solar -> 2.85f
            dateFocused && period != null -> 3.1f
            else -> 2.9f
        },
        widthRatio = when {
            dateFocused -> 0.92f
            style == ClockStyle.Float -> 0.92f
            else -> 0.96f
        },
    )
    val effectiveNight = isNightMode || style == ClockStyle.Night
    val targetColor = if (effectiveNight) NightRed else standbyContentColor(style, settings.theme)
    val targetSecondaryColor = if (effectiveNight) NightRedDim else targetColor.copy(alpha = 0.72f)
    val color by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "clockPrimaryColor",
    )
    val secondaryColor by animateColorAsState(
        targetValue = targetSecondaryColor,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "clockSecondaryColor",
    )

    when (style) {
        ClockStyle.Minimal -> StandardClock(
            timeText = timeText,
            period = period,
            weekday = weekdayText,
            date = dateText,
            alarmText = alarmText,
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
            alarmText = alarmText,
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
            alarmText = alarmText,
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
            alarmText = alarmText,
            showWeekday = settings.showWeekday,
            showDate = settings.showDate,
            fontSize = clockFontSize,
            color = color,
            secondaryColor = secondaryColor,
        )

        ClockStyle.Solar -> SolarClock(
            now = now,
            zoneId = zoneId,
            savedLocation = settings.weatherLocation,
            timeText = timeText,
            period = period,
            weekday = weekdayText,
            date = dateText,
            alarmText = alarmText,
            showWeekday = settings.showWeekday,
            showDate = settings.showDate,
            fontSize = clockFontSize,
            color = color,
            secondaryColor = secondaryColor,
            isNightMode = effectiveNight,
            paletteOverride = solarPaletteOverride,
        )

        ClockStyle.Float -> FloatClock(
            timeText = timeText,
            period = period,
            weekday = weekdayText,
            date = dateText,
            alarmText = alarmText,
            showWeekday = settings.showWeekday,
            showDate = settings.showDate,
            fontSize = clockFontSize,
            color = color,
            secondaryColor = secondaryColor,
            isVisible = isVisible,
            reducedMotionOverride = reducedMotionOverride,
        )

        ClockStyle.Night -> StandardClock(
            timeText = timeText,
            period = period,
            weekday = weekdayText,
            date = dateText,
            alarmText = alarmText,
            showWeekday = settings.showWeekday,
            showDate = settings.showDate,
            fontSize = clockFontSize,
            fontFamily = Inter,
            fontWeight = FontWeight.Light,
            color = color,
            secondaryColor = secondaryColor,
        )
    }
}

@Composable
private fun StandardClock(
    timeText: String,
    period: String?,
    weekday: String,
    date: String,
    alarmText: String?,
    showWeekday: Boolean,
    showDate: Boolean,
    fontSize: TextUnit,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    color: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    val metadata = buildList {
        if (showWeekday) add(weekday)
        if (showDate) add(date)
    }.joinToString("  ·  ")

    Column(
        modifier = modifier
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
        if (alarmText != null) {
            Spacer(Modifier.height(if (metadata.isNotEmpty()) 6.dp else 8.dp))
            NextAlarmIndicator(
                alarmText = alarmText,
                color = secondaryColor,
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
    alarmText: String?,
    showWeekday: Boolean,
    showDate: Boolean,
    fontSize: TextUnit,
    color: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    if (!showWeekday && !showDate) {
        StandardClock(
            timeText = timeText,
            period = period,
            weekday = weekday,
            date = date,
            alarmText = alarmText,
            showWeekday = false,
            showDate = false,
            fontSize = fontSize,
            fontFamily = Inter,
            fontWeight = FontWeight.Light,
            color = color,
            secondaryColor = secondaryColor,
            modifier = modifier,
        )
        return
    }

    Row(
        modifier = modifier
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
            if (alarmText != null) {
                Spacer(Modifier.height(10.dp))
                NextAlarmIndicator(
                    alarmText = alarmText,
                    color = secondaryColor,
                )
            }
        }
    }
}

@Composable
internal fun NextAlarmIndicator(
    alarmText: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.clock_next_alarm_description, alarmText)
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_alarm),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = alarmText,
            color = color,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
        )
    }
}

@Composable
internal fun TimeLine(
    timeText: String,
    period: String?,
    fontSize: TextUnit,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    color: Color,
    secondaryColor: Color,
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
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(0.5f)
    val heightBoundSp = height.value * heightRatio / fontScale
    val widthBoundSp = width.value * widthRatio / widthEm / fontScale
    return minOf(heightBoundSp, widthBoundSp).sp
}
