package dev.standby.presentation.standby.activities

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.R
import dev.standby.domain.formatLiveTimer
import dev.standby.domain.liveTimerDisplayMillis
import dev.standby.domain.model.LiveActivity
import dev.standby.domain.model.LiveActivityAction
import dev.standby.domain.model.LiveProgress
import dev.standby.domain.model.LiveTimer
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.Inter
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRed
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.Outline
import dev.standby.presentation.theme.Surface2
import dev.standby.presentation.theme.Surface3
import dev.standby.presentation.theme.TextPrimary
import dev.standby.presentation.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private const val TIMER_TICK_MILLIS = 1_000L
private const val DISMISS_HEIGHT_FRACTION = 0.25f
private const val MAX_VISIBLE_ACTIONS = 3

/** Full-screen overlay showing active timers, navigation, and delivery progress above Standby. */
@Composable
fun LiveActivityOverlay(
    activities: List<LiveActivity>,
    isVisible: Boolean,
    onHide: (key: String) -> Unit,
    onAction: (key: String, index: Int) -> Unit,
    modifier: Modifier = Modifier,
    nowOverride: Long? = null,
    appIcons: Map<String, ImageBitmap> = emptyMap(),
) {
    if (activities.isEmpty()) return

    val hasAnyTimer = remember(activities) { activities.any { it.timer != null } }
    val nowMillis = rememberLiveClockMillis(
        enabled = isVisible && hasAnyTimer,
        nowOverride = nowOverride,
    )
    val isNightMode = LocalStandbyNightMode.current
    val locale = LocalConfiguration.current.locales[0]
    val primaryColor by animateColorAsState(
        targetValue = if (isNightMode) NightRed else TextPrimary,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "liveActivityPrimaryColor",
    )
    val secondaryColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim else TextSecondary,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "liveActivitySecondaryColor",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Black),
    ) {
        val containerHeightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)
        val dismissThresholdPx = containerHeightPx * DISMISS_HEIGHT_FRACTION
        val latestOnHide by rememberUpdatedState(onHide)
        val latestOnAction by rememberUpdatedState(onAction)

        if (activities.size == 1) {
            val activity = activities.first()
            SingleActivitySwipeContainer(
                activityKey = activity.key,
                dismissThresholdPx = dismissThresholdPx,
                containerHeightPx = containerHeightPx,
                onDismiss = { latestOnHide(activity.key) },
            ) {
                LiveActivityPage(
                    activity = activity,
                    appIcon = appIcons[activity.packageName],
                    nowMillis = nowMillis,
                    isAnimated = isVisible && nowOverride == null,
                    isNightMode = isNightMode,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    locale = locale,
                    onHide = { latestOnHide(activity.key) },
                    onAction = { index -> latestOnAction(activity.key, index) },
                )
            }
        } else {
            MultiActivityVerticalPager(
                activities = activities,
                appIcons = appIcons,
                nowMillis = nowMillis,
                isAnimated = isVisible && nowOverride == null,
                isNightMode = isNightMode,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                locale = locale,
                dismissThresholdPx = dismissThresholdPx,
                containerHeightPx = containerHeightPx,
                onHide = { key -> latestOnHide(key) },
                onAction = { key, index -> latestOnAction(key, index) },
            )
        }
    }
}

@Composable
private fun rememberLiveClockMillis(
    enabled: Boolean,
    nowOverride: Long?,
): Long {
    if (nowOverride != null) return nowOverride

    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(enabled, lifecycleOwner) {
        if (!enabled) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(TIMER_TICK_MILLIS)
            }
        }
    }

    return nowMillis
}

@Composable
private fun SingleActivitySwipeContainer(
    activityKey: String,
    dismissThresholdPx: Float,
    containerHeightPx: Float,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val dragOffsetY = remember(activityKey) { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val contentAlpha = (1f - (dragOffsetY.value / containerHeightPx) * 0.7f).coerceIn(0.35f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(activityKey, dismissThresholdPx) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                        coroutineScope.launch { dragOffsetY.snapTo(next) }
                    },
                    onDragEnd = {
                        if (dragOffsetY.value >= dismissThresholdPx) {
                            latestOnDismiss()
                        } else {
                            coroutineScope.launch {
                                dragOffsetY.animateTo(0f, animationSpec = tween(durationMillis = 200))
                            }
                        }
                    },
                    onDragCancel = {
                        coroutineScope.launch {
                            dragOffsetY.animateTo(0f, animationSpec = tween(durationMillis = 200))
                        }
                    },
                )
            }
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
            .alpha(contentAlpha),
    ) {
        content()
    }
}

@Composable
private fun MultiActivityVerticalPager(
    activities: List<LiveActivity>,
    appIcons: Map<String, ImageBitmap>,
    nowMillis: Long,
    isAnimated: Boolean,
    isNightMode: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    locale: Locale,
    dismissThresholdPx: Float,
    containerHeightPx: Float,
    onHide: (key: String) -> Unit,
    onAction: (key: String, index: Int) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { activities.size })
    val coroutineScope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val latestActivities by rememberUpdatedState(activities)
    val latestOnHide by rememberUpdatedState(onHide)

    val currentKey = activities.getOrNull(pagerState.currentPage)?.key
    LaunchedEffect(currentKey) {
        if (dragOffsetY.value != 0f) {
            dragOffsetY.snapTo(0f)
        }
    }

    val nestedScrollConnection = remember(dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && dragOffsetY.value > 0f && available.y < 0f) {
                    val next = (dragOffsetY.value + available.y).coerceAtLeast(0f)
                    val consumedY = next - dragOffsetY.value
                    coroutineScope.launch { dragOffsetY.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && pagerState.currentPage == 0) {
                    val next = dragOffsetY.value + available.y
                    coroutineScope.launch { dragOffsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetY.value <= 0f) return Velocity.Zero
                if (dragOffsetY.value >= dismissThresholdPx) {
                    val targetKey = latestActivities.getOrNull(pagerState.currentPage)?.key
                    dragOffsetY.snapTo(0f)
                    if (targetKey != null) {
                        latestOnHide(targetKey)
                    }
                } else {
                    dragOffsetY.animateTo(0f, animationSpec = tween(durationMillis = 200))
                }
                return available
            }
        }
    }

    val nextLabel = stringResource(R.string.live_activity_next)
    val previousLabel = stringResource(R.string.live_activity_previous)
    val indicatorDescription = stringResource(
        R.string.live_activity_indicator,
        pagerState.currentPage + 1,
        activities.size,
    )
    val contentAlpha = (1f - (dragOffsetY.value / containerHeightPx) * 0.7f).coerceIn(0.35f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection),
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .alpha(contentAlpha),
            key = { index -> activities[index].key },
        ) { pageIndex ->
            val activity = activities.getOrNull(pageIndex) ?: return@VerticalPager
            val pagingActions = buildList {
                if (pageIndex < activities.lastIndex) {
                    add(
                        CustomAccessibilityAction(nextLabel) {
                            coroutineScope.launch { pagerState.animateScrollToPage(pageIndex + 1) }
                            true
                        },
                    )
                }
                if (pageIndex > 0) {
                    add(
                        CustomAccessibilityAction(previousLabel) {
                            coroutineScope.launch { pagerState.animateScrollToPage(pageIndex - 1) }
                            true
                        },
                    )
                }
            }
            LiveActivityPage(
                activity = activity,
                appIcon = appIcons[activity.packageName],
                nowMillis = nowMillis,
                isAnimated = isAnimated && (pagerState.currentPage == pageIndex || pagerState.targetPage == pageIndex),
                isNightMode = isNightMode,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                locale = locale,
                extraAccessibilityActions = pagingActions,
                onHide = { onHide(activity.key) },
                onAction = { index -> onAction(activity.key, index) },
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp)
                .semantics { contentDescription = indicatorDescription },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            activities.indices.forEach { index ->
                if (index > 0) Spacer(Modifier.height(6.dp))
                val isCurrent = index == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .size(if (isCurrent) 6.dp else 4.dp)
                        .clip(CircleShape)
                        .background(
                            primaryColor.copy(
                                alpha = if (isCurrent) 0.65f else 0.24f,
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun LiveActivityPage(
    activity: LiveActivity,
    appIcon: ImageBitmap?,
    nowMillis: Long,
    isAnimated: Boolean,
    isNightMode: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    locale: Locale,
    onHide: () -> Unit,
    onAction: (Int) -> Unit,
    extraAccessibilityActions: List<CustomAccessibilityAction> = emptyList(),
) {
    val hideLabel = stringResource(R.string.live_activity_hide_action)
    val visibleActions = remember(activity.actions) { activity.actions.take(MAX_VISIBLE_ACTIONS) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .semantics {
                customActions = buildList {
                    add(
                        CustomAccessibilityAction(hideLabel) {
                            onHide()
                            true
                        },
                    )
                    addAll(extraAccessibilityActions)
                }
            }
            .padding(horizontal = 44.dp, vertical = 18.dp),
    ) {
        val compactHeight = maxHeight < 360.dp
        val timerFontSizeSp = (maxHeight.value * (if (visibleActions.isNotEmpty()) 0.22f else 0.27f))
            .coerceIn(52f, 108f)

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Subtle pull-down affordance.
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(secondaryColor.copy(alpha = 0.32f)),
            )

            Spacer(Modifier.height(if (compactHeight) 8.dp else 12.dp))

            // App icon and name header.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                ActivityAppIcon(
                    appIcon = appIcon,
                    appName = activity.appName,
                    isNightMode = isNightMode,
                    secondaryColor = secondaryColor,
                    locale = locale,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = activity.appName,
                    color = secondaryColor,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Main focal content.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val hasHeroMetric = activity.timer != null || activity.progress != null
                activity.title?.let { title ->
                    Text(
                        text = title,
                        color = primaryColor,
                        style = if (hasHeroMetric) {
                            MaterialTheme.typography.headlineSmall
                        } else {
                            MaterialTheme.typography.headlineLarge
                        },
                        textAlign = TextAlign.Center,
                        maxLines = if (hasHeroMetric) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))
                }

                activity.timer?.let { timer ->
                    LiveTimerDisplay(
                        timer = timer,
                        nowMillis = nowMillis,
                        fontSizeSp = timerFontSizeSp,
                        isAnimated = isAnimated,
                        color = primaryColor,
                    )
                    if (activity.progress != null || activity.shortCriticalText != null || activity.text != null) {
                        Spacer(Modifier.height(if (compactHeight) 6.dp else 10.dp))
                    }
                }

                activity.progress?.let { progress ->
                    LiveProgressBar(
                        progress = progress,
                        isNightMode = isNightMode,
                        primaryColor = primaryColor,
                    )
                    if (activity.shortCriticalText != null || activity.text != null) {
                        Spacer(Modifier.height(if (compactHeight) 8.dp else 14.dp))
                    }
                }

                activity.shortCriticalText?.let { criticalText ->
                    Text(
                        text = criticalText,
                        color = primaryColor.copy(alpha = 0.86f),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (activity.text != null) {
                        Spacer(Modifier.height(4.dp))
                    }
                }

                activity.text?.let { body ->
                    Text(
                        text = body,
                        color = secondaryColor,
                        style = if (hasHeroMetric) {
                            MaterialTheme.typography.bodyLarge
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (visibleActions.isNotEmpty()) {
                Spacer(Modifier.height(if (compactHeight) 8.dp else 12.dp))
                LiveActivityActionsRow(
                    actions = visibleActions,
                    isNightMode = isNightMode,
                    primaryColor = primaryColor,
                    onAction = onAction,
                )
            }
        }
    }
}

@Composable
private fun LiveTimerDisplay(
    timer: LiveTimer,
    nowMillis: Long,
    fontSizeSp: Float,
    isAnimated: Boolean,
    color: Color,
) {
    val displayMillis = liveTimerDisplayMillis(timer, nowMillis)
    val formatted = formatLiveTimer(displayMillis)
    val isFinishedCountdown = timer.countDown && displayMillis == 0L

    val blinkAlpha = if (isFinishedCountdown && isAnimated) {
        val transition = rememberInfiniteTransition(label = "countdownZeroBlink")
        val animated by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "countdownZeroAlpha",
        )
        animated
    } else {
        1f
    }

    Text(
        text = formatted,
        color = color.copy(alpha = blinkAlpha),
        style = MaterialTheme.typography.displayLarge.copy(
            fontFamily = Inter,
            fontWeight = FontWeight.Light,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.05f).sp,
            fontFeatureSettings = "tnum",
        ),
        maxLines = 1,
    )
}

@Composable
private fun LiveProgressBar(
    progress: LiveProgress,
    isNightMode: Boolean,
    primaryColor: Color,
) {
    val trackColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.35f) else Surface3,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "liveProgressTrackColor",
    )
    val fraction = progress.fraction
    val barModifier = Modifier
        .fillMaxWidth(0.76f)
        .widthIn(max = 460.dp)
        .height(10.dp)
        .clip(CircleShape)

    if (fraction == null) {
        LinearProgressIndicator(
            modifier = barModifier,
            color = primaryColor,
            trackColor = trackColor,
            strokeCap = StrokeCap.Round,
        )
    } else {
        val animatedFraction by animateFloatAsState(
            targetValue = fraction,
            animationSpec = tween(durationMillis = 300),
            label = "liveProgressFraction",
        )
        val percent = (fraction * 100f).roundToInt()
        val progressDescription = stringResource(R.string.live_activity_progress_description, percent)
        Box(
            modifier = barModifier
                .background(trackColor)
                .semantics { contentDescription = progressDescription },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFraction)
                    .clip(CircleShape)
                    .background(primaryColor),
            )
        }
    }
}

@Composable
private fun LiveActivityActionsRow(
    actions: List<LiveActivityAction>,
    isNightMode: Boolean,
    primaryColor: Color,
    onAction: (Int) -> Unit,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.25f) else Surface2,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "liveActionContainerColor",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.6f) else Outline,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "liveActionBorderColor",
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            OutlinedButton(
                onClick = { onAction(action.index) },
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = containerColor,
                    contentColor = primaryColor,
                ),
                border = BorderStroke(1.dp, borderColor),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ActivityAppIcon(
    appIcon: ImageBitmap?,
    appName: String,
    isNightMode: Boolean,
    secondaryColor: Color,
    locale: Locale,
) {
    val iconDescription = stringResource(R.string.notification_app_icon_description, appName)
    val placeholderBackground by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.30f) else Surface2,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "liveActivityIconPlaceholder",
    )
    val nightFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.30f, 0.59f, 0.11f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0.85f, 0f,
                ),
            ),
        )
    }

    if (appIcon != null) {
        Image(
            bitmap = appIcon,
            contentDescription = iconDescription,
            contentScale = ContentScale.Crop,
            colorFilter = if (isNightMode) nightFilter else null,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(placeholderBackground)
                .semantics { contentDescription = iconDescription },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = appName.firstOrNull()?.uppercase(locale).orEmpty(),
                color = secondaryColor,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}
