package dev.standby.presentation.standby.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.domain.model.CalendarEvent
import dev.standby.platform.calendar.CalendarPermissionStatus
import dev.standby.presentation.standby.rememberCurrentDateTime
import dev.standby.presentation.standby.clock.formatMonthYear
import dev.standby.presentation.standby.clock.formatWeekday
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRed
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun CalendarView(
    state: CalendarUiState,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    onRequestCalendarPermission: () -> Unit = {},
) {
    if (state.permissionStatus != CalendarPermissionStatus.Granted) {
        CalendarPermissionRequiredView(state.permissionStatus, onRequestCalendarPermission, modifier)
        return
    }

    val now = rememberCurrentDateTime(isVisible)
    val nowInstant = now.atZone(ZoneId.systemDefault()).toInstant()
    val events = state.upcomingEvents.asSequence()
        .filter { event -> (event.end ?: event.start).isAfter(nowInstant) }
        .sortedBy(CalendarEvent::start)
        .take(4)
        .toList()

    if (events.isEmpty()) {
        EmptyCalendarView(modifier)
        return
    }

    val today = now.toLocalDate()
    val locale = LocalConfiguration.current.locales[0]
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 34.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TodayBlock(
                today = today,
                locale = locale,
                modifier = Modifier.weight(0.8f),
            )
            Spacer(Modifier.width(54.dp))
            Column(
                modifier = Modifier.weight(1.6f),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                key(events.first().id) {
                    EventRow(event = events.first(), highlighted = true, today = today, locale = locale)
                }
                events.drop(1).take(3).forEach { event ->
                    key(event.id) {
                        EventRow(event = event, highlighted = false, today = today, locale = locale)
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayBlock(today: LocalDate, locale: Locale, modifier: Modifier = Modifier) {
    val secondaryColor = MaterialTheme.colorScheme.secondary
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.calendar_today),
            color = secondaryColor,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            modifier = Modifier.padding(top = 5.dp),
            text = formatWeekday(today, locale),
            color = secondaryColor,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            modifier = Modifier.padding(top = 1.dp),
            text = today.dayOfMonth.toString(),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp),
            maxLines = 1,
        )
        Text(
            modifier = Modifier.padding(top = 2.dp),
            text = formatMonthYear(today, locale),
            color = secondaryColor,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EventRow(event: CalendarEvent, highlighted: Boolean, today: LocalDate, locale: Locale) {
    val isNightMode = LocalStandbyNightMode.current
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val eventColor by animateColorAsState(
        targetValue = if (isNightMode) NightRed else (event.colorArgb?.let { Color(it) } ?: secondaryColor),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "calendarEventColor",
    )
    val eventStart = event.start.atZone(ZoneId.systemDefault())
    val eventDate = eventStart.toLocalDate()
    val eventTime = if (event.allDay) {
        stringResource(R.string.calendar_all_day)
    } else {
        eventStart.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }
    val datePrefix = if (eventDate != today) {
        eventDate.format(DateTimeFormatter.ofPattern("EEE d MMM", locale)) + " · "
    } else {
        ""
    }

    Column {
        Text(
            text = datePrefix + eventTime,
            color = if (highlighted) MaterialTheme.colorScheme.primary else secondaryColor,
            style = if (highlighted) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            maxLines = 1,
        )
        Row(
            modifier = Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (highlighted) 9.dp else 7.dp)
                    .background(eventColor, CircleShape),
            )
            Spacer(Modifier.width(11.dp))
            Text(
                text = event.title,
                color = if (highlighted) MaterialTheme.colorScheme.primary else secondaryColor,
                style = if (highlighted) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyCalendarView(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.calendar_empty_title),
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun CalendarPermissionRequiredView(
    status: CalendarPermissionStatus,
    onRequestCalendarPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val message = if (status == CalendarPermissionStatus.DeniedPermanently) {
        R.string.calendar_permission_denied_permanently
    } else {
        R.string.calendar_permission_denied
    }
    val action = if (status == CalendarPermissionStatus.DeniedPermanently) {
        R.string.action_open_app_settings
    } else {
        R.string.action_allow_calendar
    }
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(message),
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(onClick = onRequestCalendarPermission, modifier = Modifier.padding(top = 4.dp)) {
            Text(stringResource(action))
        }
    }
}
