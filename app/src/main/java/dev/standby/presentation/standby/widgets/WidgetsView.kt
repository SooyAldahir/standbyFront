package dev.standby.presentation.standby.widgets

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.R
import dev.standby.domain.filterWidgetCalendarEvents
import dev.standby.domain.model.BatteryStatus
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.NextAlarm
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.WidgetType
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.clock.formatClockTime
import dev.standby.presentation.standby.rememberCurrentDateTime
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.Outline
import dev.standby.presentation.theme.Surface1
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

private const val INDICATOR_HIDE_DELAY_MS = 2_000L
private const val AUTO_ROTATE_INTERVAL_MS = 60_000L
private const val AUTO_ROTATE_RIGHT_STAGGER_MS = 30_000L

private sealed interface WidgetStackItem {
    val key: String

    data class BuiltIn(val type: WidgetType) : WidgetStackItem {
        override val key: String = "builtin_${type.name}"
    }

    data class Hosted(val appWidgetId: Int) : WidgetStackItem {
        override val key: String = "hosted_$appWidgetId"
    }
}

@Composable
fun WidgetsView(
    settings: UserSettings,
    calendarUiState: CalendarUiState,
    weatherUiState: WeatherUiState,
    batteryStatus: BatteryStatus?,
    nextAlarm: NextAlarm?,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    nowOverride: LocalDateTime? = null,
    onVisibilityChanged: (Boolean, Set<WidgetType>) -> Unit = { _, _ -> },
    onRequestCalendarPermission: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    createHostedWidgetView: (Context, Int) -> AppWidgetHostView? = { _, _ -> null },
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val lifecycleOwner = LocalLifecycleOwner.current
    val isInspection = LocalInspectionMode.current
    val isNightMode = LocalStandbyNightMode.current || settings.clockStyle == ClockStyle.Night
    val currentOnVisibilityChanged by rememberUpdatedState(onVisibilityChanged)

    var leftActiveWidgets by remember { mutableStateOf<Set<WidgetType>>(emptySet()) }
    var rightActiveWidgets by remember { mutableStateOf<Set<WidgetType>>(emptySet()) }
    val activeWidgets = remember(leftActiveWidgets, rightActiveWidgets) {
        leftActiveWidgets + rightActiveWidgets
    }

    DisposableEffect(isVisible, activeWidgets, lifecycleOwner) {
        fun reportVisibility() {
            val started = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            val effectiveVisible = isVisible && started
            currentOnVisibilityChanged(
                effectiveVisible,
                if (effectiveVisible) activeWidgets else emptySet(),
            )
        }
        val observer = LifecycleEventObserver { _, _ -> reportVisibility() }
        lifecycleOwner.lifecycle.addObserver(observer)
        reportVisibility()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentOnVisibilityChanged(false, emptySet())
        }
    }

    val use24Hour = when (settings.timeFormat) {
        TimeFormat.System -> DateFormat.is24HourFormat(context)
        TimeFormat.H12 -> false
        TimeFormat.H24 -> true
    }

    val nowMinute = rememberCurrentDateTime(isVisible = isVisible, nowOverride = nowOverride)
    val shouldTickSeconds = isVisible &&
        settings.widgetAnalogShowSeconds &&
        WidgetType.Clock in activeWidgets &&
        nowOverride == null &&
        !isInspection
    val secondPrecisionNow by produceState(
        initialValue = nowOverride ?: nowMinute,
        key1 = shouldTickSeconds,
        key2 = lifecycleOwner,
    ) {
        if (!shouldTickSeconds) return@produceState
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDateTime.now()
                val millisIntoSecond = System.currentTimeMillis() % 1_000L
                delay((1_000L - millisIntoSecond).coerceAtLeast(16L))
            }
        }
    }
    val analogNow = if (shouldTickSeconds) secondPrecisionNow else nowMinute

    val zoneId = ZoneId.systemDefault()
    val nowInstant = nowMinute.atZone(zoneId).toInstant()
    val nowMillis = nowInstant.toEpochMilli()
    val widgetCalendarEvents = remember(calendarUiState.upcomingEvents, nowInstant, zoneId) {
        filterWidgetCalendarEvents(
            events = calendarUiState.upcomingEvents,
            now = nowInstant,
            zoneId = zoneId,
            maxCount = 3,
        )
    }

    val hostedTimeText = formatClockTime(nowMinute.toLocalTime(), use24Hour, locale)
    val leftItems = remember(settings.leftWidgetStack, settings.leftHostedWidgets) {
        settings.leftWidgetStack.map(WidgetStackItem::BuiltIn) +
            settings.leftHostedWidgets.map(WidgetStackItem::Hosted)
    }
    val rightItems = remember(settings.rightWidgetStack, settings.rightHostedWidgets) {
        settings.rightWidgetStack.map(WidgetStackItem::BuiltIn) +
            settings.rightHostedWidgets.map(WidgetStackItem::Hosted)
    }

    val renderItem: @Composable (WidgetStackItem) -> Unit = { item ->
        when (item) {
            is WidgetStackItem.BuiltIn -> when (item.type) {
                WidgetType.Clock -> AnalogClockWidget(
                    state = AnalogClockWidgetState(
                        hour = analogNow.hour,
                        minute = analogNow.minute,
                        second = analogNow.second,
                        showSeconds = settings.widgetAnalogShowSeconds,
                        use24Hour = use24Hour,
                        accentTheme = settings.theme,
                        isNightStyle = settings.clockStyle == ClockStyle.Night,
                    ),
                )

                WidgetType.Calendar -> CalendarWidget(
                    state = CalendarWidgetState(
                        today = nowMinute.toLocalDate(),
                        upcomingEvents = widgetCalendarEvents,
                        permissionStatus = calendarUiState.permissionStatus,
                        use24Hour = use24Hour,
                    ),
                    onRequestCalendarPermission = onRequestCalendarPermission,
                )

                WidgetType.Weather -> WeatherWidget(
                    state = weatherUiState,
                    use24Hour = use24Hour,
                    onOpenSettings = onOpenSettings,
                )

                WidgetType.Battery -> BatteryWidget(
                    state = BatteryWidgetState(status = batteryStatus),
                )

                WidgetType.NextAlarm -> NextAlarmWidget(
                    state = NextAlarmWidgetState(
                        alarm = nextAlarm,
                        nowMillis = nowMillis,
                        use24Hour = use24Hour,
                    ),
                )
            }

            is WidgetStackItem.Hosted -> HostedWidgetCard(
                appWidgetId = item.appWidgetId,
                createView = createHostedWidgetView,
                isNightMode = isNightMode,
                timeText = hostedTimeText,
            )
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(Black)
            .padding(horizontal = 28.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WidgetStackCard(
            items = leftItems,
            stackLabel = stringResource(R.string.widgets_stack_left_label),
            indicatorAlignment = Alignment.CenterStart,
            autoRotateEnabled = settings.widgetAutoRotate,
            initialAutoRotateDelayMs = AUTO_ROTATE_INTERVAL_MS,
            isPageVisible = isVisible,
            onActiveWidgetsChanged = { leftActiveWidgets = it },
            itemContent = renderItem,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        WidgetStackCard(
            items = rightItems,
            stackLabel = stringResource(R.string.widgets_stack_right_label),
            indicatorAlignment = Alignment.CenterEnd,
            autoRotateEnabled = settings.widgetAutoRotate,
            initialAutoRotateDelayMs = AUTO_ROTATE_INTERVAL_MS + AUTO_ROTATE_RIGHT_STAGGER_MS,
            isPageVisible = isVisible,
            onActiveWidgetsChanged = { rightActiveWidgets = it },
            itemContent = renderItem,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun WidgetStackCard(
    items: List<WidgetStackItem>,
    stackLabel: String,
    indicatorAlignment: Alignment,
    autoRotateEnabled: Boolean,
    initialAutoRotateDelayMs: Long,
    isPageVisible: Boolean,
    onActiveWidgetsChanged: (Set<WidgetType>) -> Unit,
    itemContent: @Composable (WidgetStackItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isNightMode = LocalStandbyNightMode.current
    val cardBackgroundColor by animateColorAsState(
        targetValue = if (isNightMode) Black else Surface1,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "widgetCardBg",
    )
    val cardBorderColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.38f) else Outline.copy(alpha = 0.45f),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "widgetCardBorder",
    )
    val shape = RoundedCornerShape(32.dp)

    Surface(
        modifier = modifier,
        shape = shape,
        color = cardBackgroundColor,
        border = BorderStroke(1.dp, cardBorderColor),
    ) {
        if (items.isEmpty()) {
            LaunchedEffect(Unit) { onActiveWidgetsChanged(emptySet()) }
            val emptyLabel = stringResource(R.string.widgets_stack_empty)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$stackLabel: $emptyLabel"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = emptyLabel,
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            key(items) {
                WidgetStackPager(
                    items = items,
                    stackLabel = stackLabel,
                    indicatorAlignment = indicatorAlignment,
                    autoRotateEnabled = autoRotateEnabled,
                    initialAutoRotateDelayMs = initialAutoRotateDelayMs,
                    isPageVisible = isPageVisible,
                    onActiveWidgetsChanged = onActiveWidgetsChanged,
                    itemContent = itemContent,
                )
            }
        }
    }
}

@Composable
private fun WidgetStackPager(
    items: List<WidgetStackItem>,
    stackLabel: String,
    indicatorAlignment: Alignment,
    autoRotateEnabled: Boolean,
    initialAutoRotateDelayMs: Long,
    isPageVisible: Boolean,
    onActiveWidgetsChanged: (Set<WidgetType>) -> Unit,
    itemContent: @Composable (WidgetStackItem) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnActiveWidgetsChanged by rememberUpdatedState(onActiveWidgetsChanged)

    var isTouching by remember { mutableStateOf(false) }
    var interactionCounter by remember { mutableIntStateOf(0) }
    var touchedWhileVisible by remember { mutableStateOf(false) }
    var indicatorRequest by remember { mutableIntStateOf(0) }
    var showIndicator by remember { mutableStateOf(false) }

    LaunchedEffect(isPageVisible) {
        if (!isPageVisible) {
            touchedWhileVisible = false
        }
    }

    val activeWidgets by remember(items, pagerState) {
        derivedStateOf {
            buildSet {
                (items.getOrNull(pagerState.currentPage) as? WidgetStackItem.BuiltIn)?.type?.let(::add)
                (items.getOrNull(pagerState.targetPage) as? WidgetStackItem.BuiltIn)?.type?.let(::add)
            }
        }
    }

    LaunchedEffect(activeWidgets) {
        currentOnActiveWidgetsChanged(activeWidgets)
    }

    LaunchedEffect(pagerState.isScrollInProgress, indicatorRequest, items.size) {
        if (items.size <= 1) {
            showIndicator = false
            return@LaunchedEffect
        }
        if (pagerState.isScrollInProgress) {
            showIndicator = true
        } else if (showIndicator || indicatorRequest > 0) {
            showIndicator = true
            delay(INDICATOR_HIDE_DELAY_MS)
            showIndicator = false
            indicatorRequest = 0
        }
    }

    LaunchedEffect(
        autoRotateEnabled,
        isPageVisible,
        items.size,
        isTouching,
        interactionCounter,
        lifecycleOwner,
    ) {
        if (!autoRotateEnabled || !isPageVisible || items.size <= 1 || isTouching) {
            return@LaunchedEffect
        }
        val firstWait = if (!touchedWhileVisible) initialAutoRotateDelayMs else AUTO_ROTATE_INTERVAL_MS
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            delay(firstWait)
            while (true) {
                if (!isTouching && !pagerState.isScrollInProgress && items.size > 1) {
                    val nextIndex = (pagerState.currentPage + 1) % items.size
                    pagerState.animateScrollToPage(nextIndex)
                }
                delay(AUTO_ROTATE_INTERVAL_MS)
            }
        }
    }

    val nextActionLabel = stringResource(R.string.widgets_action_next)
    val previousActionLabel = stringResource(R.string.widgets_action_previous)
    val indicatorDescription = stringResource(
        R.string.widgets_stack_indicator,
        stackLabel,
        (pagerState.currentPage + 1).coerceIn(1, items.size),
        items.size,
    )

    val stackModifier = Modifier
        .fillMaxSize()
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                isTouching = true
                touchedWhileVisible = true
                interactionCounter++
                var pressed: Boolean
                do {
                    pressed = awaitPointerEvent(pass = PointerEventPass.Initial)
                        .changes.any { it.pressed }
                } while (pressed)
                isTouching = false
                interactionCounter++
            }
        }
        .semantics {
            if (items.size > 1) {
                customActions = listOf(
                    CustomAccessibilityAction(nextActionLabel) {
                        val nextPage = (pagerState.currentPage + 1) % items.size
                        touchedWhileVisible = true
                        interactionCounter++
                        indicatorRequest++
                        coroutineScope.launch { pagerState.animateScrollToPage(nextPage) }
                        true
                    },
                    CustomAccessibilityAction(previousActionLabel) {
                        val previousPage = (pagerState.currentPage - 1 + items.size) % items.size
                        touchedWhileVisible = true
                        interactionCounter++
                        indicatorRequest++
                        coroutineScope.launch { pagerState.animateScrollToPage(previousPage) }
                        true
                    },
                )
            }
        }

    Box(modifier = stackModifier) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { index -> items[index].key },
            userScrollEnabled = items.size > 1,
        ) { pageIndex ->
            val item = items.getOrNull(pageIndex) ?: return@VerticalPager
            itemContent(item)
        }

        if (items.size > 1) {
            AnimatedVisibility(
                visible = showIndicator,
                modifier = Modifier
                    .align(indicatorAlignment)
                    .padding(horizontal = 10.dp),
                enter = fadeIn(animationSpec = tween(durationMillis = 180)),
                exit = fadeOut(animationSpec = tween(durationMillis = 500)),
            ) {
                Column(
                    modifier = Modifier.semantics {
                        contentDescription = indicatorDescription
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    items.indices.forEach { index ->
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
}
