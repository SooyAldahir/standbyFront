package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CalendarEventMapperTest {

    @Test
    fun keepsAllDayIntervalAndFiltersCancelledOrInvisibleRows() {
        val start = Instant.parse("2026-12-16T00:00:00Z")
        val zoneId = ZoneId.of("America/Mexico_City")
        val events = mapCalendarInstances(
            listOf(
                CalendarInstanceValues(
                    1L,
                    "Día libre",
                    start.toEpochMilli(),
                    start.plusSeconds(86_400).toEpochMilli(),
                    true,
                    7,
                    startDay = 2_461_391,
                    endDay = 2_461_392,
                ),
                CalendarInstanceValues(2L, "Cancelado", 0L, 1L, false, null, isCancelled = true),
                CalendarInstanceValues(3L, "Oculto", 0L, 1L, false, null, isVisible = false),
            ),
            zoneId = zoneId,
        )

        assertEquals(1, events.size)
        assertTrue(events.single().allDay)
        assertEquals(LocalDate.of(2026, 12, 16), events.single().start.atZone(zoneId).toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 17), events.single().end!!.atZone(zoneId).toLocalDate())
    }

    @Test
    fun preservesMultiDayDurationAndAbsoluteInstantAcrossTimeZones() {
        val begin = Instant.parse("2026-12-16T06:30:00Z")
        val end = Instant.parse("2026-12-18T08:00:00Z")
        val event = mapCalendarInstances(
            listOf(CalendarInstanceValues(4L, "Viaje", begin.toEpochMilli(), end.toEpochMilli(), false, null)),
            zoneId = ZoneId.of("America/Mexico_City"),
        ).single()

        assertEquals(begin, event.start)
        assertEquals(end, event.end)
        assertEquals(LocalDate.of(2026, 12, 16), event.start.atZone(ZoneId.of("America/Mexico_City")).toLocalDate())
        assertTrue(event.end!!.isAfter(event.start))
    }
}
