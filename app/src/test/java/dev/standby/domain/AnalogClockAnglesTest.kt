package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AnalogClockAnglesTest {

    @Test
    fun twelveOClock_allHandsPointToZero() {
        val angles = computeAnalogClockAngles(hour = 12, minute = 0, second = 0, includeSeconds = true)
        assertEquals(0f, angles.hourDegrees, 0.01f)
        assertEquals(0f, angles.minuteDegrees, 0.01f)
        assertEquals(0f, angles.secondDegrees, 0.01f)
    }

    @Test
    fun withoutSeconds_ignoresSecondComponent() {
        val angles = computeAnalogClockAngles(hour = 15, minute = 30, second = 45, includeSeconds = false)
        assertEquals(105f, angles.hourDegrees, 0.01f)
        assertEquals(180f, angles.minuteDegrees, 0.01f)
        assertEquals(0f, angles.secondDegrees, 0.01f)
    }

    @Test
    fun withSeconds_advancesMinuteAndSecondSmoothly() {
        val angles = computeAnalogClockAngles(hour = 6, minute = 15, second = 30, includeSeconds = true)
        assertEquals(187.75f, angles.hourDegrees, 0.01f)
        assertEquals(93f, angles.minuteDegrees, 0.01f)
        assertEquals(180f, angles.secondDegrees, 0.01f)
    }
}
