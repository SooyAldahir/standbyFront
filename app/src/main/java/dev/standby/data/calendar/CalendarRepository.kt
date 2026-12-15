package dev.standby.data.calendar

import dev.standby.domain.mapCalendarInstances
import dev.standby.platform.calendar.CalendarDataSource
import dev.standby.platform.calendar.CalendarPermissionState
import dev.standby.platform.calendar.CalendarPermissionStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class CalendarRepository(
    private val source: CalendarDataSource,
    private val permissionState: CalendarPermissionState,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    val upcomingEvents = permissionState.status
        .flatMapLatest { status ->
            if (status == CalendarPermissionStatus.Granted) source.observeInstances() else flowOf(emptyList())
        }
        .map { instances -> mapCalendarInstances(instances) }
}
