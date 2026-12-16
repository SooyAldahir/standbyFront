package dev.standby

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.standby.data.notifications.LiveActivityRepository
import dev.standby.data.notifications.NotificationRepository
import dev.standby.data.calendar.CalendarRepository
import dev.standby.data.media.MediaRepository
import dev.standby.data.lyrics.LrclibLyricsProvider
import dev.standby.data.lyrics.LyricsRepository
import dev.standby.data.lyrics.NoLyricsProvider
import dev.standby.data.settings.SettingsRepository
import dev.standby.data.weather.OpenMeteoClient
import dev.standby.data.weather.WeatherRepository
import dev.standby.platform.charging.ChargingActivationScheduler
import dev.standby.platform.calendar.CalendarDataSource
import dev.standby.platform.calendar.CalendarPermissionState
import dev.standby.platform.device.AmbientLightMonitor
import dev.standby.platform.device.BatteryMonitor
import dev.standby.platform.device.MotionMonitor
import dev.standby.platform.device.NextAlarmSource
import dev.standby.platform.location.ApproximateLocationSource
import dev.standby.platform.location.LocationPermissionState
import dev.standby.platform.media.MediaSessionSource
import dev.standby.platform.notifications.LiveActivityActionInvoker
import dev.standby.platform.notifications.NotificationAccessState
import dev.standby.platform.notifications.NotificationDisplayInfoCache
import dev.standby.platform.photos.PhotoAccess
import dev.standby.platform.photos.PhotoDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class StandbyApp : Application() {
    lateinit var container: AppContainer
        private set
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        applicationScope.launch {
            container.settingsRepository.settings.collect { settings ->
                container.notificationRepository.setEnabled(settings.showNotifications)
                container.liveActivityRepository.setEnabled(settings.showLiveActivities)
                if (!settings.weatherEnabled) {
                    container.weatherRepository.clearCache()
                }
                container.chargingActivationScheduler.synchronize(
                    autoActivation = settings.autoActivation,
                    consumeCurrentSession = false,
                )
            }
        }
    }
}

/** Manual dependency container (see DECISIONS.md D-002). One instance per process. */
class AppContainer(context: Context) {
    val settingsRepository = SettingsRepository(
        PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile(AppConfig.SETTINGS_FILE)
        }
    )
    val chargingActivationScheduler = ChargingActivationScheduler(context)
    val notificationRepository = NotificationRepository()
    val liveActivityRepository = LiveActivityRepository()
    val liveActivityActionInvoker = LiveActivityActionInvoker()
    val notificationAccessState = NotificationAccessState(context)
    val notificationDisplayInfoCache = NotificationDisplayInfoCache(context)
    val mediaSessionSource = MediaSessionSource(context)
    val mediaRepository = MediaRepository(context, mediaSessionSource, notificationAccessState)
    val noLyricsProvider = NoLyricsProvider()
    val lrclibLyricsProvider = LrclibLyricsProvider(BuildConfig.VERSION_NAME)
    val lyricsRepository = LyricsRepository(noLyricsProvider, lrclibLyricsProvider)
    val calendarPermissionState = CalendarPermissionState(context)
    val calendarDataSource = CalendarDataSource(context)
    val calendarRepository = CalendarRepository(calendarDataSource, calendarPermissionState)
    val ambientLightMonitor = AmbientLightMonitor(context)
    val motionMonitor = MotionMonitor(context)
    val nextAlarmSource = NextAlarmSource(context)
    val batteryMonitor = BatteryMonitor(context)
    val locationPermissionState = LocationPermissionState(context)
    val approximateLocationSource = ApproximateLocationSource(context)
    val openMeteoClient = OpenMeteoClient(BuildConfig.VERSION_NAME)
    val weatherRepository = WeatherRepository(openMeteoClient, approximateLocationSource)
    val photoAccess = PhotoAccess(context)
    val photoDecoder = PhotoDecoder(context)
    val appWidgetManager: AppWidgetManager? = AppWidgetManager.getInstance(context)
}
