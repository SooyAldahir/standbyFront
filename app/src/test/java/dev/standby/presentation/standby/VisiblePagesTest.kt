package dev.standby.presentation.standby

import dev.standby.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class VisiblePagesTest {

    @Test
    fun visiblePages_matchesExplicitCasesInProductOrder() {
        val cases = listOf(
            UserSettings(showMusic = false, showCalendar = false, showNotifications = false) to
                listOf(StandbyPage.Clock),
            UserSettings(showMusic = false, showCalendar = false, showNotifications = true) to
                listOf(StandbyPage.Clock, StandbyPage.Notifications),
            UserSettings(showMusic = true, showCalendar = false, showNotifications = false) to
                listOf(StandbyPage.Clock, StandbyPage.Music),
            UserSettings(showMusic = false, showCalendar = true, showNotifications = false) to
                listOf(StandbyPage.Clock, StandbyPage.Calendar),
            UserSettings(showMusic = true, showCalendar = true, showNotifications = false) to
                listOf(StandbyPage.Clock, StandbyPage.Music, StandbyPage.Calendar),
            UserSettings(showMusic = true, showCalendar = false, showNotifications = true) to
                listOf(StandbyPage.Clock, StandbyPage.Music, StandbyPage.Notifications),
            UserSettings(showMusic = false, showCalendar = true, showNotifications = true) to
                listOf(StandbyPage.Clock, StandbyPage.Calendar, StandbyPage.Notifications),
            UserSettings(showMusic = true, showCalendar = true, showNotifications = true) to
                listOf(StandbyPage.Clock, StandbyPage.Music, StandbyPage.Calendar, StandbyPage.Notifications),
        )

        cases.forEachIndexed { index, (settings, expected) ->
            assertEquals("Case $index", expected, visiblePages(settings))
        }
    }
}
