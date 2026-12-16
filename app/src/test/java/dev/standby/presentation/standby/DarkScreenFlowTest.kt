package dev.standby.presentation.standby

import dev.standby.domain.model.LiveActivity
import dev.standby.domain.model.LiveActivityKind
import dev.standby.domain.model.LiveProgress
import dev.standby.platform.device.AccelerationSample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class DarkScreenFlowTest {

    @Test
    fun darkForAMinute_blanks() = runTest {
        val enabled = MutableStateFlow(true)
        val lux = MutableStateFlow(0.5f)
        val values = mutableListOf<Boolean>()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            darkScreenFlow(
                enabled = enabled,
                lux = lux,
                wakeEvents = emptyFlow(),
                motionFactory = { emptyFlow() },
                clock = { testScheduler.currentTime },
            ).collect { values.add(it) }
        }

        runCurrent()
        assertEquals(listOf(false), values)

        advanceTimeBy(59_999)
        runCurrent()
        assertFalse(values.last())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(false, true), values)
        job.cancel()
    }

    @Test
    fun motionWhileBlanked_peeks_thenReblanks() = runTest {
        val enabled = MutableStateFlow(true)
        val lux = MutableStateFlow(0.5f)
        val motion = MutableSharedFlow<AccelerationSample>(extraBufferCapacity = 16)
        val values = mutableListOf<Boolean>()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            darkScreenFlow(
                enabled = enabled,
                lux = lux,
                wakeEvents = emptyFlow(),
                motionFactory = { motion },
                clock = { testScheduler.currentTime },
            ).collect { values.add(it) }
        }

        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(listOf(false, true), values)

        // Stabilize gravity, then two samples above threshold wake the screen.
        motion.emit(AccelerationSample(0f, 0f, 9.81f, testScheduler.currentTime))
        advanceTimeBy(200)
        motion.emit(AccelerationSample(0f, 0f, 11.2f, testScheduler.currentTime))
        advanceTimeBy(200)
        motion.emit(AccelerationSample(0f, 0f, 11.2f, testScheduler.currentTime))
        runCurrent()
        assertEquals(listOf(false, true, false), values)

        // Remains awake for 10 s WakePeek, then re-blanks.
        advanceTimeBy(9_999)
        runCurrent()
        assertFalse(values.last())

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(false, true, false, true), values)
        job.cancel()
    }

    @Test
    fun motionNotCollectedWhileAwake() = runTest {
        val enabled = MutableStateFlow(true)
        val lux = MutableStateFlow(50f)
        val wakeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        var subscriptions = 0
        val motion = MutableSharedFlow<AccelerationSample>(extraBufferCapacity = 16)

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            darkScreenFlow(
                enabled = enabled,
                lux = lux,
                wakeEvents = wakeEvents,
                motionFactory = {
                    motion.onStart {
                        subscriptions++
                    }
                },
                clock = { testScheduler.currentTime },
            ).collect {}
        }

        runCurrent()
        advanceTimeBy(120_000)
        runCurrent()
        assertEquals(0, subscriptions)

        // Enter darkness, but still before 60 s -> still awake, motion not subscribed.
        lux.value = 0.5f
        runCurrent()
        advanceTimeBy(59_999)
        runCurrent()
        assertEquals(0, subscriptions)

        // At 60 s it blanks -> motion subscribes.
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, subscriptions)

        // Wake via touch -> motion unsubscribes while in WakePeek.
        wakeEvents.emit(Unit)
        runCurrent()
        assertEquals(0, motion.subscriptionCount.value)

        // After 10 s re-blanks -> motion subscribes again.
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(2, subscriptions)
        assertEquals(1, motion.subscriptionCount.value)
        job.cancel()
    }

    @Test
    fun disablingSetting_unblanks() = runTest {
        val enabled = MutableStateFlow(true)
        val lux = MutableStateFlow(0.5f)
        val motion = MutableSharedFlow<AccelerationSample>()
        val values = mutableListOf<Boolean>()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            darkScreenFlow(
                enabled = enabled,
                lux = lux,
                wakeEvents = emptyFlow(),
                motionFactory = { motion },
                clock = { testScheduler.currentTime },
            ).collect { values.add(it) }
        }

        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()
        assertTrue(values.last())
        assertEquals(1, motion.subscriptionCount.value)

        // Disabling the setting unblanks immediately and stops motion sensor collection.
        enabled.value = false
        runCurrent()
        assertEquals(listOf(false, true, false), values)
        assertEquals(0, motion.subscriptionCount.value)
        job.cancel()
    }

    @Test
    fun newOrChangedActivity_wakes() = runTest {
        val enabled = MutableStateFlow(true)
        val lux = MutableStateFlow(0.5f)
        val activities = MutableStateFlow<List<LiveActivity>>(emptyList())
        val values = mutableListOf<Boolean>()

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            darkScreenFlow(
                enabled = enabled,
                lux = lux,
                wakeEvents = activities.activityWakeEvents(),
                motionFactory = { emptyFlow() },
                clock = { testScheduler.currentTime },
            ).collect { values.add(it) }
        }

        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(listOf(false, true), values)

        // A new activity starts -> wakes into WakePeek.
        val delivery = sampleActivity(key = "order-1", text = "Preparando", progress = 1)
        activities.value = listOf(delivery)
        runCurrent()
        assertEquals(listOf(false, true, false), values)

        // Re-blanks after 10 s if nothing else happens.
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf(false, true, false, true), values)

        // Unchanged fingerprint (only postedAt differs) must NOT wake.
        activities.value = listOf(delivery.copy(postedAt = Instant.ofEpochMilli(9_999L)))
        runCurrent()
        assertTrue(values.last())

        // Changed fingerprint (progress/text updated) wakes again.
        activities.value = listOf(sampleActivity(key = "order-1", text = "En camino", progress = 2))
        runCurrent()
        assertEquals(listOf(false, true, false, true, false), values)
        job.cancel()
    }

    private fun sampleActivity(
        key: String,
        text: String,
        progress: Int,
    ): LiveActivity = LiveActivity(
        key = key,
        packageName = "com.example.delivery",
        appName = "Pedidos",
        kind = LiveActivityKind.Delivery,
        title = "Pedido",
        text = text,
        shortCriticalText = null,
        timer = null,
        progress = LiveProgress(current = progress, max = 4, indeterminate = false),
        actions = emptyList(),
        postedAt = Instant.ofEpochMilli(1_000L),
    )
}
