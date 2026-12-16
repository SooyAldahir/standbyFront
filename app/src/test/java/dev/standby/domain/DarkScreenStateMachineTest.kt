package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DarkScreenStateMachineTest {

    @Test
    fun darkFor60s_blanks() {
        val machine = DarkScreenStateMachine()
        assertEquals(DarkScreenState.Awake, machine.state)
        assertFalse(machine.isBlanked)

        machine.onLux(0.5f, nowMillis = 0L)
        machine.onTick(nowMillis = 59_999L)
        assertEquals(DarkScreenState.Awake, machine.state)
        assertFalse(machine.isBlanked)

        machine.onLux(0.5f, nowMillis = 60_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)
        assertTrue(machine.isBlanked)
    }

    @Test
    fun brightLight_resets() {
        val machine = DarkScreenStateMachine()

        machine.onLux(0.5f, nowMillis = 0L)
        machine.onTick(nowMillis = 50_000L)
        assertEquals(DarkScreenState.Awake, machine.state)

        // Bright light for 1 s resets the 60 s countdown.
        machine.onLux(20f, nowMillis = 50_000L)
        assertNull(machine.nextDeadlineMillis())

        machine.onLux(0.5f, nowMillis = 51_000L)
        machine.onTick(nowMillis = 110_999L)
        assertEquals(DarkScreenState.Awake, machine.state)

        machine.onTick(nowMillis = 111_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)
    }

    @Test
    fun luxAroundThreshold_doesNotFlap() {
        val machine = DarkScreenStateMachine()
        var blankTransitions = 0
        var previousBlanked = machine.isBlanked

        // Oscillating around 1 lux every 5 s for 5 minutes while awake.
        var now = 0L
        repeat(60) { step ->
            val lux = if (step % 2 == 0) 0.9f else 1.1f
            machine.onLux(lux, nowMillis = now)
            if (machine.isBlanked && !previousBlanked) blankTransitions++
            previousBlanked = machine.isBlanked
            now += 5_000L
        }
        assertTrue(blankTransitions <= 1)

        // Enter Blanked cleanly, then oscillate 0.9 / 1.1 (and up to 14.9) for 5 minutes: never exits.
        machine.onLux(0.5f, nowMillis = now)
        now += 60_000L
        machine.onTick(nowMillis = now)
        assertEquals(DarkScreenState.Blanked, machine.state)

        repeat(60) { step ->
            val lux = when (step % 3) {
                0 -> 0.9f
                1 -> 1.1f
                else -> 14.9f
            }
            machine.onLux(lux, nowMillis = now)
            assertEquals(DarkScreenState.Blanked, machine.state)
            now += 5_000L
            machine.onTick(nowMillis = now)
            assertEquals(DarkScreenState.Blanked, machine.state)
        }
    }

    @Test
    fun wakeEventWhileBlanked_peeks_andReblanksAfter10s() {
        val machine = DarkScreenStateMachine()
        machine.onLux(0.5f, nowMillis = 0L)
        machine.onTick(nowMillis = 60_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)

        machine.onWakeEvent(nowMillis = 70_000L)
        assertEquals(DarkScreenState.WakePeek, machine.state)
        assertFalse(machine.isBlanked)

        machine.onTick(nowMillis = 79_999L)
        assertEquals(DarkScreenState.WakePeek, machine.state)

        machine.onTick(nowMillis = 80_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)
        assertTrue(machine.isBlanked)
    }

    @Test
    fun wakeEventDuringPeek_extendsPeek() {
        val machine = DarkScreenStateMachine()
        machine.onLux(0.5f, nowMillis = 0L)
        machine.onTick(nowMillis = 60_000L)

        machine.onWakeEvent(nowMillis = 70_000L)
        assertEquals(DarkScreenState.WakePeek, machine.state)

        // Another event at +6 s extends the peek to +16 s.
        machine.onWakeEvent(nowMillis = 76_000L)
        machine.onTick(nowMillis = 80_000L)
        assertEquals(DarkScreenState.WakePeek, machine.state)

        machine.onTick(nowMillis = 85_999L)
        assertEquals(DarkScreenState.WakePeek, machine.state)

        machine.onTick(nowMillis = 86_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)
    }

    @Test
    fun activityChange_wakesPeek() {
        val machine = DarkScreenStateMachine()
        machine.onLux(0.2f, nowMillis = 0L)
        machine.onTick(nowMillis = 60_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)

        // Activity change wakes into WakePeek and re-blanks after 10 s if still dark.
        machine.onWakeEvent(nowMillis = 100_000L)
        assertEquals(DarkScreenState.WakePeek, machine.state)
        assertFalse(machine.isBlanked)

        machine.onTick(nowMillis = 109_999L)
        assertEquals(DarkScreenState.WakePeek, machine.state)

        machine.onTick(nowMillis = 110_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)
    }

    @Test
    fun lightAbove15For3s_wakesFully() {
        // From Blanked
        val fromBlanked = DarkScreenStateMachine()
        fromBlanked.onLux(0.5f, nowMillis = 0L)
        fromBlanked.onTick(nowMillis = 60_000L)
        assertEquals(DarkScreenState.Blanked, fromBlanked.state)

        fromBlanked.onLux(20f, nowMillis = 70_000L)
        fromBlanked.onTick(nowMillis = 72_999L)
        assertEquals(DarkScreenState.Blanked, fromBlanked.state)

        fromBlanked.onTick(nowMillis = 73_000L)
        assertEquals(DarkScreenState.Awake, fromBlanked.state)
        assertNull(fromBlanked.nextDeadlineMillis())

        // From WakePeek
        val fromPeek = DarkScreenStateMachine()
        fromPeek.onLux(0.5f, nowMillis = 0L)
        fromPeek.onTick(nowMillis = 60_000L)
        fromPeek.onWakeEvent(nowMillis = 65_000L)
        assertEquals(DarkScreenState.WakePeek, fromPeek.state)

        fromPeek.onLux(20f, nowMillis = 66_000L)
        fromPeek.onTick(nowMillis = 68_999L)
        assertEquals(DarkScreenState.WakePeek, fromPeek.state)

        fromPeek.onTick(nowMillis = 69_000L)
        assertEquals(DarkScreenState.Awake, fromPeek.state)
        assertNull(fromPeek.nextDeadlineMillis())
    }

    @Test
    fun nextDeadline_reportsPeekEnd_andEnterTime() {
        val machine = DarkScreenStateMachine()
        assertNull(machine.nextDeadlineMillis())

        machine.onLux(0.5f, nowMillis = 1_000L)
        assertEquals(61_000L, machine.nextDeadlineMillis())

        machine.onTick(nowMillis = 61_000L)
        assertEquals(DarkScreenState.Blanked, machine.state)
        assertNull(machine.nextDeadlineMillis())

        machine.onWakeEvent(nowMillis = 70_000L)
        assertEquals(80_000L, machine.nextDeadlineMillis())

        machine.onLux(20f, nowMillis = 72_000L)
        // Bright exit deadline (75_000) is earlier than peek end (80_000).
        assertEquals(75_000L, machine.nextDeadlineMillis())

        machine.reset()
        assertEquals(DarkScreenState.Awake, machine.state)
        assertNull(machine.nextDeadlineMillis())
    }
}
