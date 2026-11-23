package dev.standby.domain

/** Pure decision for charging jobs, UI synchronization, and the unplugged-state watchdog. */
enum class ChargingActivationDecision {
    Fire,
    ConsumeCurrentSession,
    WaitForCharge,
    KeepWatching,
    Rearm,
    Cancel,
}

/** Pure result of attempting to publish the activation notification. */
enum class ChargingActivationPostDecision {
    MarkFired,
    LeaveUnfired,
}

/**
 * Enforces one activation per plugged-in session. The watchdog checks the sticky battery intent every
 * 1–2 minutes using a persisted one-shot job chained after each execution; JobScheduler has no inverse
 * charging constraint, and a manifest power receiver is not available to apps targeting Android 8 or
 * newer. A disconnect clears the session marker and rearms. UI synchronization consumes an already
 * connected, unfired session so enabling the setting or granting permissions while charging arms the
 * next connection; process synchronization never consumes it, so a system-started JobService can fire.
 */
object ChargingActivationDecider {
    fun decide(
        autoActivation: Boolean,
        isPluggedIn: Boolean?,
        alreadyFiredThisSession: Boolean,
        consumeCurrentSession: Boolean = false,
    ): ChargingActivationDecision = when {
        !autoActivation -> ChargingActivationDecision.Cancel
        isPluggedIn == null && alreadyFiredThisSession -> ChargingActivationDecision.KeepWatching
        isPluggedIn == null -> ChargingActivationDecision.WaitForCharge
        !isPluggedIn && alreadyFiredThisSession -> ChargingActivationDecision.Rearm
        !isPluggedIn -> ChargingActivationDecision.WaitForCharge
        alreadyFiredThisSession -> ChargingActivationDecision.KeepWatching
        consumeCurrentSession -> ChargingActivationDecision.ConsumeCurrentSession
        else -> ChargingActivationDecision.Fire
    }

    fun decideAfterNotificationPost(posted: Boolean): ChargingActivationPostDecision =
        if (posted) ChargingActivationPostDecision.MarkFired else ChargingActivationPostDecision.LeaveUnfired
}
