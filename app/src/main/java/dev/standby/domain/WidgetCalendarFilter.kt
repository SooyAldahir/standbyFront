package dev.standby.domain

import dev.standby.domain.model.CalendarEvent
import java.time.Instant
import java.time.ZoneId

/**
 * Selects up to [maxCount] upcoming events occurring today or tomorrow.
 */
fun filterWidgetCalendarEvents(
    events: List<CalendarEvent>,
    now: Instant,
    zoneId: ZoneId,
    maxCount: Int = 3,
): List<CalendarEvent> {
    if (maxCount <= 0) return emptyList()
    val tomorrow = now.atZone(zoneId).toLocalDate().plusDays(1)
    return events
        .asSequence()
        .filter { event ->
            val endOrStart = event.end ?: event.start
            val startDate = event.start.atZone(zoneId).toLocalDate()
            endOrStart.isAfter(now) && !startDate.isAfter(tomorrow)
        }
        .sortedBy(CalendarEvent::start)
        .take(maxCount)
        .toList()
}
