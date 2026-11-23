package dev.standby.presentation.standby.clock

import java.time.LocalTime
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.time.chrono.IsoChronology
import java.util.Locale

/** Time without AM/PM marker: Standby shows the period separately (or not at all). */
fun formatClockTime(
    time: LocalTime,
    use24Hour: Boolean,
    locale: Locale = Locale.getDefault(),
): String = time.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm", locale))

/** Locale-aware day period for the small marker beside a 12-hour clock. */
fun formatClockPeriod(time: LocalTime, locale: Locale): String =
    time.format(DateTimeFormatter.ofPattern("a", locale))

fun formatWeekday(date: LocalDate, locale: Locale): String =
    date.format(DateTimeFormatter.ofPattern("EEEE", locale))

/** A compact long-style date without the year, preserving the locale's field order. */
fun formatCalendarDate(date: LocalDate, locale: Locale): String {
    val localizedPattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        FormatStyle.LONG,
        null,
        IsoChronology.INSTANCE,
        locale,
    )
    val pattern = localizedPattern
        .replace(Regex("\\s+'de'\\s+[yYuU]+$"), "")
        .replace(Regex(",?\\s+[yYuU]+$"), "")
        .trimEnd()
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

fun formatMonthYear(date: LocalDate, locale: Locale): String =
    date.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
