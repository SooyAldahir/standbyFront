package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ChargingActivationDeciderTest {
    @Test
    fun firstChargingSessionFires() {
        assertEquals(
            ChargingActivationDecision.Fire,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = true,
                alreadyFiredThisSession = false,
            ),
        )
    }

    @Test
    fun uiSynchronizationConsumesAnAlreadyConnectedUnfiredSession() {
        assertEquals(
            ChargingActivationDecision.ConsumeCurrentSession,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = true,
                alreadyFiredThisSession = false,
                consumeCurrentSession = true,
            ),
        )
    }

    @Test
    fun processSynchronizationLeavesConnectedSessionForChargingJob() {
        assertEquals(
            ChargingActivationDecision.Fire,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = true,
                alreadyFiredThisSession = false,
                consumeCurrentSession = false,
            ),
        )
    }

    @Test
    fun firedSessionContinuesWatchingWithoutFiringAgain() {
        assertEquals(
            ChargingActivationDecision.KeepWatching,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = true,
                alreadyFiredThisSession = true,
            ),
        )
    }

    @Test
    fun disconnectRearmsTheNextChargingSession() {
        assertEquals(
            ChargingActivationDecision.Rearm,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = false,
                alreadyFiredThisSession = true,
            ),
        )
    }

    @Test
    fun connectedWatchdogKeepsWatchingAndCanBeChained() {
        assertEquals(
            ChargingActivationDecision.KeepWatching,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = true,
                alreadyFiredThisSession = true,
            ),
        )
    }

    @Test
    fun disconnectedWatchdogRearmsChargingJob() {
        assertEquals(
            ChargingActivationDecision.Rearm,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = false,
                alreadyFiredThisSession = true,
            ),
        )
    }

    @Test
    fun failedNotificationPostLeavesSessionUnfired() {
        assertEquals(
            ChargingActivationPostDecision.LeaveUnfired,
            ChargingActivationDecider.decideAfterNotificationPost(posted = false),
        )
    }

    @Test
    fun successfulNotificationPostAllowsMarkingSessionFired() {
        assertEquals(
            ChargingActivationPostDecision.MarkFired,
            ChargingActivationDecider.decideAfterNotificationPost(posted = true),
        )
    }

    @Test
    fun disabledActivationCancelsJobsWithoutFiring() {
        assertEquals(
            ChargingActivationDecision.Cancel,
            ChargingActivationDecider.decide(
                autoActivation = false,
                isPluggedIn = true,
                alreadyFiredThisSession = false,
            ),
        )
    }

    @Test
    fun unknownBatteryStateDoesNotFireOrClearAnExistingSession() {
        assertEquals(
            ChargingActivationDecision.KeepWatching,
            ChargingActivationDecider.decide(
                autoActivation = true,
                isPluggedIn = null,
                alreadyFiredThisSession = true,
            ),
        )
    }
}
