package dev.standby.presentation.standby

import dev.standby.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisiblePagesTest {

    @Test
    fun visiblePages_matchesExplicitCasesInProductOrder() {
        val cases = listOf(
            UserSettings(showWidgets = false, showMusic = false, showCalendar = false, showNotifications = false) to
                listOf(StandbyPage.Clock),
            UserSettings(showWidgets = true, showMusic = false, showCalendar = false, showNotifications = false) to
                listOf(StandbyPage.Widgets, StandbyPage.Clock),
            UserSettings(showWidgets = false, showMusic = false, showCalendar = false, showNotifications = true) to
                listOf(StandbyPage.Clock, StandbyPage.Notifications),
            UserSettings(showWidgets = false, showMusic = true, showCalendar = false, showNotifications = false) to
                listOf(StandbyPage.Clock, StandbyPage.Music),
            UserSettings(showWidgets = false, showMusic = false, showCalendar = true, showNotifications = false) to
                listOf(StandbyPage.Clock, StandbyPage.Calendar),
            UserSettings(showWidgets = true, showMusic = true, showCalendar = true, showNotifications = false) to
                listOf(StandbyPage.Widgets, StandbyPage.Clock, StandbyPage.Music, StandbyPage.Calendar),
            UserSettings(showWidgets = true, showMusic = true, showCalendar = false, showNotifications = true) to
                listOf(StandbyPage.Widgets, StandbyPage.Clock, StandbyPage.Music, StandbyPage.Notifications),
            UserSettings(showWidgets = false, showMusic = false, showCalendar = true, showNotifications = true) to
                listOf(StandbyPage.Clock, StandbyPage.Calendar, StandbyPage.Notifications),
            UserSettings(showWidgets = true, showMusic = true, showCalendar = true, showNotifications = true) to
                listOf(
                    StandbyPage.Widgets,
                    StandbyPage.Clock,
                    StandbyPage.Music,
                    StandbyPage.Calendar,
                    StandbyPage.Notifications,
                ),
        )

        cases.forEachIndexed { index, (settings, expected) ->
            assertEquals("Case $index", expected, visiblePages(settings))
        }
    }

    @Test
    fun initialPageIndex_alwaysSelectsClock() {
        val withWidgets = visiblePages(UserSettings(showWidgets = true, showMusic = true))
        val withoutWidgets = visiblePages(UserSettings(showWidgets = false, showMusic = true))

        assertEquals(StandbyPage.Widgets, withWidgets.first())
        assertEquals(1, initialPageIndex(withWidgets))
        assertEquals(StandbyPage.Clock, withWidgets[initialPageIndex(withWidgets)])

        assertEquals(0, initialPageIndex(withoutWidgets))
        assertEquals(StandbyPage.Clock, withoutWidgets[initialPageIndex(withoutWidgets)])
    }

    @Test
    fun photos_sitsBetweenClockAndMusic() {
        val withPhotos = visiblePages(
            UserSettings(showWidgets = true, showPhotos = true, showMusic = true),
        )
        assertEquals(
            listOf(StandbyPage.Widgets, StandbyPage.Clock, StandbyPage.Photos, StandbyPage.Music),
            withPhotos,
        )
        assertEquals(StandbyPage.Clock, withPhotos[initialPageIndex(withPhotos)])

        val withoutPhotos = visiblePages(
            UserSettings(showWidgets = true, showPhotos = false, showMusic = true),
        )
        assertEquals(
            listOf(StandbyPage.Widgets, StandbyPage.Clock, StandbyPage.Music),
            withoutPhotos,
        )
        assertEquals(StandbyPage.Clock, withoutPhotos[initialPageIndex(withoutPhotos)])
    }

    @Test
    fun isPageVisible_showsCurrentAndTargetWhenNotBlanked() {
        assertTrue(isPageVisible(current = 1, target = 1, index = 1, screenBlanked = false))
        assertFalse(isPageVisible(current = 1, target = 1, index = 0, screenBlanked = false))
        assertFalse(isPageVisible(current = 1, target = 1, index = 2, screenBlanked = false))

        // While swiping from page 1 toward page 2, both current and target are visible.
        assertTrue(isPageVisible(current = 1, target = 2, index = 1, screenBlanked = false))
        assertTrue(isPageVisible(current = 1, target = 2, index = 2, screenBlanked = false))
        assertFalse(isPageVisible(current = 1, target = 2, index = 0, screenBlanked = false))
    }

    @Test
    fun isPageVisible_hidesAllPagesWhenScreenBlanked() {
        assertFalse(isPageVisible(current = 1, target = 1, index = 1, screenBlanked = true))
        assertFalse(isPageVisible(current = 1, target = 2, index = 1, screenBlanked = true))
        assertFalse(isPageVisible(current = 1, target = 2, index = 2, screenBlanked = true))
        assertFalse(isPageVisible(current = 1, target = 2, index = 0, screenBlanked = true))
    }

    @Test
    fun isPageVisible_returnsFalseForNegativeIndex() {
        assertFalse(isPageVisible(current = 0, target = 0, index = -1, screenBlanked = false))
        assertFalse(isPageVisible(current = -1, target = -1, index = -1, screenBlanked = false))
    }
}
