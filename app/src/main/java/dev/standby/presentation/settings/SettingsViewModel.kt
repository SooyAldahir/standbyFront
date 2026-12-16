package dev.standby.presentation.settings

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.standby.StandbyApp
import dev.standby.data.settings.SettingsRepository
import dev.standby.data.weather.GeocodingResult
import dev.standby.data.weather.WeatherRepository
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.DEFAULT_LEFT_WIDGET_STACK
import dev.standby.domain.model.DEFAULT_RIGHT_WIDGET_STACK
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.WidgetType
import dev.standby.domain.moveWidgetDown
import dev.standby.domain.moveWidgetUp
import dev.standby.domain.toggleWidgetInStack
import dev.standby.platform.photos.PhotoAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class WeatherCitySearchState { Idle, Searching, Saved, NotFound, Error }

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val photoAccess: PhotoAccess,
) : ViewModel() {

    /** `null` until the first value is read from disk, so the UI never flashes defaults. */
    val settings: StateFlow<UserSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    private val mutableCitySearchState = MutableStateFlow(WeatherCitySearchState.Idle)
    val citySearchState: StateFlow<WeatherCitySearchState> = mutableCitySearchState.asStateFlow()
    private var citySearchJob: Job? = null

    fun setAutoActivation(value: Boolean) = launch { repository.setAutoActivation(value) }
    fun setAutoNightMode(value: Boolean) = launch { repository.setAutoNightMode(value) }
    fun setDarkScreenOff(value: Boolean) = launch { repository.setDarkScreenOff(value) }
    fun setKeepScreenOn(value: Boolean) = launch { repository.setKeepScreenOn(value) }
    fun setScreenOffDelay(value: ScreenOffDelay) = launch { repository.setScreenOffDelay(value) }
    fun setTimeFormat(value: TimeFormat) = launch { repository.setTimeFormat(value) }
    fun setClockStyle(value: ClockStyle) = launch { repository.setClockStyle(value) }
    fun setTheme(value: ThemeOption) = launch { repository.setTheme(value) }
    fun setShowDate(value: Boolean) = launch { repository.setShowDate(value) }
    fun setShowWeekday(value: Boolean) = launch { repository.setShowWeekday(value) }
    fun setShowNextAlarm(value: Boolean) = launch { repository.setShowNextAlarm(value) }
    fun setShowWidgets(value: Boolean) = launch { repository.setShowWidgets(value) }
    fun setWidgetAutoRotate(value: Boolean) = launch { repository.setWidgetAutoRotate(value) }
    fun setWidgetAnalogShowSeconds(value: Boolean) = launch { repository.setWidgetAnalogShowSeconds(value) }

    fun toggleLeftWidget(widget: WidgetType) = launch {
        val current = settings.value?.leftWidgetStack ?: DEFAULT_LEFT_WIDGET_STACK
        repository.setLeftWidgetStack(toggleWidgetInStack(current, widget))
    }

    fun moveLeftWidgetUp(widget: WidgetType) = launch {
        val current = settings.value?.leftWidgetStack ?: DEFAULT_LEFT_WIDGET_STACK
        repository.setLeftWidgetStack(moveWidgetUp(current, widget))
    }

    fun moveLeftWidgetDown(widget: WidgetType) = launch {
        val current = settings.value?.leftWidgetStack ?: DEFAULT_LEFT_WIDGET_STACK
        repository.setLeftWidgetStack(moveWidgetDown(current, widget))
    }

    fun toggleRightWidget(widget: WidgetType) = launch {
        val current = settings.value?.rightWidgetStack ?: DEFAULT_RIGHT_WIDGET_STACK
        repository.setRightWidgetStack(toggleWidgetInStack(current, widget))
    }

    fun moveRightWidgetUp(widget: WidgetType) = launch {
        val current = settings.value?.rightWidgetStack ?: DEFAULT_RIGHT_WIDGET_STACK
        repository.setRightWidgetStack(moveWidgetUp(current, widget))
    }

    fun moveRightWidgetDown(widget: WidgetType) = launch {
        val current = settings.value?.rightWidgetStack ?: DEFAULT_RIGHT_WIDGET_STACK
        repository.setRightWidgetStack(moveWidgetDown(current, widget))
    }

    fun setWeatherEnabled(value: Boolean) = launch {
        repository.setWeatherEnabled(value)
        if (!value) weatherRepository.clearCache()
    }

    fun setWeatherUnit(value: TemperatureUnit) = launch { repository.setWeatherUnit(value) }

    fun setWeatherUseApproximateLocation(value: Boolean) = launch {
        repository.setWeatherUseApproximateLocation(value)
    }

    fun searchAndSaveWeatherCity(query: String) {
        citySearchJob?.cancel()
        citySearchJob = viewModelScope.launch {
            mutableCitySearchState.value = WeatherCitySearchState.Searching
            when (val result = weatherRepository.geocodeCity(query)) {
                is GeocodingResult.Found -> {
                    try {
                        repository.setWeatherLocation(result.location)
                        weatherRepository.clearCache()
                        mutableCitySearchState.value = WeatherCitySearchState.Saved
                    } catch (error: IOException) {
                        Log.e(TAG, "Could not persist weather city", error)
                        mutableCitySearchState.value = WeatherCitySearchState.Error
                    }
                }

                GeocodingResult.NotFound -> {
                    mutableCitySearchState.value = WeatherCitySearchState.NotFound
                }

                GeocodingResult.Error -> {
                    mutableCitySearchState.value = WeatherCitySearchState.Error
                }
            }
        }
    }

    fun clearWeatherCity() = launch {
        citySearchJob?.cancel()
        repository.setWeatherLocation(null)
        weatherRepository.clearCache()
        mutableCitySearchState.value = WeatherCitySearchState.Saved
    }

    fun resetCitySearchState() {
        citySearchJob?.cancel()
        mutableCitySearchState.value = WeatherCitySearchState.Idle
    }

    fun setShowPhotos(value: Boolean) = launch { repository.setShowPhotos(value) }

    fun onPhotosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        launch {
            val previous = settings.value?.photoUris ?: repository.settings.first().photoUris
            val candidates = uris.map(Uri::toString)
            val persisted = withContext(Dispatchers.IO) {
                photoAccess.persist(candidates)
            }
            val persistedSet = persisted.toHashSet()
            val toRelease = previous.filterNot { it in persistedSet }
            if (toRelease.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    photoAccess.release(toRelease)
                }
            }
            repository.setPhotoUris(persisted)
        }
    }

    fun clearPhotos() = launch {
        val previous = settings.value?.photoUris ?: repository.settings.first().photoUris
        if (previous.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                photoAccess.release(previous)
            }
        }
        repository.setPhotoUris(emptyList())
    }

    fun setShowCalendar(value: Boolean) = launch { repository.setShowCalendar(value) }
    fun setShowMusic(value: Boolean) = launch { repository.setShowMusic(value) }
    fun setLyricsEnabled(value: Boolean) = launch { repository.setLyricsEnabled(value) }
    fun setShowNotifications(value: Boolean) = launch { repository.setShowNotifications(value) }
    fun setShowLiveActivities(value: Boolean) = launch { repository.setShowLiveActivities(value) }

    fun reset() = launch {
        citySearchJob?.cancel()
        val previousPhotos = settings.value?.photoUris ?: repository.settings.first().photoUris
        if (previousPhotos.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                photoAccess.release(previousPhotos)
            }
        }
        repository.reset()
        weatherRepository.clearCache()
        mutableCitySearchState.value = WeatherCitySearchState.Idle
    }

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
                SettingsViewModel(
                    repository = app.container.settingsRepository,
                    weatherRepository = app.container.weatherRepository,
                    photoAccess = app.container.photoAccess,
                )
            }
        }
    }
}
