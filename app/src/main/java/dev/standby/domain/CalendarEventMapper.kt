package dev.standby.domain

import dev.standby.domain.model.CalendarEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Framework-free row returned by CalendarContract.Instances. Times are UTC epoch milliseconds. */
data class CalendarInstanceValues(
    val id: Long,
    val title: String?,
    val beginMillis: Long,
    val endMillis: Long?,
    val allDay: Boolean,
    val colorArgb: Int?,
    val isVisible: Boolean = true,
    val isCancelled: Boolean = false,
    val startDay: Int? = null,
    val endDay: Int? = null,
)

fun mapCalendarInstances(
    instances: List<CalendarInstanceValues>,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<CalendarEvent> =
    instances.asSequence()
        .filter { it.isVisible && !it.isCancelled }
        .filter { !it.title.isNullOrBlank() }
        .filter { it.endMillis == null || it.endMillis >= it.beginMillis }
        .map { instance ->
            CalendarEvent(
                id = instance.id,
                title = instance.title.orEmpty(),
                start = instance.localStart(zoneId),
                end = instance.localEnd(zoneId),
                allDay = instance.allDay,
                colorArgb = instance.colorArgb,
            )
        }
        .sortedBy(CalendarEvent::start)
        .toList()

private fun CalendarInstanceValues.localStart(zoneId: ZoneId): Instant =
    if (allDay && startDay != null) julianDayToDate(startDay).atStartOfDay(zoneId).toInstant()
    else Instant.ofEpochMilli(beginMillis)

private fun CalendarInstanceValues.localEnd(zoneId: ZoneId): Instant? =
    if (allDay && endDay != null) julianDayToDate(endDay).atStartOfDay(zoneId).toInstant()
    else endMillis?.let(Instant::ofEpochMilli)

private fun julianDayToDate(julianDay: Int): LocalDate =
    LocalDate.ofEpochDay(julianDay.toLong() - UNIX_EPOCH_JULIAN_DAY)

private const val UNIX_EPOCH_JULIAN_DAY = 2_440_588L
