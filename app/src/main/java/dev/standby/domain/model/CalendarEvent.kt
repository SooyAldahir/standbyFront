package dev.standby.domain.model

import java.time.Instant

data class CalendarEvent(
    val id: Long,
    val title: String,
    val start: Instant,
    val end: Instant?,
    val allDay: Boolean,
    val colorArgb: Int?,
)
