package dev.standby.data.settings

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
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
    suspend fun setKeepScreenOn(value: Boolean) = set(Keys.keepScreenOn, value)
    suspend fun setScreenOffDelay(value: ScreenOffDelay) = set(Keys.screenOffDelay, value.name)
    suspend fun setTimeFormat(value: TimeFormat) = set(Keys.timeFormat, value.name)
    suspend fun setClockStyle(value: ClockStyle) = set(Keys.clockStyle, value.name)
    suspend fun setTheme(value: ThemeOption) = set(Keys.theme, value.name)
    suspend fun setShowDate(value: Boolean) = set(Keys.showDate, value)
    suspend fun setShowWeekday(value: Boolean) = set(Keys.showWeekday, value)
    suspend fun setShowNextAlarm(value: Boolean) = set(Keys.showNextAlarm, value)
    suspend fun setShowCalendar(value: Boolean) = set(Keys.showCalendar, value)
    suspend fun setShowMusic(value: Boolean) = set(Keys.showMusic, value)
    suspend fun setLyricsEnabled(value: Boolean) = set(Keys.lyricsEnabled, value)
    suspend fun setShowNotifications(value: Boolean) = set(Keys.showNotifications, value)

    suspend fun reset() {
        dataStore.edit { it.clear() }
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun Preferences.toUserSettings(): UserSettings {
        val defaults = UserSettings()
        return UserSettings(
            autoActivation = this[Keys.autoActivation] ?: defaults.autoActivation,
            autoNightMode = this[Keys.autoNightMode] ?: defaults.autoNightMode,
            keepScreenOn = this[Keys.keepScreenOn] ?: defaults.keepScreenOn,
            screenOffDelay = enumOrDefault(this[Keys.screenOffDelay], defaults.screenOffDelay),
            timeFormat = enumOrDefault(this[Keys.timeFormat], defaults.timeFormat),
            clockStyle = enumOrDefault(this[Keys.clockStyle], defaults.clockStyle),
            theme = enumOrDefault(this[Keys.theme], defaults.theme),
            showDate = this[Keys.showDate] ?: defaults.showDate,
            showWeekday = this[Keys.showWeekday] ?: defaults.showWeekday,
            showNextAlarm = this[Keys.showNextAlarm] ?: defaults.showNextAlarm,
            showCalendar = this[Keys.showCalendar] ?: defaults.showCalendar,
            showMusic = this[Keys.showMusic] ?: defaults.showMusic,
            lyricsEnabled = this[Keys.lyricsEnabled] ?: defaults.lyricsEnabled,
            showNotifications = this[Keys.showNotifications] ?: defaults.showNotifications,
        )
    }

    /** Unknown stored names (e.g. after renaming an enum entry) fall back to the default. */
    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    private object Keys {
        val autoActivation = booleanPreferencesKey("auto_activation")
        val autoNightMode = booleanPreferencesKey("auto_night_mode")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val screenOffDelay = stringPreferencesKey("screen_off_delay")
        val timeFormat = stringPreferencesKey("time_format")
        val clockStyle = stringPreferencesKey("clock_style")
        val theme = stringPreferencesKey("theme")
        val showDate = booleanPreferencesKey("show_date")
        val showWeekday = booleanPreferencesKey("show_weekday")
        val showNextAlarm = booleanPreferencesKey("show_next_alarm")
        val showCalendar = booleanPreferencesKey("show_calendar")
        val showMusic = booleanPreferencesKey("show_music")
        val lyricsEnabled = booleanPreferencesKey("lyrics_enabled")
        val showNotifications = booleanPreferencesKey("show_notifications")
    }

    private companion object {
        const val TAG = "SettingsRepository"
    }
}
