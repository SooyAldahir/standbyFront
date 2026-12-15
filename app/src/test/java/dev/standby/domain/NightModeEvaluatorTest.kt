package dev.standby.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NightModeEvaluatorTest {

    private fun TestScope.evaluator(): NightModeEvaluator = NightModeEvaluator(
        nowMillis = { testScheduler.currentTime },
    )

    @Test
    fun startsInactiveAndActivatesAfterDarkWindow() = runTest {
        val light = MutableStateFlow<AmbientLightReading>(AmbientLightReading.Sample(1.5f))
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }

        runCurrent()
        assertEquals(listOf(false), values)

        advanceTimeBy(4_999)
        runCurrent()
        assertFalse(values.last())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun briefDarkDipDoesNotActivate() = runTest {
        val light = MutableStateFlow<AmbientLightReading>(AmbientLightReading.Sample(100f))
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }
        runCurrent()

        light.value = AmbientLightReading.Sample(0.5f)
        runCurrent()
        advanceTimeBy(3_000)
        runCurrent()
        assertFalse(values.last())

        light.value = AmbientLightReading.Sample(40f)
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf(false), values)
        job.cancel()
    }

    @Test
    fun hysteresisBandPreventsFlickering() = runTest {
        val light = MutableStateFlow<AmbientLightReading>(AmbientLightReading.Sample(10f))
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(15_000)
        runCurrent()
        assertEquals(listOf(false), values)

        // Enter night mode in darkness.
        light.value = AmbientLightReading.Sample(0.5f)
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf(false, true), values)

        // Light rises into the 3..15 lux hysteresis band: must stay in night mode.
        light.value = AmbientLightReading.Sample(10f)
        runCurrent()
        advanceTimeBy(30_000)
        runCurrent()
        assertTrue(values.last())
        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun exitsNightModeAfterBrightWindowOnSingleOnChangeReading() = runTest {
        val light = MutableStateFlow<AmbientLightReading>(AmbientLightReading.Sample(1f))
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertTrue(values.last())

        // Single on-change bright sample (25 lux): filter crosses 15 lux and holds for 3 s.
        light.value = AmbientLightReading.Sample(25f)
        runCurrent()
        advanceTimeBy(3_000)
        runCurrent()
        assertTrue(values.last())

        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(false, true, false), values)
        job.cancel()
    }

    @Test
    fun briefBrightFlashDoesNotExitNightMode() = runTest {
        val light = MutableStateFlow<AmbientLightReading>(AmbientLightReading.Sample(1f))
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertTrue(values.last())

        light.value = AmbientLightReading.Sample(80f)
        runCurrent()
        advanceTimeBy(500)
        runCurrent()
        light.value = AmbientLightReading.Sample(1f)
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()

        assertTrue(values.last())
        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun brightToDarkSingleOnChangeEventConvergesAndActivates() = runTest {
        val light = MutableStateFlow<AmbientLightReading>(AmbientLightReading.Sample(100f))
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }
        runCurrent()
        assertFalse(values.last())

        // Lights turn off; sensor reports 0 lux once and stays quiet.
        light.value = AmbientLightReading.Sample(0f)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertFalse(values.last())

        // Filter decay (~1.75 s from 100 -> 3 lux) + 5 s dark window = ~6.75 s.
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun noisySamplesBelowEnterThresholdDoNotResetCountdown() = runTest {
        val light = MutableSharedFlow<AmbientLightReading>(replay = 1)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }

        light.emit(AmbientLightReading.Sample(0.5f))
        runCurrent()
        advanceTimeBy(1_500)
        light.emit(AmbientLightReading.Sample(1.8f))
        runCurrent()
        advanceTimeBy(1_500)
        light.emit(AmbientLightReading.Sample(0.9f))
        runCurrent()
        advanceTimeBy(1_999)
        runCurrent()
        assertFalse(values.last())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun unavailableSensorStaysInactiveAndResetsActiveNightMode() = runTest {
        val light = MutableStateFlow<AmbientLightReading>(AmbientLightReading.Unavailable)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf(false), values)

        light.value = AmbientLightReading.Sample(0f)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(listOf(false, true), values)

        light.value = AmbientLightReading.Unavailable
        runCurrent()
        assertEquals(listOf(false, true, false), values)
        job.cancel()
    }

    @Test
    fun nonFiniteReadingsAreIgnoredWithoutCancelingCountdown() = runTest {
        val light = MutableSharedFlow<AmbientLightReading>(replay = 1)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            evaluator().evaluate(light).collect { values.add(it) }
        }

        light.emit(AmbientLightReading.Sample(1f))
        runCurrent()
        advanceTimeBy(2_500)
        light.emit(AmbientLightReading.Sample(Float.NaN))
        light.emit(AmbientLightReading.Sample(Float.POSITIVE_INFINITY))
        runCurrent()
        advanceTimeBy(2_500)
        runCurrent()

        assertEquals(listOf(false, true), values)
        job.cancel()
    }
}
