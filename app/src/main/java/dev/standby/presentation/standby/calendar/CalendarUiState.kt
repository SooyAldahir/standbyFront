package dev.standby.presentation.standby.calendar

import dev.standby.domain.model.CalendarEvent
import dev.standby.platform.calendar.CalendarPermissionStatus

data class CalendarUiState(
    val upcomingEvents: List<CalendarEvent>,
    val permissionStatus: CalendarPermissionStatus = CalendarPermissionStatus.Granted,
)
