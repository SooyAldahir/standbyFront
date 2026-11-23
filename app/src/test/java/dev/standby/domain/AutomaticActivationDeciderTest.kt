package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticActivationDeciderTest {
    private val activeUpdate = StandbyConditionUpdate(
        StandbyCondition(isActive = true, landscapeSide = DeviceOrientation.LandscapeRight),
        isInitial = false,
    )
    private val inactiveUpdate = StandbyConditionUpdate(StandbyCondition.Inactive, isInitial = false)

    @Test
    fun initialSyntheticInactiveDoesNotRearmOrOpen() {
        val state = AutomaticActivationState(blockedUntilInactive = true)
        val result = AutomaticActivationDecider.update(
            state,
            autoActivation = true,
            conditionUpdate = StandbyConditionUpdate(StandbyCondition.Inactive, isInitial = true),
        )

        assertEquals(state, result.state)
        assertFalse(result.shouldOpen)
    }

    @Test
    fun activeConditionOpensOnlyOnce() {
        val first = AutomaticActivationDecider.update(
            AutomaticActivationState(),
            autoActivation = true,
            conditionUpdate = activeUpdate,
        )
        val second = AutomaticActivationDecider.update(
            first.state,
            autoActivation = true,
            conditionUpdate = activeUpdate,
        )

        assertTrue(first.shouldOpen)
        assertFalse(second.shouldOpen)
    }

    @Test
    fun manualExitWaitsForInactiveBeforeOpeningAgain() {
        val opened = AutomaticActivationDecider.update(
            AutomaticActivationState(),
            autoActivation = true,
            conditionUpdate = activeUpdate,
        )
        val dismissed = AutomaticActivationDecider.manualExit(opened.state)
        val stillActive = AutomaticActivationDecider.update(dismissed, true, activeUpdate)
        val inactive = AutomaticActivationDecider.update(dismissed, true, inactiveUpdate)
        val activeAgain = AutomaticActivationDecider.update(inactive.state, true, activeUpdate)

        assertTrue(dismissed.blockedUntilInactive)
        assertFalse(stillActive.shouldOpen)
        assertFalse(inactive.state.blockedUntilInactive)
        assertTrue(activeAgain.shouldOpen)
    }

    @Test
    fun automaticExitAllowsOpeningAfterNextActiveUpdate() {
        val opened = AutomaticActivationDecider.update(
            AutomaticActivationState(),
            autoActivation = true,
            conditionUpdate = activeUpdate,
        )
        val reset = AutomaticActivationDecider.automaticExit(opened.state)
        val nextActive = AutomaticActivationDecider.update(
            reset,
            autoActivation = true,
            conditionUpdate = activeUpdate,
        )

        assertEquals(AutomaticActivationState(), reset)
        assertTrue(nextActive.shouldOpen)
    }

    @Test
    fun disabledAutoActivationDoesNotOpen() {
        val result = AutomaticActivationDecider.update(
            AutomaticActivationState(),
            autoActivation = false,
            conditionUpdate = activeUpdate,
        )

        assertFalse(result.shouldOpen)
    }
}
