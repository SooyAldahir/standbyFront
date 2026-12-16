package dev.standby.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.DEFAULT_LEFT_WIDGET_STACK
import dev.standby.domain.model.DEFAULT_RIGHT_WIDGET_STACK
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.TemperatureUnit
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import dev.standby.domain.model.WidgetType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun file(): File = File(tmp.root, "settings.preferences_pb")

    /** Opens a DataStore on [file] and closes it afterwards, so a second instance can reopen the same file. */
    private suspend fun <T> TestScope.withStore(block: suspend (DataStore<Preferences>) -> T): T {
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(StandardTestDispatcher(testScheduler) + job),
        ) { file() }
        return try {
            block(store)
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun emptyStore_returnsDefaults() = runTest {
        withStore { store ->
            val settings = SettingsRepository(store).settings.first()
            assertEquals(UserSettings(), settings)
            assertEquals(true, settings.autoNightMode)
            assertEquals(true, settings.showNextAlarm)
            assertEquals(true, settings.showWidgets)
            assertEquals(false, settings.widgetAutoRotate)
            assertEquals(false, settings.widgetAnalogShowSeconds)
            assertEquals(DEFAULT_LEFT_WIDGET_STACK, settings.leftWidgetStack)
            assertEquals(DEFAULT_RIGHT_WIDGET_STACK, settings.rightWidgetStack)
            assertEquals(false, settings.weatherEnabled)
            assertEquals(TemperatureUnit.Celsius, settings.weatherUnit)
            assertEquals(false, settings.weatherUseApproximateLocation)
            assertNull(settings.weatherLocation)
        }
    }

    @Test
    fun values_persistAcrossInstances() = runTest {
        withStore { store ->
            val repo = SettingsRepository(store)
            repo.setAutoActivation(false)
            repo.setAutoNightMode(false)
            repo.setKeepScreenOn(false)
            repo.setScreenOffDelay(ScreenOffDelay.Hours2)
            repo.setTimeFormat(TimeFormat.H24)
            repo.setClockStyle(ClockStyle.Night)
            repo.setTheme(ThemeOption.Amber)
            repo.setShowDate(false)
            repo.setShowWeekday(false)
            repo.setShowNextAlarm(false)
            repo.setShowWidgets(false)
            repo.setWidgetAutoRotate(true)
            repo.setWidgetAnalogShowSeconds(true)
            repo.setLeftWidgetStack(listOf(WidgetType.Battery, WidgetType.Clock))
            repo.setRightWidgetStack(emptyList())
            repo.setWeatherEnabled(true)
            repo.setWeatherUnit(TemperatureUnit.Fahrenheit)
            repo.setWeatherUseApproximateLocation(true)
            repo.setWeatherLocation(SavedWeatherLocation("Madrid", 40.41678, -3.70379))
            repo.setShowCalendar(true)
            repo.setShowMusic(true)
            repo.setLyricsEnabled(true)
            repo.setShowNotifications(true)
        }

        val reopened = withStore { store -> SettingsRepository(store).settings.first() }

        assertEquals(
            UserSettings(
                autoActivation = false,
                autoNightMode = false,
                keepScreenOn = false,
                screenOffDelay = ScreenOffDelay.Hours2,
                timeFormat = TimeFormat.H24,
                clockStyle = ClockStyle.Night,
                theme = ThemeOption.Amber,
                showDate = false,
                showWeekday = false,
                showNextAlarm = false,
                showWidgets = false,
                widgetAutoRotate = true,
                widgetAnalogShowSeconds = true,
                leftWidgetStack = listOf(WidgetType.Battery, WidgetType.Clock),
                rightWidgetStack = emptyList(),
                weatherEnabled = true,
                weatherUnit = TemperatureUnit.Fahrenheit,
                weatherUseApproximateLocation = true,
                weatherLocation = SavedWeatherLocation("Madrid", 40.42, -3.7),
                showCalendar = true,
                showMusic = true,
                lyricsEnabled = true,
                showNotifications = true,
            ),
            reopened,
        )
    }

    @Test
    fun reset_restoresDefaults() = runTest {
        withStore { store ->
            val repo = SettingsRepository(store)
            repo.setAutoNightMode(false)
            repo.setKeepScreenOn(false)
            repo.setClockStyle(ClockStyle.Elegant)
            repo.setShowNextAlarm(false)
            repo.setShowWidgets(false)
            repo.setWidgetAutoRotate(true)
            repo.setWidgetAnalogShowSeconds(true)
            repo.setLeftWidgetStack(listOf(WidgetType.Weather))
            repo.setRightWidgetStack(emptyList())
            repo.setWeatherEnabled(true)
            repo.setWeatherUnit(TemperatureUnit.Fahrenheit)
            repo.setWeatherUseApproximateLocation(true)
            repo.setWeatherLocation(SavedWeatherLocation("Bogotá", 4.71, -74.07))
            repo.setLyricsEnabled(true)
            repo.reset()
            assertEquals(UserSettings(), repo.settings.first())
        }
    }

    @Test
    fun newClockStylesAndThemes_persistAcrossInstances() = runTest {
        val stylesToVerify = listOf(ClockStyle.Solar, ClockStyle.Float)
        for (style in stylesToVerify) {
            withStore { store ->
                SettingsRepository(store).setClockStyle(style)
            }
            val reopened = withStore { store -> SettingsRepository(store).settings.first() }
            assertEquals(style, reopened.clockStyle)
        }

        for (theme in ThemeOption.entries) {
            withStore { store ->
                SettingsRepository(store).setTheme(theme)
            }
            val reopened = withStore { store -> SettingsRepository(store).settings.first() }
            assertEquals(theme, reopened.theme)
        }
    }

    @Test
    fun unknownEnumNamesAndStackEntries_fallBackGracefully() = runTest {
        withStore { store ->
            store.edit {
                it[stringPreferencesKey("clock_style")] = "RemovedStyle"
                it[stringPreferencesKey("theme")] = "RemovedColor"
                it[stringPreferencesKey("screen_off_delay")] = "RemovedDelay"
                it[stringPreferencesKey("weather_unit")] = "Kelvin"
                it[stringPreferencesKey("left_widget_stack")] = "Clock,UnknownWidget,Clock,Battery"
                it[stringPreferencesKey("right_widget_stack")] = "DoesNotExist"
            }
            val settings = SettingsRepository(store).settings.first()
            assertEquals(UserSettings().clockStyle, settings.clockStyle)
            assertEquals(UserSettings().theme, settings.theme)
            assertEquals(UserSettings().screenOffDelay, settings.screenOffDelay)
            assertEquals(TemperatureUnit.Celsius, settings.weatherUnit)
            assertEquals(listOf(WidgetType.Clock, WidgetType.Battery), settings.leftWidgetStack)
            assertEquals(emptyList<WidgetType>(), settings.rightWidgetStack)
        }
    }

    @Test
    fun photos_defaultsAndPersistence() = runTest {
        withStore { store ->
            val repo = SettingsRepository(store)
            val defaults = repo.settings.first()
            assertEquals(false, defaults.showPhotos)
            assertEquals(emptyList<String>(), defaults.photoUris)

            repo.setShowPhotos(true)
            repo.setPhotoUris(listOf("content://a", "content://b"))
        }

        val reopened = withStore { store -> SettingsRepository(store).settings.first() }
        assertEquals(true, reopened.showPhotos)
        assertEquals(listOf("content://a", "content://b"), reopened.photoUris)

        withStore { store ->
            val repo = SettingsRepository(store)
            repo.reset()
            val afterReset = repo.settings.first()
            assertEquals(false, afterReset.showPhotos)
            assertEquals(emptyList<String>(), afterReset.photoUris)
        }
    }

    @Test
    fun liveActivities_defaultTrue_persistsAndResets() = runTest {
        withStore { store ->
            val repo = SettingsRepository(store)
            assertEquals(true, repo.settings.first().showLiveActivities)
            repo.setShowLiveActivities(false)
        }

        val reopened = withStore { store -> SettingsRepository(store).settings.first() }
        assertEquals(false, reopened.showLiveActivities)

        withStore { store ->
            val repo = SettingsRepository(store)
            repo.reset()
            assertEquals(true, repo.settings.first().showLiveActivities)
        }
    }

    @Test
    fun darkScreenOff_defaultTrue_persistsAndResets() = runTest {
        withStore { store ->
            val repo = SettingsRepository(store)
            assertEquals(true, repo.settings.first().darkScreenOff)
            repo.setDarkScreenOff(false)
        }

        val reopened = withStore { store -> SettingsRepository(store).settings.first() }
        assertEquals(false, reopened.darkScreenOff)

        withStore { store ->
            val repo = SettingsRepository(store)
            repo.reset()
            assertEquals(true, repo.settings.first().darkScreenOff)
        }
    }

    @Test
    fun hostedWidgets_defaultEmpty_persistAndReset() = runTest {
        withStore { store ->
            val repo = SettingsRepository(store)
            val defaults = repo.settings.first()
            assertEquals(emptyList<Int>(), defaults.leftHostedWidgets)
            assertEquals(emptyList<Int>(), defaults.rightHostedWidgets)

            repo.setLeftHostedWidgets(listOf(10, 20))
            repo.setRightHostedWidgets(listOf(30))
        }

        val reopened = withStore { store -> SettingsRepository(store).settings.first() }
        assertEquals(listOf(10, 20), reopened.leftHostedWidgets)
        assertEquals(listOf(30), reopened.rightHostedWidgets)

        withStore { store ->
            store.edit {
                it[stringPreferencesKey("left_hosted_widgets")] = "10, bad, 0, -5, 10, 42"
                it[stringPreferencesKey("right_hosted_widgets")] = " , nope "
            }
            val parsed = SettingsRepository(store).settings.first()
            assertEquals(listOf(10, 42), parsed.leftHostedWidgets)
            assertEquals(emptyList<Int>(), parsed.rightHostedWidgets)

            val repo = SettingsRepository(store)
            repo.reset()
            val afterReset = repo.settings.first()
            assertEquals(emptyList<Int>(), afterReset.leftHostedWidgets)
            assertEquals(emptyList<Int>(), afterReset.rightHostedWidgets)
        }
    }
}
