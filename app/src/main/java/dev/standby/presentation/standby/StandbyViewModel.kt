package dev.standby.presentation.standby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.standby.StandbyApp
import dev.standby.data.notifications.NotificationRepository
import dev.standby.data.settings.SettingsRepository
import dev.standby.domain.model.UserSettings
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.notifications.NotificationsUiState
import dev.standby.presentation.standby.notifications.NotificationUiItem
import dev.standby.presentation.standby.sample.SampleModuleData
import dev.standby.platform.notifications.NotificationAccessState
import dev.standby.platform.notifications.NotificationDisplayInfoCache
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class StandbyViewModel(
    private val repository: SettingsRepository,
    private val notificationRepository: NotificationRepository,
    private val notificationAccessState: NotificationAccessState,
    private val notificationDisplayInfoCache: NotificationDisplayInfoCache,
) : ViewModel() {

    val settings: StateFlow<UserSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    val musicUiState: MusicUiState = SampleModuleData.music
    val calendarUiState: CalendarUiState = SampleModuleData.calendar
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
    }

    fun hideNotification(key: String) = notificationRepository.hide(key)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StandbyApp
                StandbyViewModel(
                    repository = app.container.settingsRepository,
                    notificationRepository = app.container.notificationRepository,
                    notificationAccessState = app.container.notificationAccessState,
                    notificationDisplayInfoCache = app.container.notificationDisplayInfoCache,
                )
            }
        }
    }
}
