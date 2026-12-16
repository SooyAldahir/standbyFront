package dev.standby.domain

import dev.standby.domain.model.ClockStyle
import kotlin.math.PI
import kotlin.math.sin

/**
 * Clock styles cycled by vertical swipe on the Standby Clock page.
 * [ClockStyle.Night] is intentionally excluded because night mode is managed automatically
 * via ambient light or explicitly in settings.
 */
val CYCLABLE_CLOCK_STYLES: List<ClockStyle> = listOf(
    ClockStyle.Minimal,
    ClockStyle.Bold,
    ClockStyle.Elegant,
    ClockStyle.DateFocused,
    ClockStyle.Solar,
    ClockStyle.Float,
)

fun isCyclableClockStyle(style: ClockStyle): Boolean = style in CYCLABLE_CLOCK_STYLES

fun nextCyclableClockStyle(current: ClockStyle): ClockStyle {
    val index = CYCLABLE_CLOCK_STYLES.indexOf(current)
    if (index < 0) return CYCLABLE_CLOCK_STYLES.first()
    return CYCLABLE_CLOCK_STYLES[(index + 1) % CYCLABLE_CLOCK_STYLES.size]
}

fun previousCyclableClockStyle(current: ClockStyle): ClockStyle {
    val index = CYCLABLE_CLOCK_STYLES.indexOf(current)
    if (index < 0) return CYCLABLE_CLOCK_STYLES.last()
    return CYCLABLE_CLOCK_STYLES[(index - 1 + CYCLABLE_CLOCK_STYLES.size) % CYCLABLE_CLOCK_STYLES.size]
}

data class FloatDigitTransform(
    val offsetXDp: Float,
    val offsetYDp: Float,
    val rotationDegrees: Float,
) {
    companion object {
        val Still = FloatDigitTransform(0f, 0f, 0f)
    }
}

data class FloatDigitSlot(
    val key: String,
    val char: Char,
    val isColon: Boolean,
)

/**
 * Splits a formatted time string (e.g. "21:08" or "9:08") into stable slots aligned from the right
 * so transitioning from 1-digit to 2-digit hours (e.g. "9:59" -> "10:00") keeps the colon and
 * minute slots stable and animates only the digits that changed.
 */
fun splitFloatClockDigits(timeText: String): List<FloatDigitSlot> {
    val colonIndex = timeText.indexOf(':')
    if (colonIndex < 0) {
        return timeText.mapIndexed { index, ch ->
            FloatDigitSlot(key = "c$index", char = ch, isColon = false)
        }
    }
    val hours = timeText.substring(0, colonIndex)
    val minutes = timeText.substring(colonIndex + 1)
    return buildList(timeText.length) {
        hours.forEachIndexed { idx, ch ->
            val fromRight = hours.lastIndex - idx
            add(FloatDigitSlot(key = "h$fromRight", char = ch, isColon = false))
        }
        add(FloatDigitSlot(key = "colon", char = ':', isColon = true))
        minutes.forEachIndexed { idx, ch ->
            add(FloatDigitSlot(key = "m$idx", char = ch, isColon = false))
        }
    }
}

/**
 * Pure per-digit floating transform for the Float clock style.
 * Each digit drifts slowly with an 8-12 s cycle, staggered by slot index, using small
 * displacements and tilt angles to preserve legibility.
 */
fun computeFloatDigitTransform(
    slotIndex: Int,
    isColon: Boolean,
    elapsedSeconds: Float,
    reducedMotion: Boolean = false,
): FloatDigitTransform {
    if (reducedMotion || !elapsedSeconds.isFinite()) {
        return FloatDigitTransform.Still
    }
    val safeSlot = slotIndex.coerceAtLeast(0)
    // Distinct 8-12 s cycles per axis & slot so digits feel organically buoyant, never robotic.
    val periodX = 9.4 + (safeSlot % 3) * 0.9
    val periodY = 8.4 + ((safeSlot + 1) % 3) * 1.1
    val periodRot = 10.2 + ((safeSlot + 2) % 3) * 0.85

    val phaseX = safeSlot * 1.45
    val phaseY = safeSlot * 1.95 + 0.7
    val phaseRot = safeSlot * 1.2 + 1.3

    val ampX = if (isColon) 1.4f else 4.0f
    val ampY = if (isColon) 2.2f else 5.2f
    val ampRot = if (isColon) 1.1f else 2.8f

    val twoPi = 2.0 * PI
    val x = sin(twoPi * elapsedSeconds / periodX + phaseX).toFloat() * ampX
    val y = sin(twoPi * elapsedSeconds / periodY + phaseY).toFloat() * ampY
    val rot = sin(twoPi * elapsedSeconds / periodRot + phaseRot).toFloat() * ampRot

    return FloatDigitTransform(
        offsetXDp = x,
        offsetYDp = y,
        rotationDegrees = rot,
    )
}
