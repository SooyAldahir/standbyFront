package dev.standby.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StandbyConditionEvaluatorTest {
    @Test
    fun activationWaitsForStableLandscapeForFifteenHundredMillis() = runTest {
        val charging = MutableStateFlow(true)
        val orientation = MutableStateFlow(DeviceOrientation.LandscapeRight)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            StandbyConditionEvaluator().evaluate(charging, orientation).collect { values.add(it) }
        }

        runCurrent()
        assertEquals(listOf(false), values)
        advanceTimeBy(1_499)
        runCurrent()
        assertFalse(values.last())
        advanceTimeBy(1)
        runCurrent()

        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun eightHundredMillisecondLandscapeBlinkDoesNotActivate() = runTest {
        val charging = MutableStateFlow(true)
        val orientation = MutableStateFlow(DeviceOrientation.Portrait)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            StandbyConditionEvaluator().evaluate(charging, orientation).collect { values.add(it) }
        }
        runCurrent()

        orientation.value = DeviceOrientation.LandscapeRight
        runCurrent()
        advanceTimeBy(800)
        orientation.value = DeviceOrientation.Portrait
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()

        assertEquals(listOf(false), values)
        job.cancel()
    }

    @Test
    fun verticalForFiveHundredMillisDoesNotDeactivateButOneSecondDoes() = runTest {
        val charging = MutableStateFlow(true)
        val orientation = MutableStateFlow(DeviceOrientation.LandscapeRight)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            StandbyConditionEvaluator().evaluate(charging, orientation).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()
        assertTrue(values.last())

        orientation.value = DeviceOrientation.Portrait
        runCurrent()
        advanceTimeBy(500)
        runCurrent()
        assertTrue(values.last())
        advanceTimeBy(500)
        runCurrent()

        assertEquals(listOf(false, true, false), values)
        job.cancel()
    }

    @Test
    fun disconnectingPowerDeactivatesImmediately() = runTest {
        val charging = MutableStateFlow(true)
        val orientation = MutableStateFlow(DeviceOrientation.LandscapeRight)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            StandbyConditionEvaluator().evaluate(charging, orientation).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()

        charging.value = false
        runCurrent()

        assertEquals(listOf(false, true, false), values)
        job.cancel()
    }

    @Test
    fun flatAndUnknownOrientationsPreserveActiveState() = runTest {
        val charging = MutableStateFlow(true)
        val orientation = MutableStateFlow(DeviceOrientation.LandscapeRight)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            StandbyConditionEvaluator().evaluate(charging, orientation).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()

        orientation.value = DeviceOrientation.Flat
        runCurrent()
        orientation.value = DeviceOrientation.Unknown
        runCurrent()

        assertEquals(listOf(false, true), values)
        assertTrue(values.last())
        job.cancel()
    }

    @Test
    fun identicalSourceValuesDoNotEmitDuplicates() = runTest {
        val orientation = MutableStateFlow(DeviceOrientation.LandscapeRight)
        val values = mutableListOf<Boolean>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            StandbyConditionEvaluator().evaluate(flowOf(true, true, true), orientation).collect { values.add(it) }
        }
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()

        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun switchingLandscapeSidesDoesNotDeactivate() = runTest {
        val orientation = MutableStateFlow(DeviceOrientation.LandscapeRight)
        val conditions = mutableListOf<StandbyCondition>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            StandbyConditionEvaluator().evaluateCondition(flowOf(true), orientation).collect { conditions.add(it) }
        }
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()
        orientation.value = DeviceOrientation.LandscapeLeft
        runCurrent()

        assertEquals(
            listOf(
                StandbyCondition.Inactive,
                StandbyCondition(isActive = true, landscapeSide = DeviceOrientation.LandscapeRight),
                StandbyCondition(isActive = true, landscapeSide = DeviceOrientation.LandscapeLeft),
            ),
            conditions,
        )
        job.cancel()
    }
}
