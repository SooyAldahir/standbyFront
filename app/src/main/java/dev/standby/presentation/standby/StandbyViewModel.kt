package dev.standby.presentation.standby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.graphics.asImageBitmap
import dev.standby.StandbyApp
import dev.standby.data.calendar.CalendarRepository
import dev.standby.data.media.MediaRepository
import dev.standby.data.media.MediaRepositoryState
import dev.standby.data.lyrics.LyricsLookupState
import dev.standby.data.lyrics.LyricsRepository
import dev.standby.data.notifications.NotificationRepository
import dev.standby.data.settings.SettingsRepository
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.LyricsTrack
import dev.standby.domain.model.MediaInfo
import dev.standby.platform.calendar.CalendarPermissionState
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.music.MusicAvailability
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.music.MusicLyricsState
import dev.standby.presentation.standby.notifications.NotificationsUiState
import dev.standby.presentation.standby.notifications.NotificationUiItem
import dev.standby.platform.notifications.NotificationAccessState
import dev.standby.platform.notifications.NotificationDisplayInfoCache
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class StandbyViewModel(
    private val repository: SettingsRepository,
    private val notificationRepository: NotificationRepository,
    private val notificationAccessState: NotificationAccessState,
    private val notificationDisplayInfoCache: NotificationDisplayInfoCache,
    private val mediaRepository: MediaRepository,
    private val lyricsRepository: LyricsRepository,
    private val calendarRepository: CalendarRepository,
    private val calendarPermissionState: CalendarPermissionState,
) : ViewModel() {

    val settings: StateFlow<UserSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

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

    private val musicPageVisible = MutableStateFlow(false)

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
        mediaState,
        lyricsUiState,
    ) { currentSettings, media, lyrics ->
        val mediaInfo = (media as? MediaRepositoryState.Session)?.mediaInfo
        val currentTrack = mediaInfo.toLyricsTrack()
        val matchingLyricsState = if (currentTrack != null && currentTrack == lyrics.track) {
            lyrics.state
        } else {
            MusicLyricsState.Idle
        }
        toMusicUiState(media).copy(
            lyricsEnabled = currentSettings.lyricsEnabled,
            lyricsState = matchingLyricsState,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        MusicUiState(mediaInfo = null, artwork = null),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val calendarUiState: StateFlow<CalendarUiState> = settings
        .filterNotNull()
        .flatMapLatest { currentSettings ->
            if (currentSettings.showCalendar) {
                combine(
                    calendarRepository.upcomingEvents,
                    calendarPermissionState.status,
                ) { events, permissionStatus -> CalendarUiState(events, permissionStatus) }
            } else {
                flowOf(CalendarUiState(emptyList(), calendarPermissionState.status.value))
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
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

    init {
        notificationAccessState.refresh()
        calendarPermissionState.refreshGrantedState()
    }

    fun hideNotification(key: String) = notificationRepository.hide(key)
    fun setMusicPageVisible(visible: Boolean) {
        musicPageVisible.value = visible
    }
    fun playPause() = mediaRepository.playPause()
    fun skipToPrevious() = mediaRepository.skipToPrevious()
    fun skipToNext() = mediaRepository.skipToNext()

    private fun toMusicUiState(state: MediaRepositoryState): MusicUiState = when (state) {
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

    private data class LyricsRequest(
        val enabled: Boolean,
        val isMusicVisible: Boolean,
        val track: LyricsTrack?,
    )

    private data class LyricsUiSnapshot(val track: LyricsTrack?, val state: MusicLyricsState)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StandbyApp
                StandbyViewModel(
                    repository = app.container.settingsRepository,
                    notificationRepository = app.container.notificationRepository,
                    notificationAccessState = app.container.notificationAccessState,
                    notificationDisplayInfoCache = app.container.notificationDisplayInfoCache,
                    mediaRepository = app.container.mediaRepository,
                    lyricsRepository = app.container.lyricsRepository,
                    calendarRepository = app.container.calendarRepository,
                    calendarPermissionState = app.container.calendarPermissionState,
                )
            }
        }
    }
}
