package dev.standby.domain

import dev.standby.domain.model.NextAlarm
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

const val NEXT_ALARM_WINDOW_MILLIS: Long = 24L * 60L * 60L * 1_000L

/** Returns `true` only when [alarm] is scheduled strictly in the future within the next 24 hours. */
fun shouldShowNextAlarm(alarm: NextAlarm?, nowMillis: Long): Boolean {
    if (alarm == null) return false
    val deltaMillis = alarm.triggerAtMillis - nowMillis
    return deltaMillis in 1L..NEXT_ALARM_WINDOW_MILLIS
}

enum class NextAlarmDay { Today, Tomorrow }

data class FormattedNextAlarmParts(
    val timeText: String,
    val periodText: String?,
    val day: NextAlarmDay,
)

/**
 * Formats [alarm] into structured time and relative day components when it falls within
 * the next 24 hours, or returns `null` if no upcoming alarm should be shown.
 */
fun formatNextAlarmParts(
    alarm: NextAlarm?,
    nowMillis: Long,
    use24Hour: Boolean,
    zoneId: ZoneId,
    locale: Locale,
): FormattedNextAlarmParts? {
    if (!shouldShowNextAlarm(alarm, nowMillis)) return null
    val triggerAtMillis = requireNotNull(alarm).triggerAtMillis
    val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val alarmDateTime = Instant.ofEpochMilli(triggerAtMillis).atZone(zoneId)
    val alarmDate = alarmDateTime.toLocalDate()
    val timeText = alarmDateTime.format(
        DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm", locale),
    )
    val periodText = if (use24Hour) {
        null
    } else {
        alarmDateTime.format(DateTimeFormatter.ofPattern("a", locale))
    }
    val day = if (alarmDate == nowDate) NextAlarmDay.Today else NextAlarmDay.Tomorrow
    return FormattedNextAlarmParts(
        timeText = timeText,
        periodText = periodText,
        day = day,
    )
}

/**
 * Formats [alarm] for display beneath the clock date when it falls within the next 24 hours,
 * or returns `null` if it should remain hidden.
 */
fun formatNextAlarm(
    alarm: NextAlarm?,
    nowMillis: Long,
    use24Hour: Boolean,
    zoneId: ZoneId,
    locale: Locale,
    tomorrowLabel: String,
): String? {
    if (!shouldShowNextAlarm(alarm, nowMillis)) return null
    val triggerAtMillis = requireNotNull(alarm).triggerAtMillis
    val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val alarmDateTime = Instant.ofEpochMilli(triggerAtMillis).atZone(zoneId)
    val alarmDate = alarmDateTime.toLocalDate()
    val timePattern = if (use24Hour) "HH:mm" else "h:mm a"
    val timeText = alarmDateTime.format(DateTimeFormatter.ofPattern(timePattern, locale))
    return when {
        alarmDate == nowDate -> timeText
        alarmDate == nowDate.plusDays(1) -> "$tomorrowLabel $timeText"
        else -> {
            val weekday = alarmDateTime.format(DateTimeFormatter.ofPattern("EEE", locale))
            "$weekday $timeText"
        }
    }
}
