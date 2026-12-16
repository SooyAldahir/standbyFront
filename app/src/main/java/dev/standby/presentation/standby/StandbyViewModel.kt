package dev.standby.presentation.standby

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.standby.StandbyApp
import dev.standby.data.calendar.CalendarRepository
import dev.standby.data.lyrics.LyricsLookupState
import dev.standby.data.lyrics.LyricsRepository
import dev.standby.data.media.MediaRepository
import dev.standby.data.media.MediaRepositoryState
import dev.standby.data.notifications.LiveActivityRepository
import dev.standby.data.notifications.NotificationRepository
import dev.standby.data.settings.SettingsRepository
import dev.standby.data.weather.WeatherRepository
import dev.standby.data.weather.WeatherRepositoryState
import dev.standby.data.weather.WeatherRequest
import dev.standby.domain.AmbientLightReading
import dev.standby.domain.NightModeEvaluator
import dev.standby.domain.model.BatteryStatus
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.LiveActivity
import dev.standby.domain.model.LyricsTrack
import dev.standby.domain.model.MediaInfo
import dev.standby.domain.model.NextAlarm
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.WidgetType
import dev.standby.platform.calendar.CalendarPermissionState
import dev.standby.platform.device.AmbientLightMonitor
import dev.standby.platform.device.BatteryMonitor
import dev.standby.platform.device.MotionMonitor
import dev.standby.platform.device.NextAlarmSource
import dev.standby.platform.location.LocationPermissionState
import dev.standby.platform.location.LocationPermissionStatus
import dev.standby.platform.notifications.LiveActivityActionInvoker
import dev.standby.platform.notifications.NotificationAccessState
import dev.standby.platform.notifications.NotificationDisplayInfoCache
import dev.standby.platform.photos.PhotoDecoder
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.music.BlurredArtworkCache
import dev.standby.presentation.standby.music.MusicAvailability
import dev.standby.presentation.standby.music.MusicLyricsState
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.notifications.NotificationUiItem
import dev.standby.presentation.standby.notifications.NotificationsUiState
import dev.standby.presentation.standby.widgets.WeatherUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

class StandbyViewModel(
    private val repository: SettingsRepository,
    private val notificationRepository: NotificationRepository,
    private val liveActivityRepository: LiveActivityRepository,
    private val liveActivityActionInvoker: LiveActivityActionInvoker,
    private val notificationAccessState: NotificationAccessState,
    private val notificationDisplayInfoCache: NotificationDisplayInfoCache,
    private val mediaRepository: MediaRepository,
    private val lyricsRepository: LyricsRepository,
    private val calendarRepository: CalendarRepository,
    private val calendarPermissionState: CalendarPermissionState,
    private val ambientLightMonitor: AmbientLightMonitor,
    private val motionMonitor: MotionMonitor,
    private val nextAlarmSource: NextAlarmSource,
    private val batteryMonitor: BatteryMonitor,
    private val locationPermissionState: LocationPermissionState,
    private val weatherRepository: WeatherRepository,
    private val photoDecoder: PhotoDecoder,
    private val nightModeEvaluator: NightModeEvaluator = NightModeEvaluator(),
) : ViewModel() {

    private val blurredArtworkCache = BlurredArtworkCache()
    private val musicPageVisible = MutableStateFlow(false)
    private val calendarPageVisible = MutableStateFlow(false)
    private val widgetsPageVisible = MutableStateFlow(false)
    private val visibleWidgetTypes = MutableStateFlow<Set<WidgetType>>(emptySet())
    private val lyricsModePreferred = MutableStateFlow(false)
    private val userInteractions = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val settings: StateFlow<UserSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ambientLight: Flow<AmbientLightReading> = settings
        .filterNotNull()
        .map { current ->
            (current.autoNightMode && current.clockStyle != ClockStyle.Night) || current.darkScreenOff
        }
        .distinctUntilChanged()
        .flatMapLatest { shouldMonitor ->
            if (shouldMonitor) {
                ambientLightMonitor.observeLight()
            } else {
                flowOf(AmbientLightReading.Unavailable)
            }
        }
        .shareIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L, replayExpirationMillis = 0L),
            replay = 1,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val autoNightModeActive: StateFlow<Boolean> = settings
        .filterNotNull()
        .map { current -> current.autoNightMode && current.clockStyle != ClockStyle.Night }
        .distinctUntilChanged()
        .flatMapLatest { shouldMonitor ->
            if (shouldMonitor) {
                nightModeEvaluator.evaluate(ambientLight)
            } else {
                flowOf(false)
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
            initialValue = false,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val nextAlarm: StateFlow<NextAlarm?> = combine(
        settings.filterNotNull(),
        visibleWidgetTypes,
    ) { current, activeWidgets ->
        current.showNextAlarm || WidgetType.NextAlarm in activeWidgets
    }
        .distinctUntilChanged()
        .flatMapLatest { enabled ->
            if (enabled) nextAlarmSource.observeNextAlarm() else flowOf(null)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
            initialValue = null,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val batteryStatus: StateFlow<BatteryStatus?> = visibleWidgetTypes
        .map { activeWidgets -> WidgetType.Battery in activeWidgets }
        .distinctUntilChanged()
        .flatMapLatest { observe ->
            if (observe) batteryMonitor.observeBattery() else flowOf(null)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
            initialValue = null,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val weatherRepositoryState: StateFlow<WeatherRepositoryState> = combine(
        settings.filterNotNull(),
        widgetsPageVisible,
        locationPermissionState.status,
    ) { current, isWidgetsVisible, locationPermission ->
        val hasWeatherWidget = current.showWidgets &&
            (WidgetType.Weather in current.leftWidgetStack || WidgetType.Weather in current.rightWidgetStack)
        WeatherObservationKey(
            shouldObserve = isWidgetsVisible && hasWeatherWidget,
            enabled = current.weatherEnabled,
            useApproximateLocation = current.weatherUseApproximateLocation,
            locationPermissionGranted = locationPermission == LocationPermissionStatus.Granted,
            savedLocation = current.weatherLocation,
        )
    }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            when {
                !key.enabled -> flowOf(WeatherRepositoryState.Disabled)
                !key.shouldObserve -> flowOf(WeatherRepositoryState.Loading())
                else -> weatherRepository.observeWeather(
                    WeatherRequest(
                        enabled = true,
                        useApproximateLocation = key.useApproximateLocation,
                        savedLocation = key.savedLocation,
                    ),
                )
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
            initialValue = WeatherRepositoryState.Disabled,
        )

    val weatherUiState: StateFlow<WeatherUiState> = combine(
        settings.filterNotNull().map { it.weatherUnit }.distinctUntilChanged(),
        weatherRepositoryState,
    ) { unit, state ->
        toWeatherUiState(state, unit)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
        initialValue = WeatherUiState.Disabled,
    )

    val shouldListenHostedWidgets: StateFlow<Boolean> = combine(
        settings.filterNotNull(),
        widgetsPageVisible,
    ) { current, isWidgetsVisible ->
        isWidgetsVisible && current.showWidgets &&
            (current.leftHostedWidgets.isNotEmpty() || current.rightHostedWidgets.isNotEmpty())
    }
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
            initialValue = false,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val mediaState: StateFlow<MediaRepositoryState> = settings
        .filterNotNull()
        .flatMapLatest { currentSettings ->
            if (currentSettings.showMusic) {
                mediaRepository.media
            } else {
                flowOf(MediaRepositoryState.NoSession)
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            MediaRepositoryState.NoSession,
        )

    private val renderedMediaState = mediaState
        .map { state ->
            when (state) {
                is MediaRepositoryState.Session -> {
                    val blurred = state.artwork?.let { bitmap ->
                        blurredArtworkCache.getOrCreate(state.mediaInfo, bitmap)
                    }
                    RenderedMediaSnapshot(
                        uiState = toMusicUiState(state, blurred),
                        mediaInfo = state.mediaInfo,
                    )
                }

                MediaRepositoryState.NoPermission,
                MediaRepositoryState.NoSession -> RenderedMediaSnapshot(
                    uiState = toMusicUiState(state, null),
                    mediaInfo = null,
                )
            }
        }
        .flowOn(Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val lyricsUiState: StateFlow<LyricsUiSnapshot> = combine(
        settings.filterNotNull(),
        mediaState,
        musicPageVisible,
    ) { currentSettings, media, isMusicVisible ->
        LyricsRequest(
            enabled = currentSettings.lyricsEnabled,
            isMusicVisible = currentSettings.showMusic && isMusicVisible,
            track = (media as? MediaRepositoryState.Session)?.mediaInfo.toLyricsTrack(),
        )
    }.distinctUntilChanged().flatMapLatest { request ->
        lyricsRepository.observeLyrics(request.enabled, request.isMusicVisible, request.track)
            .map { result -> LyricsUiSnapshot(request.track, toMusicLyricsState(result)) }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        LyricsUiSnapshot(track = null, state = MusicLyricsState.Idle),
    )

    val musicUiState: StateFlow<MusicUiState> = combine(
        settings.filterNotNull(),
        renderedMediaState,
        lyricsUiState,
        lyricsModePreferred,
        musicPageVisible,
    ) { currentSettings, media, lyrics, showLyricsPreferred, isMusicVisible ->
        val currentTrack = media.mediaInfo.toLyricsTrack()
        val matchingLyricsState = when {
            !currentSettings.lyricsEnabled -> MusicLyricsState.Disabled
            currentTrack != null && currentTrack == lyrics.track -> lyrics.state
            currentTrack != null && isMusicVisible -> MusicLyricsState.Loading
            else -> MusicLyricsState.Idle
        }
        media.uiState.copy(
            lyricsEnabled = currentSettings.lyricsEnabled,
            lyricsState = matchingLyricsState,
            showLyrics = currentSettings.lyricsEnabled && showLyricsPreferred,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        MusicUiState(mediaInfo = null, artwork = null),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val calendarUiState: StateFlow<CalendarUiState> = combine(
        settings.filterNotNull(),
        calendarPageVisible,
        widgetsPageVisible,
    ) { currentSettings, isCalendarVisible, isWidgetsVisible ->
        val calendarPageNeedsData = currentSettings.showCalendar && isCalendarVisible
        val widgetNeedsData = currentSettings.showWidgets && isWidgetsVisible &&
            (WidgetType.Calendar in currentSettings.leftWidgetStack ||
                WidgetType.Calendar in currentSettings.rightWidgetStack)
        calendarPageNeedsData || widgetNeedsData
    }
        .distinctUntilChanged()
        .flatMapLatest { shouldObserve ->
            if (shouldObserve) {
                combine(
                    calendarRepository.upcomingEvents,
                    calendarPermissionState.status,
                ) { events, permissionStatus -> CalendarUiState(events, permissionStatus) }
            } else {
                calendarPermissionState.status.map { permissionStatus ->
                    CalendarUiState(emptyList(), permissionStatus)
                }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
            CalendarUiState(emptyList(), calendarPermissionState.status.value),
        )

    val notificationsUiState: StateFlow<NotificationsUiState> = combine(
        notificationRepository.notifications,
        notificationRepository.hiddenKeys,
        notificationDisplayInfoCache.icons,
        notificationAccessState.granted,
    ) { notifications, hiddenKeys, icons, hasAccess ->
        NotificationsUiState(
            notifications = notifications
                .asSequence()
                .filterNot { it.key in hiddenKeys }
                .map { notification ->
                    NotificationUiItem(
                        notification = notification,
                        appIcon = icons[notification.packageName],
                    )
                }
                .toList(),
            hasNotificationAccess = hasAccess,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationsUiState(notifications = emptyList(), hasNotificationAccess = false),
    )

    val liveActivities: StateFlow<List<LiveActivity>> = combine(
        liveActivityRepository.activities,
        notificationAccessState.granted,
    ) { activities, hasAccess ->
        if (hasAccess) activities else emptyList()
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val liveActivityIcons: StateFlow<Map<String, ImageBitmap>> = notificationDisplayInfoCache.icons

    val screenBlanked: StateFlow<Boolean> = darkScreenFlow(
        enabled = settings
            .filterNotNull()
            .map { current -> current.darkScreenOff && ambientLightMonitor.isSensorAvailable() }
            .distinctUntilChanged(),
        lux = ambientLight
            .filterIsInstance<AmbientLightReading.Sample>()
            .map { it.lux },
        wakeEvents = merge(
            userInteractions,
            liveActivities.activityWakeEvents(),
        ),
        motionFactory = motionMonitor::observeAcceleration,
        clock = SystemClock::elapsedRealtime,
    ).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 0L),
        initialValue = false,
    )

    init {
        notificationAccessState.refresh()
        calendarPermissionState.refreshGrantedState()
        locationPermissionState.refreshGrantedState()
    }

    fun onUserInteraction() {
        userInteractions.tryEmit(Unit)
    }

    fun hideNotification(key: String) = notificationRepository.hide(key)

    fun hideLiveActivity(key: String) = liveActivityRepository.hide(key)

    fun invokeLiveActivityAction(key: String, index: Int) {
        liveActivityActionInvoker.invoke(key, index)
    }

    fun setMusicPageVisible(visible: Boolean) {
        musicPageVisible.value = visible
    }

    fun setCalendarPageVisible(visible: Boolean) {
        calendarPageVisible.value = visible
    }

    fun setWidgetsVisibility(pageVisible: Boolean, activeWidgets: Set<WidgetType>) {
        widgetsPageVisible.value = pageVisible
        visibleWidgetTypes.value = if (pageVisible) activeWidgets else emptySet()
    }

    fun toggleLyricsMode() {
        lyricsModePreferred.value = !lyricsModePreferred.value
    }

    fun setClockStyle(style: ClockStyle) {
        viewModelScope.launch {
            try {
                repository.setClockStyle(style)
            } catch (error: IOException) {
                Log.e(TAG, "Could not persist clock style", error)
            }
        }
    }

    fun setTheme(theme: ThemeOption) {
        viewModelScope.launch {
            try {
                repository.setTheme(theme)
            } catch (error: IOException) {
                Log.e(TAG, "Could not persist clock theme", error)
            }
        }
    }

    fun playPause() = mediaRepository.playPause()
    fun skipToPrevious() = mediaRepository.skipToPrevious()
    fun skipToNext() = mediaRepository.skipToNext()

    suspend fun decodePhoto(uri: String, width: Int, height: Int): ImageBitmap? =
        photoDecoder.decode(uri, width, height)

    private fun toWeatherUiState(
        state: WeatherRepositoryState,
        unit: TemperatureUnit,
    ): WeatherUiState = when (state) {
        WeatherRepositoryState.Disabled -> WeatherUiState.Disabled
        WeatherRepositoryState.NoLocation -> WeatherUiState.NoLocation
        is WeatherRepositoryState.Loading -> WeatherUiState.Loading(unit = unit, cached = state.cached)
        is WeatherRepositoryState.Available -> WeatherUiState.Available(snapshot = state.snapshot, unit = unit)
        is WeatherRepositoryState.Error -> WeatherUiState.Error(unit = unit, lastKnown = state.lastKnown)
    }

    private fun toMusicUiState(
        state: MediaRepositoryState,
        blurredArtwork: ImageBitmap?,
    ): MusicUiState = when (state) {
        MediaRepositoryState.NoPermission -> MusicUiState(
            mediaInfo = null,
            artwork = null,
            availability = MusicAvailability.NoPermission,
        )

        MediaRepositoryState.NoSession -> MusicUiState(
            mediaInfo = null,
            artwork = null,
            availability = MusicAvailability.NoSession,
        )

        is MediaRepositoryState.Session -> MusicUiState(
            mediaInfo = state.mediaInfo,
            artwork = state.artwork?.asImageBitmap(),
            blurredArtwork = blurredArtwork,
            availability = if (state.hasMetadata) MusicAvailability.Available else MusicAvailability.NoMetadata,
            progressAnchor = state.progressAnchor,
            canPlayPause = state.canPlayPause,
            canSkipPrevious = state.canSkipPrevious,
            canSkipNext = state.canSkipNext,
        )
    }

    private fun toMusicLyricsState(state: LyricsLookupState): MusicLyricsState = when (state) {
        LyricsLookupState.Disabled -> MusicLyricsState.Disabled
        LyricsLookupState.Idle -> MusicLyricsState.Idle
        LyricsLookupState.Loading -> MusicLyricsState.Loading
        LyricsLookupState.NoLyrics -> MusicLyricsState.NoLyrics
        LyricsLookupState.Instrumental -> MusicLyricsState.Instrumental
        LyricsLookupState.Error -> MusicLyricsState.Error
        is LyricsLookupState.Available -> MusicLyricsState.Available(state.lyrics)
    }

    private fun MediaInfo?.toLyricsTrack(): LyricsTrack? {
        val info = this ?: return null
        val title = info.title?.takeIf(String::isNotBlank) ?: return null
        val artist = info.artist?.takeIf(String::isNotBlank) ?: return null
        return LyricsTrack(title, artist, info.album, info.durationMs)
    }

    private data class RenderedMediaSnapshot(val uiState: MusicUiState, val mediaInfo: MediaInfo?)

    private data class LyricsRequest(
        val enabled: Boolean,
        val isMusicVisible: Boolean,
        val track: LyricsTrack?,
    )

    private data class LyricsUiSnapshot(val track: LyricsTrack?, val state: MusicLyricsState)

    private data class WeatherObservationKey(
        val shouldObserve: Boolean,
        val enabled: Boolean,
        val useApproximateLocation: Boolean,
        val locationPermissionGranted: Boolean,
        val savedLocation: SavedWeatherLocation?,
    )

    companion object {
        private const val TAG = "StandbyViewModel"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StandbyApp
                StandbyViewModel(
                    repository = app.container.settingsRepository,
                    notificationRepository = app.container.notificationRepository,
                    liveActivityRepository = app.container.liveActivityRepository,
                    liveActivityActionInvoker = app.container.liveActivityActionInvoker,
                    notificationAccessState = app.container.notificationAccessState,
                    notificationDisplayInfoCache = app.container.notificationDisplayInfoCache,
                    mediaRepository = app.container.mediaRepository,
                    lyricsRepository = app.container.lyricsRepository,
                    calendarRepository = app.container.calendarRepository,
                    calendarPermissionState = app.container.calendarPermissionState,
                    ambientLightMonitor = app.container.ambientLightMonitor,
                    motionMonitor = app.container.motionMonitor,
                    nextAlarmSource = app.container.nextAlarmSource,
                    batteryMonitor = app.container.batteryMonitor,
                    locationPermissionState = app.container.locationPermissionState,
                    weatherRepository = app.container.weatherRepository,
                    photoDecoder = app.container.photoDecoder,
                )
            }
        }
    }
}
