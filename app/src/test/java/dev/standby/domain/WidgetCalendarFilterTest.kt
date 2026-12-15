package dev.standby.domain

import dev.standby.domain.model.CalendarEvent
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetCalendarFilterTest {

    private val utc = ZoneId.of("UTC")

    private fun instant(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(utc).toInstant()

    @Test
    fun keepsOnlyUpcomingEventsForTodayAndTomorrowSortedAndCapped() {
        val now = instant(day = 15, hour = 14)
        val events = listOf(
            CalendarEvent(1L, "Pasado", instant(15, 10), instant(15, 11), allDay = false, colorArgb = null),
            CalendarEvent(2L, "Pasado mañana", instant(17, 9), instant(17, 10), allDay = false, colorArgb = null),
            CalendarEvent(3L, "Mañana tarde", instant(16, 18), instant(16, 19), allDay = false, colorArgb = null),
            CalendarEvent(4L, "En curso", instant(15, 13), instant(15, 15), allDay = false, colorArgb = null),
            CalendarEvent(5L, "Hoy tarde", instant(15, 16), instant(15, 17), allDay = false, colorArgb = null),
            CalendarEvent(6L, "Mañana mañana", instant(16, 9), instant(16, 10), allDay = false, colorArgb = null),
        )

        val filtered = filterWidgetCalendarEvents(events, now, utc, maxCount = 3)
        assertEquals(listOf(4L, 5L, 6L), filtered.map(CalendarEvent::id))
    }
}
