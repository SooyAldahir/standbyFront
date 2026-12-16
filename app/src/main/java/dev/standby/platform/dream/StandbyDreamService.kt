package dev.standby.platform.dream

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.res.Configuration
import android.content.ActivityNotFoundException
import android.content.Intent
import android.service.dreams.DreamService
import android.util.Log
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.StandbyApp
import dev.standby.domain.DeviceOrientation
import dev.standby.domain.StandbyCondition
import dev.standby.domain.StandbyConditionUpdate
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.UserSettings
import dev.standby.platform.device.StandbyConditionMonitor
import dev.standby.platform.widgets.StandbyAppWidgetHost
import dev.standby.presentation.standby.DarkScreenBlankOverlay
import dev.standby.presentation.standby.StandbyHostSurface
import dev.standby.presentation.standby.StandbyScreen
import dev.standby.presentation.standby.StandbyViewModel
import dev.standby.presentation.standby.rotatedLandscape
import dev.standby.presentation.standby.clock.ClockView
import dev.standby.presentation.theme.StandbyTheme
import dev.standby.presentation.settings.MainActivity
import dev.standby.presentation.standby.music.MusicControlCallbacks
import dev.standby.platform.notifications.NotificationAccessSettingsLauncher
import kotlinx.coroutines.launch

class StandbyDreamService : DreamService() {
    private lateinit var composeHost: DreamComposeHost
    private lateinit var standbyViewModel: StandbyViewModel
    private lateinit var widgetHost: StandbyAppWidgetHost

    private val conditionMonitor by lazy { StandbyConditionMonitor(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        composeHost = DreamComposeHost(application)
        composeHost.onCreate()
        standbyViewModel = composeHost.getStandbyViewModel()
        widgetHost = StandbyAppWidgetHost(this)
        composeHost.lifecycleScope.launch {
            composeHost.repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    standbyViewModel.shouldListenHostedWidgets.collect { shouldListen ->
                        if (shouldListen) {
                            widgetHost.startListening()
                        } else {
                            widgetHost.stopListening()
                        }
                    }
                } finally {
                    widgetHost.stopListening()
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = true

        val composeView = ComposeView(this)
        composeHost.installOn(composeView)
        composeView.setContent {
            DreamContent(
                viewModel = standbyViewModel,
                conditionMonitor = conditionMonitor,
                onScreenPolicyChanged = { nightStyle, keepScreenOn, screenBlanked ->
                    isScreenBright = !screenBlanked && !nightStyle && keepScreenOn
                },
                onScreenOff = { finish() },
                onRequestCalendarPermission = ::openMainActivityForCalendarPermission,
                onOpenNotificationSettings = { NotificationAccessSettingsLauncher.open(this) },
                onOpenSettings = ::openMainActivitySettings,
                createHostedWidgetView = widgetHost::createView,
            )
        }
        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        val container = (application as StandbyApp).container
        container.notificationAccessState.refresh()
        container.calendarPermissionState.refreshGrantedState()
        container.locationPermissionState.refreshGrantedState()
        composeHost.onDreamingStarted()
    }

    override fun onDreamingStopped() {
        widgetHost.stopListening()
        composeHost.onDreamingStopped()
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        widgetHost.stopListening()
        composeHost.onDestroy()
        super.onDestroy()
    }

    private fun openMainActivitySettings() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "Could not open Standby settings from the dream", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied opening Standby settings from the dream", error)
        }
    }

    private fun openMainActivityForCalendarPermission() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(MainActivity.EXTRA_REQUEST_CALENDAR_PERMISSION, true),
            )
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "Could not open settings to request calendar access", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied opening settings from the dream", error)
        }
    }

    private companion object {
        const val TAG = "StandbyCalendar"
    }
}

@Composable
private fun DreamContent(
    viewModel: StandbyViewModel,
    conditionMonitor: StandbyConditionMonitor,
    onScreenPolicyChanged: (nightStyle: Boolean, keepScreenOn: Boolean, screenBlanked: Boolean) -> Unit,
    onScreenOff: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    createHostedWidgetView: (Context, Int) -> AppWidgetHostView?,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val autoNightModeActive by viewModel.autoNightModeActive.collectAsStateWithLifecycle()
    val screenBlanked by viewModel.screenBlanked.collectAsStateWithLifecycle()
    val nextAlarm by viewModel.nextAlarm.collectAsStateWithLifecycle()
    val batteryStatus by viewModel.batteryStatus.collectAsStateWithLifecycle()
    val weatherUiState by viewModel.weatherUiState.collectAsStateWithLifecycle()
    val musicUiState by viewModel.musicUiState.collectAsStateWithLifecycle()
    val calendarUiState by viewModel.calendarUiState.collectAsStateWithLifecycle()
    val notificationsUiState by viewModel.notificationsUiState.collectAsStateWithLifecycle()
    val liveActivities by viewModel.liveActivities.collectAsStateWithLifecycle()
    val liveActivityIcons by viewModel.liveActivityIcons.collectAsStateWithLifecycle()
    val conditionUpdates = remember(conditionMonitor) { conditionMonitor.observeUpdates() }
    val update by conditionUpdates.collectAsStateWithLifecycle(
        initialValue = StandbyConditionUpdate(StandbyCondition.Inactive, isInitial = true),
    )
    val activeSettings = settings ?: UserSettings()
    val isNightMode = activeSettings.clockStyle == ClockStyle.Night || autoNightModeActive
    val configuration = LocalConfiguration.current
    val isPortraitWindow = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val isLandscapeWindow = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val showFullExperience = settings?.autoActivation == true && update.condition.isActive &&
        (isPortraitWindow || isLandscapeWindow)

    StandbyTheme(
        settings = activeSettings,
        autoNightModeActive = autoNightModeActive,
    ) {
        SideEffect {
            onScreenPolicyChanged(
                isNightMode,
                activeSettings.keepScreenOn,
                screenBlanked,
            )
        }

        StandbyHostSurface(
            screenOffDelay = activeSettings.screenOffDelay,
            onUserInteraction = viewModel::onUserInteraction,
            onScreenOff = onScreenOff,
        ) {
            Crossfade(
                targetState = showFullExperience,
                animationSpec = tween(durationMillis = 400),
                label = "dreamContent",
            ) { showExperience ->
                if (showExperience) {
                    val screenContent: @Composable () -> Unit = {
                        StandbyScreen(
                            settings = settings,
                            musicUiState = musicUiState,
                            calendarUiState = calendarUiState,
                            notificationsUiState = notificationsUiState,
                            nextAlarm = nextAlarm,
                            batteryStatus = batteryStatus,
                            weatherUiState = weatherUiState,
                            musicCallbacks = MusicControlCallbacks(
                                onPrevious = viewModel::skipToPrevious,
                                onPlayPause = viewModel::playPause,
                                onNext = viewModel::skipToNext,
                                onToggleLyrics = viewModel::toggleLyricsMode,
                            ),
                            onMusicPageVisibilityChanged = viewModel::setMusicPageVisible,
                            onCalendarPageVisibilityChanged = viewModel::setCalendarPageVisible,
                            onWidgetsVisibilityChanged = viewModel::setWidgetsVisibility,
                            onRequestCalendarPermission = onRequestCalendarPermission,
                            onOpenNotificationSettings = onOpenNotificationSettings,
                            onOpenSettings = onOpenSettings,
                            onHideNotification = viewModel::hideNotification,
                            onClockStyleSelected = viewModel::setClockStyle,
                            onThemeSelected = viewModel::setTheme,
                            onDecodePhoto = viewModel::decodePhoto,
                            liveActivities = liveActivities,
                            liveActivityIcons = liveActivityIcons,
                            onHideLiveActivity = viewModel::hideLiveActivity,
                            onLiveActivityAction = viewModel::invokeLiveActivityAction,
                            screenBlanked = screenBlanked,
                            onUserInteraction = viewModel::onUserInteraction,
                            createHostedWidgetView = createHostedWidgetView,
                        )
                    }
                    if (isPortraitWindow) {
                        val rotation = when (update.condition.landscapeSide) {
                            DeviceOrientation.LandscapeLeft -> -90
                            DeviceOrientation.LandscapeRight,
                            DeviceOrientation.Portrait,
                            DeviceOrientation.Flat,
                            DeviceOrientation.Unknown,
                            null -> 90
                        }
                        Box(Modifier.fillMaxSize().rotatedLandscape(rotation)) {
                            screenContent()
                        }
                    } else {
                        screenContent()
                    }
                } else {
                    Box(Modifier.fillMaxSize()) {
                        ClockView(
                            settings = activeSettings,
                            isVisible = !screenBlanked,
                            nextAlarm = nextAlarm,
                        )
                        DarkScreenBlankOverlay(
                            screenBlanked = screenBlanked,
                            onUserInteraction = viewModel::onUserInteraction,
                        )
                    }
                }
            }
        }
    }
}
