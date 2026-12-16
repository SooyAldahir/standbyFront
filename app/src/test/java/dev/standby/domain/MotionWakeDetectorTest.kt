package dev.standby.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class MotionWakeDetectorTest {

    @Test
    fun sensorNoise_neverWakes() {
        val detector = MotionWakeDetector()
        var now = 0L
        repeat(500) { i ->
            val noiseX = 0.05f * sin(i * 1.3).toFloat()
            val noiseY = 0.05f * sin(i * 2.1 + 0.5).toFloat()
            val noiseZ = 0.05f * sin(i * 3.7 + 1.1).toFloat()
            val woke = detector.onSample(
                x = noiseX,
                y = noiseY,
                z = 9.81f + noiseZ,
                nowMillis = now,
            )
            assertFalse("Unexpected wake at sample $i", woke)
            now += 200L
        }
    }

    @Test
    fun tapOnTable_wakes() {
        val detector = MotionWakeDetector()
        var now = 0L
        repeat(20) {
            assertFalse(detector.onSample(0f, 0f, 9.81f, nowMillis = now))
            now += 200L
        }

        // First sample above threshold does not wake yet.
        assertFalse(detector.onSample(0f, 0f, 11.0f, nowMillis = now))
        now += 200L

        // Second consecutive sample above threshold wakes.
        assertTrue(detector.onSample(0f, 0f, 11.0f, nowMillis = now))
    }

    @Test
    fun singleSpike_doesNotWake() {
        val detector = MotionWakeDetector()
        var now = 0L
        repeat(20) {
            assertFalse(detector.onSample(0f, 0f, 9.81f, nowMillis = now))
            now += 200L
        }

        assertFalse(detector.onSample(0f, 0f, 11.5f, nowMillis = now))
        now += 200L
        assertFalse(detector.onSample(0f, 0f, 9.81f, nowMillis = now))
        now += 200L
        assertFalse(detector.onSample(0f, 0f, 9.81f, nowMillis = now))
    }

    @Test
    fun cooldown_suppressesRepeatedWake() {
        val detector = MotionWakeDetector()
        var now = 0L
        repeat(20) {
            assertFalse(detector.onSample(0f, 0f, 9.81f, nowMillis = now))
            now += 200L
        }

        // Trigger initial wake at t = 4_200.
        assertFalse(detector.onSample(0f, 0f, 11.0f, nowMillis = now))
        now += 200L
        val wakeTime = now
        assertTrue(detector.onSample(0f, 0f, 11.0f, nowMillis = wakeTime))

        // Strong motion within 1_000 ms cooldown must be suppressed.
        assertFalse(detector.onSample(0f, 0f, 13.0f, nowMillis = wakeTime + 100L))
        assertFalse(detector.onSample(0f, 0f, 13.0f, nowMillis = wakeTime + 200L))

        // Settle back to rest while still inside cooldown.
        var settleTime = wakeTime + 300L
        while (settleTime < wakeTime + 1_000L) {
            assertFalse(detector.onSample(0f, 0f, 9.81f, nowMillis = settleTime))
            settleTime += 100L
        }

        // Once cooldown has elapsed (>= 1_000 ms), two samples above threshold wake again.
        assertFalse(detector.onSample(0f, 0f, 11.5f, nowMillis = wakeTime + 1_000L))
        assertTrue(detector.onSample(0f, 0f, 11.5f, nowMillis = wakeTime + 1_100L))
    }
}
