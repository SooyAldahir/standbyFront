package dev.standby.presentation.standby

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.UserSettings
import dev.standby.StandbyApp
import dev.standby.platform.calendar.CalendarPermissionStatus
import dev.standby.platform.device.StandbyConditionMonitor
import dev.standby.platform.notifications.NotificationAccessSettingsLauncher
import dev.standby.platform.widgets.StandbyAppWidgetHost
import dev.standby.presentation.theme.StandbyTheme
import dev.standby.presentation.settings.MainActivity
import dev.standby.presentation.standby.music.MusicControlCallbacks
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** Fullscreen, landscape host for the Standby experience. */
class StandbyActivity : ComponentActivity() {

    private val viewModel: StandbyViewModel by viewModels { StandbyViewModel.Factory }
    private val conditionMonitor by lazy { StandbyConditionMonitor(applicationContext) }
    private val widgetHost by lazy { StandbyAppWidgetHost(this) }
    private val openedAutomatically by lazy {
        intent.getBooleanExtra(EXTRA_OPENED_AUTOMATICALLY, false)
    }

    private var latestSettings: UserSettings? = null
    private var latestAutoNightModeActive = false
    private var latestScreenBlanked = false
    private var screenOffExpired by mutableStateOf(false)
    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        (application as StandbyApp).container.calendarPermissionState.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (openedAutomatically) setResult(RESULT_MANUAL_EXIT)
                finish()
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.settings.filterNotNull().collect { settings ->
                        latestSettings = settings
                        applyWindowSettings()
                    }
                }
                launch {
                    viewModel.autoNightModeActive.collect { isAutoNight ->
                        latestAutoNightModeActive = isAutoNight
                        applyWindowSettings()
                    }
                }
                launch {
                    viewModel.screenBlanked.collect { isBlanked ->
                        latestScreenBlanked = isBlanked
                        applyWindowSettings()
                    }
                }
                launch {
                    try {
                        viewModel.shouldListenHostedWidgets.collect { shouldListen ->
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
                if (openedAutomatically) {
                    launch {
                        conditionMonitor.observeUpdates().collect { update ->
                            if (!update.isInitial && !update.condition.isActive) {
                                setResult(RESULT_AUTOMATIC_EXIT)
                                finish()
                            }
                        }
                    }
                }
            }
        }

        setContent {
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
            val activeSettings = settings ?: UserSettings()
            StandbyTheme(
                settings = activeSettings,
                autoNightModeActive = autoNightModeActive,
            ) {
                StandbyHostSurface(
                    screenOffDelay = activeSettings.screenOffDelay,
                    timerEnabled = !screenOffExpired,
                    onUserInteraction = {
                        viewModel.onUserInteraction()
                        if (screenOffExpired) {
                            screenOffExpired = false
                            applyWindowSettings()
                        }
                    },
                    onScreenOff = {
                        screenOffExpired = true
                        applyWindowSettings()
                    },
                ) {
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
                        onRequestCalendarPermission = ::requestCalendarPermission,
                        onOpenNotificationSettings = { NotificationAccessSettingsLauncher.open(this) },
                        onOpenSettings = ::openStandbySettings,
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
                        createHostedWidgetView = widgetHost::createView,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        val container = (application as StandbyApp).container
        container.notificationAccessState.refresh()
        container.calendarPermissionState.refresh(this)
        container.locationPermissionState.refresh(this)
    }

    override fun onStop() {
        widgetHost.stopListening()
        latestScreenBlanked = false
        clearWindowOverrides()
        super.onStop()
    }

    override fun onDestroy() {
        widgetHost.stopListening()
        clearWindowOverrides()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun applyWindowSettings() {
        val settings = latestSettings ?: return
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
            settings.keepScreenOn && !screenOffExpired
        ) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val attributes = window.attributes
        val isNightMode = settings.clockStyle == ClockStyle.Night || latestAutoNightModeActive
        attributes.screenBrightness = when {
            latestScreenBlanked -> BLANKED_SCREEN_BRIGHTNESS
            isNightMode -> NIGHT_SCREEN_BRIGHTNESS
            else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attributes
    }

    private fun clearWindowOverrides() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val attributes = window.attributes
        attributes.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = attributes
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun requestCalendarPermission() {
        val permissionState = (application as StandbyApp).container.calendarPermissionState
        permissionState.refresh(this)
        when (permissionState.status.value) {
            CalendarPermissionStatus.Granted -> Unit
            CalendarPermissionStatus.DeniedPermanently -> openAppDetailsSettings()
            CalendarPermissionStatus.Denied -> {
                permissionState.markRequestLaunched()
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            }
        }
    }

    private fun openStandbySettings() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "Could not open Standby settings", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied opening Standby settings", error)
        }
    }

    private fun openAppDetailsSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData("package:$packageName".toUri()),
            )
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "No app settings screen is available for calendar permission", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied opening app settings for calendar permission", error)
        }
    }

    companion object {
        private const val TAG = "StandbyCalendar"
        const val EXTRA_OPENED_AUTOMATICALLY = "dev.standby.extra.OPENED_AUTOMATICALLY"
        const val RESULT_MANUAL_EXIT = 41
        const val RESULT_AUTOMATIC_EXIT = 42
        private const val NIGHT_SCREEN_BRIGHTNESS = 0.05f
        private const val BLANKED_SCREEN_BRIGHTNESS = 0f
    }
}
