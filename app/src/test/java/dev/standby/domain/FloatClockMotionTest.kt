package dev.standby.domain

import dev.standby.domain.model.ClockStyle
import dev.standby.platform.device.isAnimatorScaleDisabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FloatClockMotionTest {

    @Test
    fun cyclableClockStyles_containsExpectedOrderAndExcludesNight() {
        assertEquals(
            listOf(
                ClockStyle.Minimal,
                ClockStyle.Bold,
                ClockStyle.Elegant,
                ClockStyle.DateFocused,
                ClockStyle.Solar,
                ClockStyle.Float,
            ),
            CYCLABLE_CLOCK_STYLES,
        )
        assertFalse(isCyclableClockStyle(ClockStyle.Night))
        CYCLABLE_CLOCK_STYLES.forEach { style ->
            assertTrue(isCyclableClockStyle(style))
        }
    }

    @Test
    fun nextAndPreviousCyclableClockStyle_wrapAndFallbackFromNight() {
        assertEquals(ClockStyle.Bold, nextCyclableClockStyle(ClockStyle.Minimal))
        assertEquals(ClockStyle.Minimal, nextCyclableClockStyle(ClockStyle.Float))
        assertEquals(ClockStyle.Float, previousCyclableClockStyle(ClockStyle.Minimal))
        assertEquals(ClockStyle.Solar, previousCyclableClockStyle(ClockStyle.Float))

        assertEquals(ClockStyle.Minimal, nextCyclableClockStyle(ClockStyle.Night))
        assertEquals(ClockStyle.Float, previousCyclableClockStyle(ClockStyle.Night))
    }

    @Test
    fun splitFloatClockDigits_keepsStableKeysFromNineToTenHours() {
        val nine59 = splitFloatClockDigits("9:59")
        val ten00 = splitFloatClockDigits("10:00")

        assertEquals(listOf("h0", "colon", "m0", "m1"), nine59.map { it.key })
        assertEquals(listOf("h1", "h0", "colon", "m0", "m1"), ten00.map { it.key })
        assertTrue(nine59[1].isColon)
        assertTrue(ten00[2].isColon)
        assertFalse(ten00[0].isColon)
    }

    @Test
    fun computeFloatDigitTransform_returnsStillWhenReducedMotionOrNonFinite() {
        assertEquals(
            FloatDigitTransform.Still,
            computeFloatDigitTransform(slotIndex = 1, isColon = false, elapsedSeconds = 4.2f, reducedMotion = true),
        )
        assertEquals(
            FloatDigitTransform.Still,
            computeFloatDigitTransform(slotIndex = 0, isColon = false, elapsedSeconds = Float.NaN, reducedMotion = false),
        )
    }

    @Test
    fun computeFloatDigitTransform_staysWithinSmallSubtleBoundsAndStaggersDigits() {
        val firstDigitAtT = computeFloatDigitTransform(slotIndex = 0, isColon = false, elapsedSeconds = 3.5f)
        val secondDigitAtT = computeFloatDigitTransform(slotIndex = 1, isColon = false, elapsedSeconds = 3.5f)

        assertNotEquals(firstDigitAtT, secondDigitAtT)

        for (step in 0..240) {
            val t = step * 0.1f
            for (slot in 0..4) {
                val isColon = slot == 2
                val transform = computeFloatDigitTransform(slot, isColon, t)
                val maxX = if (isColon) 1.5f else 4.1f
                val maxY = if (isColon) 2.3f else 5.3f
                val maxRot = if (isColon) 1.2f else 2.9f
                assertTrue(abs(transform.offsetXDp) <= maxX)
                assertTrue(abs(transform.offsetYDp) <= maxY)
                assertTrue(abs(transform.rotationDegrees) <= maxRot)
            }
        }
    }

    @Test
    fun isAnimatorScaleDisabled_onlyTrueWhenZero() {
        assertTrue(isAnimatorScaleDisabled(0f))
        assertFalse(isAnimatorScaleDisabled(1f))
        assertFalse(isAnimatorScaleDisabled(0.5f))
        assertFalse(isAnimatorScaleDisabled(1.5f))
    }
}
