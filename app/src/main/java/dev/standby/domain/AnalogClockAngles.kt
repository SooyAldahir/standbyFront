package dev.standby.domain

data class AnalogClockAngles(
    val hourDegrees: Float,
    val minuteDegrees: Float,
    val secondDegrees: Float,
)

/** Computes clockwise angles in degrees from 12 o'clock (0..360). */
fun computeAnalogClockAngles(
    hour: Int,
    minute: Int,
    second: Int,
    includeSeconds: Boolean,
): AnalogClockAngles {
    val safeMinute = minute.coerceIn(0, 59)
    val safeSecond = if (includeSeconds) second.coerceIn(0, 59) else 0
    val normalizedHour = ((hour % 12) + 12) % 12
    val minuteProgress = safeMinute + safeSecond / 60f
    val hourProgress = normalizedHour + minuteProgress / 60f
    return AnalogClockAngles(
        hourDegrees = (hourProgress * 30f) % 360f,
        minuteDegrees = (minuteProgress * 6f) % 360f,
        secondDegrees = (safeSecond * 6f) % 360f,
    )
}
