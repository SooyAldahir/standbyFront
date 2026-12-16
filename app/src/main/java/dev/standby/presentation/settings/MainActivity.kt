package dev.standby.presentation.settings

import android.Manifest
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.standby.domain.AutomaticActivationDecider
import dev.standby.domain.AutomaticActivationState
import dev.standby.domain.WidgetStackSide
import dev.standby.domain.canAddHostedWidget
import dev.standby.StandbyApp
import dev.standby.platform.device.StandbyConditionMonitor
import dev.standby.platform.dream.StandbyDreamService
import dev.standby.platform.calendar.CalendarPermissionStatus
import dev.standby.platform.location.LocationPermissionStatus
import dev.standby.platform.notifications.NotificationAccessSettingsLauncher
import dev.standby.platform.widgets.InstalledWidgetProvider
import dev.standby.platform.widgets.StandbyAppWidgetHost
import dev.standby.presentation.standby.StandbyActivity
import dev.standby.presentation.theme.StandbyTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: SettingsViewModel by viewModels { SettingsViewModel.Factory }
    private val conditionMonitor by lazy { StandbyConditionMonitor(applicationContext) }
    private val widgetHost by lazy { StandbyAppWidgetHost(applicationContext) }
    private var activationState = AutomaticActivationState()
    private var pendingBindWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingBindSide: WidgetStackSide? = null
    private var pendingConfigureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingConfigureSide: WidgetStackSide? = null
    private var screenSaverStatus by mutableStateOf(ScreenSaverStatus.Unknown)
    private var notificationsAllowed by mutableStateOf(false)
    private var notificationListenerAccessGranted by mutableStateOf(false)
    private var fullScreenIntentAllowed by mutableStateOf(true)
    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        (application as StandbyApp).container.calendarPermissionState.refresh(this)
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        (application as StandbyApp).container.locationPermissionState.refresh(this)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        getSharedPreferences(PERMISSION_PREFS, MODE_PRIVATE).edit {
            putBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, true)
        }
        if (!granted) Log.i(TAG, "Notification permission was not granted")
        refreshNotificationAccess()
        synchronizeChargingActivationFromUi()
    }

    private val standbyLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == StandbyActivity.RESULT_MANUAL_EXIT) {
            activationState = AutomaticActivationDecider.manualExit(activationState)
        } else if (result.resultCode == StandbyActivity.RESULT_AUTOMATIC_EXIT) {
            activationState = AutomaticActivationDecider.automaticExit(activationState)
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val widgetId = pendingBindWidgetId
        val side = pendingBindSide
        pendingBindWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingBindSide = null
        if (widgetId <= 0) return@registerForActivityResult
        if (result.resultCode == RESULT_OK && side != null) {
            val info = widgetHost.getProviderInfo(widgetId)
            if (info == null) {
                widgetHost.deleteId(widgetId)
            } else {
                configureOrCommitHostedWidget(widgetId, side, info)
            }
        } else {
            widgetHost.deleteId(widgetId)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            pendingBindWidgetId = savedInstanceState.getInt(
                STATE_PENDING_BIND_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            pendingBindSide = savedInstanceState.getString(STATE_PENDING_BIND_SIDE)
                ?.let { name -> WidgetStackSide.entries.firstOrNull { it.name == name } }
            pendingConfigureWidgetId = savedInstanceState.getInt(
                STATE_PENDING_CONFIGURE_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            pendingConfigureSide = savedInstanceState.getString(STATE_PENDING_CONFIGURE_SIDE)
                ?.let { name -> WidgetStackSide.entries.firstOrNull { it.name == name } }
        }
        enableEdgeToEdge()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.settings
                        .filterNotNull()
                        .map { settings -> settings.autoActivation }
                        .distinctUntilChanged()
                        .collect { autoActivation -> synchronizeChargingActivationFromUi(autoActivation) }
                }
                combine(
                    viewModel.settings.filterNotNull(),
                    conditionMonitor.observeUpdates(),
                ) { settings, update -> settings.autoActivation to update }
                    .collect { (autoActivation, update) ->
                        val decision = AutomaticActivationDecider.update(
                            state = activationState,
                            autoActivation = autoActivation,
                            conditionUpdate = update,
                        )
                        activationState = decision.state
                        if (decision.shouldOpen) {
                            standbyLauncher.launch(
                                Intent(this@MainActivity, StandbyActivity::class.java)
                                    .putExtra(StandbyActivity.EXTRA_OPENED_AUTOMATICALLY, true),
                            )
                        }
                    }
            }
        }

        setContent {
            StandbyTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val citySearchState by viewModel.citySearchState.collectAsStateWithLifecycle()
                val hostedWidgetSummaries by viewModel.hostedWidgetSummaries.collectAsStateWithLifecycle()
                val installedWidgetsState by viewModel.installedWidgetsState.collectAsStateWithLifecycle()
                val container = (application as StandbyApp).container
                val calendarPermissionStatus by container.calendarPermissionState.status.collectAsStateWithLifecycle()
                val locationPermissionStatus by container.locationPermissionState.status.collectAsStateWithLifecycle()
                val lightSensorAvailable = remember(container) {
                    container.ambientLightMonitor.isSensorAvailable()
                }
                val photoPickMaxItems = remember(container) {
                    container.photoAccess.pickMaxItems()
                }
                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(photoPickMaxItems),
                ) { uris ->
                    viewModel.onPhotosPicked(uris)
                }
                val actions = remember(viewModel, photoPickerLauncher) {
                    SettingsActions(
                        onStartStandby = {
                            startActivity(Intent(this, StandbyActivity::class.java))
                        },
                        onAutoActivation = { enabled ->
                            viewModel.setAutoActivation(enabled)
                            synchronizeChargingActivationFromUi(enabled)
                            if (enabled) requestNotificationAccess()
                        },
                        onAutoNightMode = viewModel::setAutoNightMode,
                        onDarkScreenOff = viewModel::setDarkScreenOff,
                        onNotificationsPermission = ::requestNotificationAccess,
                        onOpenNotificationListenerSettings = { NotificationAccessSettingsLauncher.open(this) },
                        onFullScreenIntentPermission = ::openFullScreenIntentSettings,
                        onKeepScreenOn = viewModel::setKeepScreenOn,
                        onScreenOffDelay = viewModel::setScreenOffDelay,
                        onConfigureScreenSaver = ::openScreenSaverSettings,
                        onTimeFormat = viewModel::setTimeFormat,
                        onClockStyle = viewModel::setClockStyle,
                        onTheme = viewModel::setTheme,
                        onShowDate = viewModel::setShowDate,
                        onShowWeekday = viewModel::setShowWeekday,
                        onShowNextAlarm = viewModel::setShowNextAlarm,
                        onShowWidgets = viewModel::setShowWidgets,
                        onWidgetAutoRotate = viewModel::setWidgetAutoRotate,
                        onWidgetAnalogShowSeconds = viewModel::setWidgetAnalogShowSeconds,
                        onToggleLeftWidget = viewModel::toggleLeftWidget,
                        onMoveLeftWidgetUp = viewModel::moveLeftWidgetUp,
                        onMoveLeftWidgetDown = viewModel::moveLeftWidgetDown,
                        onToggleRightWidget = viewModel::toggleRightWidget,
                        onMoveRightWidgetUp = viewModel::moveRightWidgetUp,
                        onMoveRightWidgetDown = viewModel::moveRightWidgetDown,
                        onLoadInstalledWidgetProviders = viewModel::loadInstalledWidgetProviders,
                        onPickHostedWidget = ::startAddHostedWidget,
                        onMoveHostedWidgetUp = { side, id -> viewModel.moveHostedWidget(side, id, up = true) },
                        onMoveHostedWidgetDown = { side, id -> viewModel.moveHostedWidget(side, id, up = false) },
                        onRemoveHostedWidget = viewModel::removeHostedWidget,
                        onWeatherEnabled = viewModel::setWeatherEnabled,
                        onWeatherUnit = viewModel::setWeatherUnit,
                        onWeatherUseApproximateLocation = { enabled ->
                            viewModel.setWeatherUseApproximateLocation(enabled)
                            if (enabled) requestLocationPermission()
                        },
                        onOpenLocationPermission = ::requestLocationPermission,
                        onSearchWeatherCity = viewModel::searchAndSaveWeatherCity,
                        onClearWeatherCity = viewModel::clearWeatherCity,
                        onResetCitySearchState = viewModel::resetCitySearchState,
                        onShowPhotos = viewModel::setShowPhotos,
                        onPickPhotos = {
                            try {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            } catch (error: ActivityNotFoundException) {
                                Log.e(TAG, "No photo picker is available on this device", error)
                            }
                        },
                        onClearPhotos = viewModel::clearPhotos,
                        onShowCalendar = { enabled ->
                            viewModel.setShowCalendar(enabled)
                            if (enabled) requestCalendarPermission()
                        },
                        onOpenCalendarPermission = ::requestCalendarPermission,
                        onShowMusic = viewModel::setShowMusic,
                        onLyricsEnabled = viewModel::setLyricsEnabled,
                        onShowNotifications = viewModel::setShowNotifications,
                        onShowLiveActivities = viewModel::setShowLiveActivities,
                        onReset = viewModel::reset,
                    )
                }
                SettingsScreen(
                    settings = settings,
                    actions = actions,
                    screenSaverStatus = screenSaverStatus,
                    notificationsAllowed = notificationsAllowed,
                    notificationListenerAccessGranted = notificationListenerAccessGranted,
                    fullScreenIntentAllowed = fullScreenIntentAllowed,
                    calendarPermissionStatus = calendarPermissionStatus,
                    locationPermissionStatus = locationPermissionStatus,
                    citySearchState = citySearchState,
                    lightSensorAvailable = lightSensorAvailable,
                    hostedWidgetSummaries = hostedWidgetSummaries,
                    installedWidgetsState = installedWidgetsState,
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PENDING_BIND_ID, pendingBindWidgetId)
        outState.putString(STATE_PENDING_BIND_SIDE, pendingBindSide?.name)
        outState.putInt(STATE_PENDING_CONFIGURE_ID, pendingConfigureWidgetId)
        outState.putString(STATE_PENDING_CONFIGURE_SIDE, pendingConfigureSide?.name)
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val widgetId = pendingConfigureWidgetId
            val side = pendingConfigureSide
            pendingConfigureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
            pendingConfigureSide = null
            if (widgetId > 0) {
                if (resultCode == RESULT_OK && side != null) {
                    viewModel.addHostedWidget(side, widgetId)
                } else {
                    widgetHost.deleteId(widgetId)
                }
            }
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onPostResume() {
        super.onPostResume()
        if (intent.getBooleanExtra(EXTRA_REQUEST_CALENDAR_PERMISSION, false)) {
            intent.removeExtra(EXTRA_REQUEST_CALENDAR_PERMISSION)
            requestCalendarPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        screenSaverStatus = readScreenSaverStatus()
        refreshNotificationAccess()
        val container = (application as StandbyApp).container
        container.calendarPermissionState.refresh(this)
        container.locationPermissionState.refresh(this)
        if (pendingBindWidgetId <= 0 && pendingConfigureWidgetId <= 0) {
            viewModel.pruneHostedWidgets()
        }
        synchronizeChargingActivationFromUi()
    }

    override fun onDestroy() {
        if (isFinishing) {
            clearPendingHostedWidgets(deleteAllocated = true)
        }
        super.onDestroy()
    }

    private fun startAddHostedWidget(side: WidgetStackSide, provider: InstalledWidgetProvider) {
        val current = viewModel.settings.value
        if (current != null && !canAddHostedWidget(current.leftHostedWidgets, current.rightHostedWidgets)) {
            return
        }
        clearPendingHostedWidgets(deleteAllocated = true)
        val appWidgetId = widgetHost.allocateId()
        if (appWidgetId <= 0) return

        if (widgetHost.bindIfAllowed(appWidgetId, provider.providerInfo)) {
            configureOrCommitHostedWidget(appWidgetId, side, provider.providerInfo)
            return
        }

        pendingBindWidgetId = appWidgetId
        pendingBindSide = side
        val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.providerInfo.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.providerInfo.profile)
        }
        try {
            bindWidgetLauncher.launch(bindIntent)
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "No system dialog available to bind app widget", error)
            clearPendingHostedWidgets(deleteAllocated = true)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied launching app widget bind dialog", error)
            clearPendingHostedWidgets(deleteAllocated = true)
        } catch (error: RuntimeException) {
            Log.e(TAG, "Could not launch app widget bind dialog", error)
            clearPendingHostedWidgets(deleteAllocated = true)
        }
    }

    private fun configureOrCommitHostedWidget(
        appWidgetId: Int,
        side: WidgetStackSide,
        info: AppWidgetProviderInfo,
    ) {
        if (info.configure != null) {
            pendingConfigureWidgetId = appWidgetId
            pendingConfigureSide = side
            val launched = widgetHost.startConfigureActivity(this, appWidgetId, REQUEST_CONFIGURE_WIDGET)
            if (!launched) {
                pendingConfigureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
                pendingConfigureSide = null
                widgetHost.deleteId(appWidgetId)
            }
        } else {
            viewModel.addHostedWidget(side, appWidgetId)
        }
    }

    private fun clearPendingHostedWidgets(deleteAllocated: Boolean) {
        if (deleteAllocated) {
            if (pendingBindWidgetId > 0) widgetHost.deleteId(pendingBindWidgetId)
            if (pendingConfigureWidgetId > 0) widgetHost.deleteId(pendingConfigureWidgetId)
        }
        pendingBindWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingBindSide = null
        pendingConfigureWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingConfigureSide = null
    }

    private fun readScreenSaverStatus(): ScreenSaverStatus {
        val configuredComponents = try {
            Settings.Secure.getString(contentResolver, SCREEN_SAVER_COMPONENTS_KEY)
        } catch (error: SecurityException) {
            Log.e(TAG, "Could not read selected screen saver", error)
            return ScreenSaverStatus.Unknown
        } ?: return ScreenSaverStatus.Unknown
        if (configuredComponents.isBlank()) return ScreenSaverStatus.Unknown

        val standbyComponent = ComponentName(this, StandbyDreamService::class.java)
        val isStandbySelected = configuredComponents
            .split(':')
            .mapNotNull { componentName -> ComponentName.unflattenFromString(componentName) }
            .any { it == standbyComponent }
        return if (isStandbySelected) ScreenSaverStatus.StandbySelected else ScreenSaverStatus.OtherSelected
    }

    private fun openScreenSaverSettings() {
        try {
            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Dream settings are unavailable; opening display settings", error)
            try {
                startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            } catch (fallbackError: ActivityNotFoundException) {
                Log.e(TAG, "No system screen is available to configure the screen saver", fallbackError)
            }
        }
    }

    private fun refreshNotificationAccess() {
        val notificationAccessState = (application as StandbyApp).container.notificationAccessState
        notificationAccessState.refresh()
        notificationListenerAccessGranted = notificationAccessState.granted.value

        notificationsAllowed = try {
            NotificationManagerCompat.from(this).areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED)
        } catch (error: SecurityException) {
            Log.e(TAG, "Could not check notification permission", error)
            false
        }

        fullScreenIntentAllowed = if (Build.VERSION.SDK_INT < 34) {
            true
        } else {
            try {
                getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            } catch (error: SecurityException) {
                Log.e(TAG, "Could not check full-screen intent access", error)
                false
            }
        }
    }

    private fun synchronizeChargingActivationFromUi() {
        synchronizeChargingActivationFromUi(viewModel.settings.value?.autoActivation)
    }

    private fun synchronizeChargingActivationFromUi(autoActivation: Boolean?) {
        if (autoActivation == null) return
        (application as StandbyApp).container.chargingActivationScheduler.synchronize(
            autoActivation = autoActivation,
            consumeCurrentSession = true,
        )
    }

    private fun requestNotificationAccess() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            val requestedBefore = getSharedPreferences(PERMISSION_PREFS, MODE_PRIVATE)
                .getBoolean(KEY_NOTIFICATION_PERMISSION_REQUESTED, false)
            if (requestedBefore && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                openAppNotificationSettings()
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            return
        }

        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            openAppNotificationSettings()
        }
    }

    private fun requestCalendarPermission() {
        val permissionState = (application as StandbyApp).container.calendarPermissionState
        permissionState.refresh(this)
        when (permissionState.status.value) {
            CalendarPermissionStatus.Granted -> Unit
            CalendarPermissionStatus.DeniedPermanently -> openCalendarAppSettings()
            CalendarPermissionStatus.Denied -> {
                permissionState.markRequestLaunched()
                calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
            }
        }
    }

    private fun requestLocationPermission() {
        val permissionState = (application as StandbyApp).container.locationPermissionState
        permissionState.refresh(this)
        when (permissionState.status.value) {
            LocationPermissionStatus.Granted -> Unit
            LocationPermissionStatus.DeniedPermanently -> openAppDetailsSettings()
            LocationPermissionStatus.Denied -> {
                permissionState.markRequestLaunched()
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
    }

    private fun openCalendarAppSettings() {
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

    private fun openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT < 34) return
        try {
            startActivity(
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                    .setData("package:$packageName".toUri()),
            )
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Full-screen intent settings are unavailable; opening app notification settings", error)
            openAppNotificationSettings()
        } catch (error: SecurityException) {
            Log.w(TAG, "Could not open full-screen intent settings; opening app notification settings", error)
            openAppNotificationSettings()
        }
    }

    private fun openAppNotificationSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "App notification settings are unavailable; opening app details", error)
            openAppDetailsSettings()
        } catch (error: SecurityException) {
            Log.w(TAG, "Could not open app notification settings; opening app details", error)
            openAppDetailsSettings()
        }
    }

    private fun openAppDetailsSettings() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "No settings screen is available for notification access", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied opening app settings", error)
        }
    }

    companion object {
        private const val TAG = "StandbyActivation"
        private const val SCREEN_SAVER_COMPONENTS_KEY = "screensaver_components"
        private const val PERMISSION_PREFS = "permission_requests"
        private const val KEY_NOTIFICATION_PERMISSION_REQUESTED = "notification_permission_requested"
        const val EXTRA_REQUEST_CALENDAR_PERMISSION = "dev.standby.extra.REQUEST_CALENDAR_PERMISSION"
        private const val REQUEST_CONFIGURE_WIDGET = 7602
        private const val STATE_PENDING_BIND_ID = "pending_bind_widget_id"
        private const val STATE_PENDING_BIND_SIDE = "pending_bind_widget_side"
        private const val STATE_PENDING_CONFIGURE_ID = "pending_configure_widget_id"
        private const val STATE_PENDING_CONFIGURE_SIDE = "pending_configure_widget_side"
    }
}
