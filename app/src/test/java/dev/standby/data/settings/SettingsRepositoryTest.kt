package dev.standby.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.standby.domain.model.ClockStyle
import dev.standby.domain.model.ScreenOffDelay
import dev.standby.domain.model.ThemeOption
import dev.standby.domain.model.TimeFormat
import dev.standby.domain.model.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
            repo.setLyricsEnabled(true)
            repo.reset()
            assertEquals(UserSettings(), repo.settings.first())
        }
    }

    @Test
    fun unknownEnumName_fallsBackToDefault() = runTest {
        withStore { store ->
            store.edit {
                it[stringPreferencesKey("clock_style")] = "RemovedStyle"
                it[stringPreferencesKey("screen_off_delay")] = "RemovedDelay"
            }
            val settings = SettingsRepository(store).settings.first()
            assertEquals(UserSettings().clockStyle, settings.clockStyle)
            assertEquals(UserSettings().screenOffDelay, settings.screenOffDelay)
        }
    }
}
