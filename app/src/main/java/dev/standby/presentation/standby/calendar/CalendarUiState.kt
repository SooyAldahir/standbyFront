package dev.standby.presentation.standby.calendar

import dev.standby.domain.model.CalendarEvent

data class CalendarUiState(val upcomingEvents: List<CalendarEvent>)
