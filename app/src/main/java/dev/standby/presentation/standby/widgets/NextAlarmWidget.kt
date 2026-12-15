package dev.standby.presentation.standby.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.domain.NextAlarmDay
import dev.standby.domain.formatNextAlarmParts
import dev.standby.domain.model.NextAlarm
import java.time.ZoneId

data class NextAlarmWidgetState(
    val alarm: NextAlarm?,
    val nowMillis: Long,
    val use24Hour: Boolean,
)

@Composable
fun NextAlarmWidget(
    state: NextAlarmWidgetState,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val parts = formatNextAlarmParts(
        alarm = state.alarm,
        nowMillis = state.nowMillis,
        use24Hour = state.use24Hour,
        zoneId = ZoneId.systemDefault(),
        locale = locale,
    )
    val dayLabel = parts?.let {
        when (it.day) {
            NextAlarmDay.Today -> stringResource(R.string.widget_alarm_today)
            NextAlarmDay.Tomorrow -> stringResource(R.string.widget_alarm_tomorrow)
        }
    }
    val spokenTime = parts?.let {
        if (it.periodText != null) "${it.timeText} ${it.periodText}" else it.timeText
    }
    val description = if (dayLabel != null && spokenTime != null) {
        stringResource(R.string.widget_alarm_description, dayLabel, spokenTime)
    } else {
        stringResource(R.string.widget_alarm_description_empty)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 22.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_alarm),
                contentDescription = null,
                tint = secondaryColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = stringResource(R.string.widget_alarm_title),
                color = secondaryColor,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (parts != null && dayLabel != null) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = parts.timeText,
                        color = primaryColor,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 54.sp,
                            lineHeight = 56.sp,
                            fontWeight = FontWeight.Light,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (parts.periodText != null) {
                        Text(
                            text = parts.periodText,
                            color = secondaryColor,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = dayLabel,
                    color = secondaryColor,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
            }
        } else {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.widget_alarm_empty),
                    color = primaryColor.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.widget_alarm_empty_hint),
                    color = secondaryColor,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}
