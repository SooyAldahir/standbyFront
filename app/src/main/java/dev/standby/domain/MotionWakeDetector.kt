package dev.standby.domain

import kotlin.math.sqrt

/**
 * Pure accelerometer motion detector that separates gravity with a low-pass filter and wakes
 * when linear acceleration exceeds [thresholdMs2] for [consecutiveSamples] in a row.
 */
class MotionWakeDetector(
    private val thresholdMs2: Float = DEFAULT_THRESHOLD_MS2,
    private val consecutiveSamples: Int = DEFAULT_CONSECUTIVE_SAMPLES,
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
    private val gravityAlpha: Float = DEFAULT_GRAVITY_ALPHA,
) {
    init {
        require(thresholdMs2 > 0f && thresholdMs2.isFinite()) { "Threshold must be finite and positive" }
        require(consecutiveSamples >= 1) { "Consecutive samples must be at least 1" }
        require(cooldownMillis >= 0L) { "Cooldown must not be negative" }
        require(gravityAlpha in 0f..<1f) { "Gravity alpha must be in [0, 1)" }
    }

    private var initialized = false
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f
    private var streak = 0
    private var lastWakeMillis: Long? = null

    fun onSample(x: Float, y: Float, z: Float, nowMillis: Long): Boolean {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return false

        if (!initialized) {
            gravityX = x
            gravityY = y
            gravityZ = z
            initialized = true
            streak = 0
            return false
        }

        val oneMinusAlpha = 1f - gravityAlpha
        gravityX = gravityAlpha * gravityX + oneMinusAlpha * x
        gravityY = gravityAlpha * gravityY + oneMinusAlpha * y
        gravityZ = gravityAlpha * gravityZ + oneMinusAlpha * z

        val linearX = x - gravityX
        val linearY = y - gravityY
        val linearZ = z - gravityZ
        val linearMagnitude = sqrt(linearX * linearX + linearY * linearY + linearZ * linearZ)

        val previousWake = lastWakeMillis
        if (previousWake != null && nowMillis - previousWake < cooldownMillis) {
            streak = 0
            return false
        }

        if (linearMagnitude > thresholdMs2) {
            streak++
            if (streak >= consecutiveSamples) {
                streak = 0
                lastWakeMillis = nowMillis
                return true
            }
        } else {
            streak = 0
        }
        return false
    }

    companion object {
        const val DEFAULT_THRESHOLD_MS2 = 0.6f
        const val DEFAULT_CONSECUTIVE_SAMPLES = 2
        const val DEFAULT_COOLDOWN_MILLIS = 1_000L
        const val DEFAULT_GRAVITY_ALPHA = 0.8f
    }
}
