package dev.standby.presentation.standby.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class ClockFormatTest {

    @Test
    fun format24Hour_padsHours() {
        assertEquals("07:05", formatClockTime(LocalTime.of(7, 5), use24Hour = true))
        assertEquals("23:59", formatClockTime(LocalTime.of(23, 59), use24Hour = true))
        assertEquals("00:00", formatClockTime(LocalTime.MIDNIGHT, use24Hour = true))
    }

    @Test
    fun format12Hour_hasNoLeadingZeroAndNoPeriod() {
        assertEquals("7:05", formatClockTime(LocalTime.of(7, 5), use24Hour = false))
        assertEquals("11:59", formatClockTime(LocalTime.of(23, 59), use24Hour = false))
        assertEquals("12:00", formatClockTime(LocalTime.MIDNIGHT, use24Hour = false))
        assertEquals("12:30", formatClockTime(LocalTime.NOON.plusMinutes(30), use24Hour = false))
    }

    @Test
    fun formatDateAndWeekday_usesSpanishLocale() {
        val date = LocalDate.of(2026, 11, 22)

        assertEquals("domingo", formatWeekday(date, Locale.forLanguageTag("es")))
        assertEquals("22 de noviembre", formatCalendarDate(date, Locale.forLanguageTag("es")))
    }

    @Test
    fun formatDateAndWeekday_usesUsLocale() {
        val date = LocalDate.of(2026, 11, 22)

        assertEquals("Sunday", formatWeekday(date, Locale.US))
        assertEquals("November 22", formatCalendarDate(date, Locale.US))
    }

    @Test
    fun formatClockPeriod_usesLocalizedSpanishAmAndPm() {
        val locale = Locale.forLanguageTag("es")
        val morning = formatClockPeriod(LocalTime.of(9, 15), locale).replace('\u00a0', ' ')
        val evening = formatClockPeriod(LocalTime.of(21, 15), locale).replace('\u00a0', ' ')

        assertEquals("a. m.", morning)
        assertEquals("p. m.", evening)
        assertNotEquals(morning, evening)
    }

    @Test
    fun formatClockPeriod_usesUsAmAndPm() {
        assertEquals("AM", formatClockPeriod(LocalTime.of(9, 15), Locale.US))
        assertEquals("PM", formatClockPeriod(LocalTime.of(21, 15), Locale.US))
    }
}
