package dev.standby.presentation.standby

import android.appwidget.AppWidgetHostView
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.standby.R
import dev.standby.domain.model.BatteryStatus
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.LiveActivity
import dev.standby.domain.model.NextAlarm
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.WidgetType
import dev.standby.presentation.standby.activities.LiveActivityOverlay
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.calendar.CalendarView
import dev.standby.presentation.standby.clock.ClockView
import dev.standby.presentation.standby.music.MusicControlCallbacks
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.music.MusicView
import dev.standby.presentation.standby.notifications.NotificationsUiState
import dev.standby.presentation.standby.notifications.NotificationsView
import dev.standby.presentation.standby.photos.PhotosView
import dev.standby.presentation.standby.widgets.WeatherUiState
import dev.standby.presentation.standby.widgets.WidgetsView
import dev.standby.presentation.theme.Black
import kotlinx.coroutines.delay

/** Shared Standby surface. State and actions are supplied by its host. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StandbyScreen(
    settings: UserSettings?,
    musicUiState: MusicUiState,
    calendarUiState: CalendarUiState,
    notificationsUiState: NotificationsUiState,
    modifier: Modifier = Modifier,
    nextAlarm: NextAlarm? = null,
    batteryStatus: BatteryStatus? = null,
    weatherUiState: WeatherUiState = WeatherUiState.Disabled,
    musicCallbacks: MusicControlCallbacks = MusicControlCallbacks(),
    onRequestCalendarPermission: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onHideNotification: (String) -> Unit = {},
    onMusicPageVisibilityChanged: (Boolean) -> Unit = {},
    onCalendarPageVisibilityChanged: (Boolean) -> Unit = {},
    onWidgetsVisibilityChanged: (Boolean, Set<WidgetType>) -> Unit = { _, _ -> },
    onClockStyleSelected: ((ClockStyle) -> Unit)? = null,
    onThemeSelected: ((ThemeOption) -> Unit)? = null,
    onDecodePhoto: suspend (uri: String, width: Int, height: Int) -> ImageBitmap? = { _, _, _ -> null },
    liveActivities: List<LiveActivity> = emptyList(),
    liveActivityIcons: Map<String, ImageBitmap> = emptyMap(),
    onHideLiveActivity: (String) -> Unit = {},
    onLiveActivityAction: (String, Int) -> Unit = { _, _ -> },
    screenBlanked: Boolean = false,
    onUserInteraction: () -> Unit = {},
    createHostedWidgetView: (Context, Int) -> AppWidgetHostView? = { _, _ -> null },
) {
    var indicatorRequest by remember { mutableIntStateOf(0) }
    var isClockColorPickerOpen by remember { mutableStateOf(false) }
    val hasLiveActivities = liveActivities.isNotEmpty()
    var lastNonEmptyActivities by remember { mutableStateOf(liveActivities) }
    if (hasLiveActivities) {
        lastNonEmptyActivities = liveActivities
    }
    val isCurrentlyBlanked by rememberUpdatedState(screenBlanked)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                    if (!isCurrentlyBlanked) {
                        indicatorRequest++
                    }
                    var isPressed: Boolean
                    do {
                        isPressed = awaitPointerEvent(pass = PointerEventPass.Initial)
                            .changes.any { it.pressed }
                    } while (isPressed)
                }
            },
    ) {
        if (settings != null) {
            val pages = remember(settings) { visiblePages(settings) }
            val pagerState = rememberPagerState(
                initialPage = initialPageIndex(pages),
                pageCount = { pages.size },
            )
            val lifecycleOwner = LocalLifecycleOwner.current
            val currentOnCalendarVisibility by rememberUpdatedState(onCalendarPageVisibilityChanged)
            val currentPage = pages.getOrNull(pagerState.currentPage)
            val targetPage = pages.getOrNull(pagerState.targetPage)
            val isCalendarPageVisible = currentPage == StandbyPage.Calendar || targetPage == StandbyPage.Calendar

            DisposableEffect(isCalendarPageVisible, lifecycleOwner) {
                fun reportCalendarVisibility() {
                    currentOnCalendarVisibility(
                        isCalendarPageVisible &&
                            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                    )
                }
                val observer = LifecycleEventObserver { _, _ -> reportCalendarVisibility() }
                lifecycleOwner.lifecycle.addObserver(observer)
                reportCalendarVisibility()
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    currentOnCalendarVisibility(false)
                }
            }

            var showPageIndicator by remember { mutableStateOf(false) }

            LaunchedEffect(pagerState.currentPage, indicatorRequest, pages.size) {
                if (pages.size > 1) {
                    showPageIndicator = true
                    delay(3_000L)
                    showPageIndicator = false
                } else {
                    showPageIndicator = false
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { index -> pages[index].name },
                userScrollEnabled = pages.size > 1 && !isClockColorPickerOpen && !hasLiveActivities,
            ) { pageIndex ->
                val page = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                val pageDescription = when (page) {
                    StandbyPage.Widgets -> stringResource(R.string.standby_widgets_page)
                    StandbyPage.Clock -> stringResource(R.string.standby_clock_page)
                    StandbyPage.Photos -> stringResource(R.string.standby_photos_page)
                    StandbyPage.Music -> stringResource(R.string.standby_music_page)
                    StandbyPage.Calendar -> stringResource(R.string.standby_calendar_page)
                    StandbyPage.Notifications -> stringResource(R.string.standby_notifications_page)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { contentDescription = pageDescription },
                ) {
                    when (page) {
                        StandbyPage.Widgets -> WidgetsView(
                            settings = settings,
                            calendarUiState = calendarUiState,
                            weatherUiState = weatherUiState,
                            batteryStatus = batteryStatus,
                            nextAlarm = nextAlarm,
                            isVisible = pagerState.currentPage == pageIndex ||
                                pagerState.targetPage == pageIndex,
                            onVisibilityChanged = onWidgetsVisibilityChanged,
                            onRequestCalendarPermission = onRequestCalendarPermission,
                            onOpenSettings = onOpenSettings,
                            createHostedWidgetView = createHostedWidgetView,
                        )

                        StandbyPage.Clock -> ClockView(
                            settings = settings,
                            isVisible = pagerState.currentPage == pageIndex,
                            nextAlarm = nextAlarm,
                            onClockStyleSelected = onClockStyleSelected,
                            onThemeSelected = onThemeSelected,
                            onColorPickerVisibleChanged = { isClockColorPickerOpen = it },
                        )

                        StandbyPage.Photos -> PhotosView(
                            settings = settings,
                            isVisible = pagerState.currentPage == pageIndex ||
                                pagerState.targetPage == pageIndex,
                            decode = onDecodePhoto,
                            onOpenSettings = onOpenSettings,
                        )

                        StandbyPage.Music -> MusicView(
                            state = musicUiState,
                            callbacks = musicCallbacks.copy(
                                onOpenNotificationSettings = onOpenNotificationSettings,
                            ),
                            isVisible = pagerState.currentPage == pageIndex || pagerState.targetPage == pageIndex,
                            onVisibilityChanged = onMusicPageVisibilityChanged,
                        )

                        StandbyPage.Calendar -> CalendarView(
                            state = calendarUiState,
                            isVisible = pagerState.currentPage == pageIndex,
                            onRequestCalendarPermission = onRequestCalendarPermission,
                        )

                        StandbyPage.Notifications -> NotificationsView(
                            state = notificationsUiState,
                            onHideNotification = onHideNotification,
                        )
                    }
                }
            }

            if (pages.size > 1) {
                AnimatedVisibility(
                    visible = showPageIndicator && !isClockColorPickerOpen && !hasLiveActivities,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(animationSpec = tween(durationMillis = 180)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 620)),
                ) {
                    val indicatorDescription = stringResource(
                        R.string.standby_page_indicator,
                        pagerState.currentPage + 1,
                        pages.size,
                    )
                    Row(
                        modifier = Modifier
                            .padding(bottom = 26.dp, start = 16.dp, end = 16.dp, top = 12.dp)
                            .semantics {
                                contentDescription = indicatorDescription
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        pages.indices.forEach { index ->
                            if (index > 0) Spacer(Modifier.width(7.dp))
                            Box(
                                modifier = Modifier
                                    .size(if (index == pagerState.currentPage) 6.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(
                                            alpha = if (index == pagerState.currentPage) 0.4f else 0.19f,
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = hasLiveActivities,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(animationSpec = tween(durationMillis = 300)),
            exit = fadeOut(animationSpec = tween(durationMillis = 300)),
        ) {
            LiveActivityOverlay(
                activities = if (hasLiveActivities) liveActivities else lastNonEmptyActivities,
                isVisible = hasLiveActivities,
                onHide = onHideLiveActivity,
                onAction = onLiveActivityAction,
                appIcons = liveActivityIcons,
            )
        }

        DarkScreenBlankOverlay(
            screenBlanked = screenBlanked,
            onUserInteraction = onUserInteraction,
        )
    }
}

@Composable
internal fun DarkScreenBlankOverlay(
    screenBlanked: Boolean,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val blankAlpha by animateFloatAsState(
        targetValue = if (screenBlanked) 1f else 0f,
        animationSpec = tween(durationMillis = DARK_SCREEN_FADE_MILLIS),
        label = "darkScreenBlankAlpha",
    )
    if (blankAlpha > 0f) {
        val consumeTouches = blankAlpha > BLANK_TOUCH_CONSUMPTION_ALPHA
        val currentOnUserInteraction by rememberUpdatedState(onUserInteraction)
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawBehind { drawRect(color = Black, alpha = blankAlpha) }
                .then(
                    if (consumeTouches) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                currentOnUserInteraction()
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

private const val DARK_SCREEN_FADE_MILLIS = 600
private const val BLANK_TOUCH_CONSUMPTION_ALPHA = 0.5f
