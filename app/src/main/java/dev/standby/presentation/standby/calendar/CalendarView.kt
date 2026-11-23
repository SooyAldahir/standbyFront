package dev.standby.presentation.standby.calendar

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
import androidx.compose.runtime.Composable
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
import dev.standby.presentation.standby.rememberCurrentDateTime
import dev.standby.presentation.standby.clock.formatMonthYear
import dev.standby.presentation.standby.clock.formatWeekday
import dev.standby.presentation.theme.TextPrimary
import dev.standby.presentation.theme.TextSecondary
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun CalendarView(state: CalendarUiState, isVisible: Boolean, modifier: Modifier = Modifier) {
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
                    EventRow(event = events.first(), highlighted = true, locale = locale)
                }
                events.drop(1).take(3).forEach { event ->
                    key(event.id) {
                        EventRow(event = event, highlighted = false, locale = locale)
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayBlock(today: LocalDate, locale: Locale, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.calendar_today),
            color = TextSecondary,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            modifier = Modifier.padding(top = 5.dp),
            text = formatWeekday(today, locale),
            color = TextSecondary,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            modifier = Modifier.padding(top = 1.dp),
            text = today.dayOfMonth.toString(),
            color = TextPrimary,
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp),
            maxLines = 1,
        )
        Text(
            modifier = Modifier.padding(top = 2.dp),
            text = formatMonthYear(today, locale),
            color = TextSecondary,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EventRow(event: CalendarEvent, highlighted: Boolean, locale: Locale) {
    val eventColor = event.colorArgb?.let { Color(it) } ?: TextSecondary
    val eventTime = if (event.allDay) {
        stringResource(R.string.calendar_all_day)
    } else {
        event.start.atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }

    Column {
        Text(
            text = eventTime,
            color = if (highlighted) TextPrimary else TextSecondary,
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
                color = if (highlighted) TextPrimary else TextSecondary,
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
            color = TextSecondary,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
