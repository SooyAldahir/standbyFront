package dev.standby.presentation.standby.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.domain.model.CalendarEvent
import dev.standby.platform.calendar.CalendarPermissionStatus
import dev.standby.presentation.standby.clock.formatClockPeriod
import dev.standby.presentation.standby.clock.formatClockTime
import dev.standby.presentation.standby.clock.formatWeekday
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class CalendarWidgetState(
    val today: LocalDate,
    val upcomingEvents: List<CalendarEvent>,
    val permissionStatus: CalendarPermissionStatus,
    val use24Hour: Boolean,
)

@Composable
fun CalendarWidget(
    state: CalendarWidgetState,
    modifier: Modifier = Modifier,
    onRequestCalendarPermission: () -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val weekdayText = formatWeekday(state.today, locale)
    val weekdayHeader = weekdayText.uppercase(locale)

    val widgetDescription = when {
        state.permissionStatus != CalendarPermissionStatus.Granted ->
            stringResource(R.string.widget_calendar_description_no_permission)

        state.upcomingEvents.isEmpty() ->
            stringResource(
                R.string.widget_calendar_description_empty,
                weekdayText,
                state.today.dayOfMonth,
            )

        else ->
            pluralStringResource(
                R.plurals.widget_calendar_description_events,
                state.upcomingEvents.size,
                weekdayText,
                state.today.dayOfMonth,
                state.upcomingEvents.size,
                state.upcomingEvents.first().title,
            )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 22.dp)
            .semantics { contentDescription = widgetDescription },
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = weekdayHeader,
                color = secondaryColor,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.today.dayOfMonth.toString(),
                color = primaryColor,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 48.sp,
                    lineHeight = 52.sp,
                    fontWeight = FontWeight.Light,
                ),
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(10.dp))

        when {
            state.permissionStatus != CalendarPermissionStatus.Granted -> {
                val messageRes = if (state.permissionStatus == CalendarPermissionStatus.DeniedPermanently) {
                    R.string.calendar_permission_denied_permanently
                } else {
                    R.string.calendar_permission_denied
                }
                val actionRes = if (state.permissionStatus == CalendarPermissionStatus.DeniedPermanently) {
                    R.string.action_open_app_settings
                } else {
                    R.string.action_allow_calendar
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = stringResource(messageRes),
                        color = secondaryColor,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = onRequestCalendarPermission,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(
                            text = stringResource(actionRes),
                            color = primaryColor,
                        )
                    }
                }
            }

            state.upcomingEvents.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(R.string.widget_calendar_empty),
                        color = secondaryColor,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    state.upcomingEvents.take(3).forEach { event ->
                        CompactCalendarEventRow(
                            event = event,
                            today = state.today,
                            use24Hour = state.use24Hour,
                            locale = locale,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactCalendarEventRow(
    event: CalendarEvent,
    today: LocalDate,
    use24Hour: Boolean,
    locale: Locale,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val eventStart = event.start.atZone(ZoneId.systemDefault())
    val eventDate = eventStart.toLocalDate()
    val tomorrowLabel = stringResource(R.string.widget_calendar_tomorrow)
    val allDayLabel = stringResource(R.string.calendar_all_day)

    val timeLabel = if (event.allDay) {
        allDayLabel
    } else if (use24Hour) {
        formatClockTime(eventStart.toLocalTime(), use24Hour = true, locale = locale)
    } else {
        val base = formatClockTime(eventStart.toLocalTime(), use24Hour = false, locale = locale)
        val period = formatClockPeriod(eventStart.toLocalTime(), locale)
        "$base $period"
    }
    val subtitle = if (eventDate.isAfter(today)) {
        "$tomorrowLabel · $timeLabel"
    } else {
        timeLabel
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .background(primaryColor.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.title,
                color = primaryColor,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = secondaryColor,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
