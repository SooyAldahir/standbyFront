package dev.standby.presentation.settings

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.standby.StandbyApp
import dev.standby.data.settings.SettingsRepository
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    /** `null` until the first value is read from disk, so the UI never flashes defaults. */
    val settings: StateFlow<UserSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    fun setAutoActivation(value: Boolean) = launch { repository.setAutoActivation(value) }
    fun setAutoNightMode(value: Boolean) = launch { repository.setAutoNightMode(value) }
    fun setKeepScreenOn(value: Boolean) = launch { repository.setKeepScreenOn(value) }
    fun setScreenOffDelay(value: ScreenOffDelay) = launch { repository.setScreenOffDelay(value) }
    fun setTimeFormat(value: TimeFormat) = launch { repository.setTimeFormat(value) }
    fun setClockStyle(value: ClockStyle) = launch { repository.setClockStyle(value) }
    fun setTheme(value: ThemeOption) = launch { repository.setTheme(value) }
    fun setShowDate(value: Boolean) = launch { repository.setShowDate(value) }
    fun setShowWeekday(value: Boolean) = launch { repository.setShowWeekday(value) }
    fun setShowNextAlarm(value: Boolean) = launch { repository.setShowNextAlarm(value) }
    fun setShowCalendar(value: Boolean) = launch { repository.setShowCalendar(value) }
    fun setShowMusic(value: Boolean) = launch { repository.setShowMusic(value) }
    fun setLyricsEnabled(value: Boolean) = launch { repository.setLyricsEnabled(value) }
    fun setShowNotifications(value: Boolean) = launch { repository.setShowNotifications(value) }
    fun reset() = launch { repository.reset() }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (error: IOException) {
                Log.e(TAG, "Could not persist settings", error)
            }
        }
    }

    companion object {
        private const val TAG = "SettingsViewModel"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StandbyApp
                SettingsViewModel(app.container.settingsRepository)
            }
        }
    }
}
