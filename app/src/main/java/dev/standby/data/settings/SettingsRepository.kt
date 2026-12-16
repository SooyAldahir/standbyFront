package dev.standby.data.settings

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.WidgetType
import dev.standby.domain.parseHostedIds
import dev.standby.domain.parsePhotoUris
import dev.standby.domain.parseWidgetStack
import dev.standby.domain.roundCoordinate
import dev.standby.domain.serializeHostedIds
import dev.standby.domain.serializePhotoUris
import dev.standby.domain.serializeWidgetStack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<UserSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                Log.e(TAG, "Could not read settings, falling back to defaults", error)
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { it.toUserSettings() }
        .distinctUntilChanged()

    suspend fun setAutoActivation(value: Boolean) = set(Keys.autoActivation, value)
    suspend fun setAutoNightMode(value: Boolean) = set(Keys.autoNightMode, value)
    suspend fun setDarkScreenOff(value: Boolean) = set(Keys.darkScreenOff, value)
    suspend fun setKeepScreenOn(value: Boolean) = set(Keys.keepScreenOn, value)
    suspend fun setScreenOffDelay(value: ScreenOffDelay) = set(Keys.screenOffDelay, value.name)
    suspend fun setTimeFormat(value: TimeFormat) = set(Keys.timeFormat, value.name)
    suspend fun setClockStyle(value: ClockStyle) = set(Keys.clockStyle, value.name)
    suspend fun setTheme(value: ThemeOption) = set(Keys.theme, value.name)
    suspend fun setShowDate(value: Boolean) = set(Keys.showDate, value)
    suspend fun setShowWeekday(value: Boolean) = set(Keys.showWeekday, value)
    suspend fun setShowNextAlarm(value: Boolean) = set(Keys.showNextAlarm, value)
    suspend fun setShowWidgets(value: Boolean) = set(Keys.showWidgets, value)
    suspend fun setWidgetAutoRotate(value: Boolean) = set(Keys.widgetAutoRotate, value)
    suspend fun setWidgetAnalogShowSeconds(value: Boolean) = set(Keys.widgetAnalogShowSeconds, value)
    suspend fun setLeftWidgetStack(widgets: List<WidgetType>) =
        set(Keys.leftWidgetStack, serializeWidgetStack(widgets))

    suspend fun setRightWidgetStack(widgets: List<WidgetType>) =
        set(Keys.rightWidgetStack, serializeWidgetStack(widgets))

    suspend fun setLeftHostedWidgets(ids: List<Int>) =
        set(Keys.leftHostedWidgets, serializeHostedIds(ids))

    suspend fun setRightHostedWidgets(ids: List<Int>) =
        set(Keys.rightHostedWidgets, serializeHostedIds(ids))

    suspend fun setWeatherEnabled(value: Boolean) = set(Keys.weatherEnabled, value)
    suspend fun setWeatherUnit(value: TemperatureUnit) = set(Keys.weatherUnit, value.name)
    suspend fun setWeatherUseApproximateLocation(value: Boolean) =
        set(Keys.weatherUseApproximateLocation, value)

    suspend fun setWeatherLocation(location: SavedWeatherLocation?) {
        dataStore.edit { prefs ->
            val trimmedName = location?.cityName?.trim()?.takeIf(String::isNotBlank)
            if (location == null || trimmedName == null ||
                !location.latitude.isFinite() || !location.longitude.isFinite()
            ) {
                prefs.remove(Keys.weatherCityName)
                prefs.remove(Keys.weatherLatitude)
                prefs.remove(Keys.weatherLongitude)
            } else {
                prefs[Keys.weatherCityName] = trimmedName
                prefs[Keys.weatherLatitude] = roundCoordinate(location.latitude)
                prefs[Keys.weatherLongitude] = roundCoordinate(location.longitude)
            }
        }
    }

    suspend fun setShowCalendar(value: Boolean) = set(Keys.showCalendar, value)
    suspend fun setShowPhotos(value: Boolean) = set(Keys.showPhotos, value)
    suspend fun setPhotoUris(uris: List<String>) = set(Keys.photoUris, serializePhotoUris(uris))
    suspend fun setShowMusic(value: Boolean) = set(Keys.showMusic, value)
    suspend fun setLyricsEnabled(value: Boolean) = set(Keys.lyricsEnabled, value)
    suspend fun setShowNotifications(value: Boolean) = set(Keys.showNotifications, value)
    suspend fun setShowLiveActivities(value: Boolean) = set(Keys.showLiveActivities, value)

    suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toUserSettings(): UserSettings {
        val defaults = UserSettings()
        val cityName = this[Keys.weatherCityName]?.trim()?.takeIf(String::isNotBlank)
        val latitude = this[Keys.weatherLatitude]?.takeIf(Double::isFinite)
        val longitude = this[Keys.weatherLongitude]?.takeIf(Double::isFinite)
        val weatherLocation = if (cityName != null && latitude != null && longitude != null) {
            SavedWeatherLocation(
                cityName = cityName,
                latitude = roundCoordinate(latitude),
                longitude = roundCoordinate(longitude),
            )
        } else {
            null
        }
        return UserSettings(
            autoActivation = this[Keys.autoActivation] ?: defaults.autoActivation,
            autoNightMode = this[Keys.autoNightMode] ?: defaults.autoNightMode,
            darkScreenOff = this[Keys.darkScreenOff] ?: defaults.darkScreenOff,
            keepScreenOn = this[Keys.keepScreenOn] ?: defaults.keepScreenOn,
            screenOffDelay = enumOrDefault(this[Keys.screenOffDelay], defaults.screenOffDelay),
            timeFormat = enumOrDefault(this[Keys.timeFormat], defaults.timeFormat),
            clockStyle = enumOrDefault(this[Keys.clockStyle], defaults.clockStyle),
            theme = enumOrDefault(this[Keys.theme], defaults.theme),
            showDate = this[Keys.showDate] ?: defaults.showDate,
            showWeekday = this[Keys.showWeekday] ?: defaults.showWeekday,
            showNextAlarm = this[Keys.showNextAlarm] ?: defaults.showNextAlarm,
            showWidgets = this[Keys.showWidgets] ?: defaults.showWidgets,
            widgetAutoRotate = this[Keys.widgetAutoRotate] ?: defaults.widgetAutoRotate,
            widgetAnalogShowSeconds = this[Keys.widgetAnalogShowSeconds] ?: defaults.widgetAnalogShowSeconds,
            leftWidgetStack = this[Keys.leftWidgetStack]?.let(::parseWidgetStack) ?: defaults.leftWidgetStack,
            rightWidgetStack = this[Keys.rightWidgetStack]?.let(::parseWidgetStack) ?: defaults.rightWidgetStack,
            leftHostedWidgets = parseHostedIds(this[Keys.leftHostedWidgets]),
            rightHostedWidgets = parseHostedIds(this[Keys.rightHostedWidgets]),
            weatherEnabled = this[Keys.weatherEnabled] ?: defaults.weatherEnabled,
            weatherUnit = enumOrDefault(this[Keys.weatherUnit], defaults.weatherUnit),
            weatherUseApproximateLocation = this[Keys.weatherUseApproximateLocation]
                ?: defaults.weatherUseApproximateLocation,
            weatherLocation = weatherLocation,
            showCalendar = this[Keys.showCalendar] ?: defaults.showCalendar,
            showPhotos = this[Keys.showPhotos] ?: defaults.showPhotos,
            photoUris = parsePhotoUris(this[Keys.photoUris]),
            showMusic = this[Keys.showMusic] ?: defaults.showMusic,
            lyricsEnabled = this[Keys.lyricsEnabled] ?: defaults.lyricsEnabled,
            showNotifications = this[Keys.showNotifications] ?: defaults.showNotifications,
            showLiveActivities = this[Keys.showLiveActivities] ?: defaults.showLiveActivities,
        )
    }

    /** Unknown stored names (e.g. after renaming an enum entry) fall back to the default. */
    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private object Keys {
        val autoActivation = booleanPreferencesKey("auto_activation")
        val autoNightMode = booleanPreferencesKey("auto_night_mode")
        val darkScreenOff = booleanPreferencesKey("dark_screen_off")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val screenOffDelay = stringPreferencesKey("screen_off_delay")
        val timeFormat = stringPreferencesKey("time_format")
        val clockStyle = stringPreferencesKey("clock_style")
        val theme = stringPreferencesKey("theme")
        val showDate = booleanPreferencesKey("show_date")
        val showWeekday = booleanPreferencesKey("show_weekday")
        val showNextAlarm = booleanPreferencesKey("show_next_alarm")
        val showWidgets = booleanPreferencesKey("show_widgets")
        val widgetAutoRotate = booleanPreferencesKey("widget_auto_rotate")
        val widgetAnalogShowSeconds = booleanPreferencesKey("widget_analog_show_seconds")
        val leftWidgetStack = stringPreferencesKey("left_widget_stack")
        val rightWidgetStack = stringPreferencesKey("right_widget_stack")
        val leftHostedWidgets = stringPreferencesKey("left_hosted_widgets")
        val rightHostedWidgets = stringPreferencesKey("right_hosted_widgets")
        val weatherEnabled = booleanPreferencesKey("weather_enabled")
        val weatherUnit = stringPreferencesKey("weather_unit")
        val weatherUseApproximateLocation = booleanPreferencesKey("weather_use_approximate_location")
        val weatherCityName = stringPreferencesKey("weather_city_name")
        val weatherLatitude = doublePreferencesKey("weather_latitude")
        val weatherLongitude = doublePreferencesKey("weather_longitude")
        val showCalendar = booleanPreferencesKey("show_calendar")
        val showPhotos = booleanPreferencesKey("show_photos")
        val photoUris = stringPreferencesKey("photo_uris")
        val showMusic = booleanPreferencesKey("show_music")
        val lyricsEnabled = booleanPreferencesKey("lyrics_enabled")
        val showNotifications = booleanPreferencesKey("show_notifications")
        val showLiveActivities = booleanPreferencesKey("show_live_activities")
    }

    private companion object {
        const val TAG = "SettingsRepository"
    }
}
