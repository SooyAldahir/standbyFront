package dev.standby.domain

import dev.standby.domain.model.NextAlarm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class NextAlarmFormatterTest {

    private val utc = ZoneId.of("UTC")
    private val spanish = Locale.forLanguageTag("es")

    private fun epochMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(utc).toInstant().toEpochMilli()

    @Test
    fun nullPastAndImmediateAlarmsAreHidden() {
        val now = epochMillis(2026, 12, 15, 21, 0)

        assertFalse(shouldShowNextAlarm(null, now))
        assertFalse(shouldShowNextAlarm(NextAlarm(now - 60_000L), now))
        assertFalse(shouldShowNextAlarm(NextAlarm(now), now))
        assertNull(formatNextAlarm(null, now, true, utc, spanish, "mañana"))
        assertNull(formatNextAlarm(NextAlarm(now - 1L), now, true, utc, spanish, "mañana"))
    }

    @Test
    fun boundaryAt24HoursShowsUpToExactWindowAndHidesBeyond() {
        val now = epochMillis(2026, 12, 15, 21, 0)
        val exact24h = NextAlarm(now + NEXT_ALARM_WINDOW_MILLIS)
        val beyond24h = NextAlarm(now + NEXT_ALARM_WINDOW_MILLIS + 1L)

        assertTrue(shouldShowNextAlarm(NextAlarm(now + 1L), now))
        assertTrue(shouldShowNextAlarm(exact24h, now))
        assertFalse(shouldShowNextAlarm(beyond24h, now))
        assertEquals("mañana 21:00", formatNextAlarm(exact24h, now, true, utc, spanish, "mañana"))
        assertNull(formatNextAlarm(beyond24h, now, true, utc, spanish, "mañana"))
    }

    @Test
    fun sameDayAlarmOmitsTomorrowLabelIn24And12HourFormats() {
        val now = epochMillis(2026, 12, 15, 6, 30)
        val alarm = NextAlarm(epochMillis(2026, 12, 15, 7, 0))

        assertEquals("07:00", formatNextAlarm(alarm, now, use24Hour = true, utc, spanish, "mañana"))
        assertEquals(
            "7:00 a. m.",
            formatNextAlarm(alarm, now, use24Hour = false, utc, spanish, "mañana")
                ?.replace('\u00a0', ' '),
        )
        assertEquals("7:00 AM", formatNextAlarm(alarm, now, use24Hour = false, utc, Locale.US, "tomorrow"))
    }

    @Test
    fun nextDayAlarmWithin24HoursIncludesTomorrowLabel() {
        val now = epochMillis(2026, 12, 15, 21, 8)
        val alarm = NextAlarm(epochMillis(2026, 12, 16, 7, 0))

        assertEquals("mañana 07:00", formatNextAlarm(alarm, now, use24Hour = true, utc, spanish, "mañana"))
        assertEquals(
            "mañana 7:00 a. m.",
            formatNextAlarm(alarm, now, use24Hour = false, utc, spanish, "mañana")
                ?.replace('\u00a0', ' '),
        )
        assertEquals(
            "tomorrow 7:00 AM",
            formatNextAlarm(alarm, now, use24Hour = false, utc, Locale.US, "tomorrow"),
        )
    }

    @Test
    fun eveningAlarmTomorrowWithin24HoursRespectsPmAnd24Hour() {
        val now = epochMillis(2026, 12, 15, 21, 0)
        val alarm = NextAlarm(epochMillis(2026, 12, 16, 18, 45))

        assertEquals("mañana 18:45", formatNextAlarm(alarm, now, use24Hour = true, utc, spanish, "mañana"))
        assertEquals(
            "mañana 6:45 p. m.",
            formatNextAlarm(alarm, now, use24Hour = false, utc, spanish, "mañana")
                ?.replace('\u00a0', ' '),
        )
    }

    @Test
    fun formatNextAlarmParts_separatesTimePeriodAndRelativeDay() {
        val now = epochMillis(2026, 12, 15, 21, 0)
        val todayAlarm = NextAlarm(epochMillis(2026, 12, 15, 23, 30))
        val tomorrowAlarm = NextAlarm(epochMillis(2026, 12, 16, 7, 15))
        val farAlarm = NextAlarm(now + NEXT_ALARM_WINDOW_MILLIS + 1L)

        assertNull(formatNextAlarmParts(null, now, use24Hour = true, utc, spanish))
        assertNull(formatNextAlarmParts(farAlarm, now, use24Hour = true, utc, spanish))

        val today24 = formatNextAlarmParts(todayAlarm, now, use24Hour = true, utc, spanish)
        assertEquals(FormattedNextAlarmParts("23:30", null, NextAlarmDay.Today), today24)

        val tomorrow12 = formatNextAlarmParts(tomorrowAlarm, now, use24Hour = false, utc, Locale.US)
        assertEquals(FormattedNextAlarmParts("7:15", "AM", NextAlarmDay.Tomorrow), tomorrow12)
    }
}
