package dev.standby.presentation.standby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.standby.StandbyApp
import dev.standby.data.settings.SettingsRepository
import dev.standby.domain.model.UserSettings
import dev.standby.presentation.standby.calendar.CalendarUiState
import dev.standby.presentation.standby.music.MusicUiState
import dev.standby.presentation.standby.notifications.NotificationsUiState
import dev.standby.presentation.standby.sample.SampleModuleData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class StandbyViewModel(repository: SettingsRepository) : ViewModel() {

    val settings: StateFlow<UserSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    val musicUiState: MusicUiState = SampleModuleData.music
    val calendarUiState: CalendarUiState = SampleModuleData.calendar
    val notificationsUiState: NotificationsUiState = SampleModuleData.notifications

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StandbyApp
                StandbyViewModel(app.container.settingsRepository)
            }
        }
    }
}
