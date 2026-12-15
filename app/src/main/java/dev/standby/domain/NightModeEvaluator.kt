package dev.standby.domain

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformLatest
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.ln

sealed interface AmbientLightReading {
    data object Unavailable : AmbientLightReading
    data class Sample(val lux: Float) : AmbientLightReading
}

/**
 * Pure domain evaluator that decides when automatic night mode should activate or deactivate
 * from ambient light readings.
 *
 * Android's `Sensor.TYPE_LIGHT` is an on-change sensor, so readings can arrive sparsely and hold
 * steady between changes. A continuous-time exponential filter smooths brief spikes while still
 * converging cleanly when a single new lux level is reported.
 */
class NightModeEvaluator(
    private val enterThresholdLux: Float = DEFAULT_ENTER_THRESHOLD_LUX,
    private val exitThresholdLux: Float = DEFAULT_EXIT_THRESHOLD_LUX,
    private val enterDelayMillis: Long = DEFAULT_ENTER_DELAY_MILLIS,
    private val exitDelayMillis: Long = DEFAULT_EXIT_DELAY_MILLIS,
    private val smoothingTimeConstantMillis: Long = DEFAULT_SMOOTHING_TIME_CONSTANT_MILLIS,
    private val nowMillis: () -> Long = { System.nanoTime() / NANOS_PER_MILLI },
) {
    init {
        require(enterThresholdLux >= 0f) { "Enter threshold must not be negative" }
        require(exitThresholdLux > enterThresholdLux) { "Exit threshold must exceed enter threshold" }
        require(enterDelayMillis >= 0L) { "Enter delay must not be negative" }
        require(exitDelayMillis >= 0L) { "Exit delay must not be negative" }
        require(smoothingTimeConstantMillis >= 0L) { "Smoothing time constant must not be negative" }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun evaluate(readings: Flow<AmbientLightReading>): Flow<Boolean> = flow {
        var isNightMode = false
        var filteredLux: Float? = null
        var lastRawLux: Float? = null
        var lastUpdateMillis = 0L
        var pendingTarget: Boolean? = null
        var pendingSinceMillis = 0L

        emit(false)
        emitAll(
            readings
                .filterNot { it is AmbientLightReading.Sample && !it.lux.isFinite() }
                .transformLatest { reading ->
                    when (reading) {
                        AmbientLightReading.Unavailable -> {
                            filteredLux = null
                            lastRawLux = null
                            pendingTarget = null
                            if (isNightMode) {
                                isNightMode = false
                                emit(false)
                            }
                        }

                        is AmbientLightReading.Sample -> {
                            val now = nowMillis()
                            val lux = reading.lux.coerceAtLeast(0f)
                            val currentFiltered = filteredLux
                            val previousRaw = lastRawLux
                            val updatedFiltered = if (currentFiltered == null || previousRaw == null) {
                                lux
                            } else {
                                val elapsed = (now - lastUpdateMillis).coerceAtLeast(0L)
                                advanceExponentialFilter(
                                    current = currentFiltered,
                                    target = previousRaw,
                                    elapsedMillis = elapsed,
                                    timeConstantMillis = smoothingTimeConstantMillis,
                                )
                            }
                            filteredLux = updatedFiltered
                            lastRawLux = lux
                            lastUpdateMillis = now

                            if (!isNightMode) {
                                if (updatedFiltered < enterThresholdLux) {
                                    if (pendingTarget != true) {
                                        pendingTarget = true
                                        pendingSinceMillis = now
                                    }
                                    val remaining = (enterDelayMillis - (now - pendingSinceMillis))
                                        .coerceAtLeast(0L)
                                    when {
                                        lux < enterThresholdLux -> {
                                            delay(remaining)
                                            isNightMode = true
                                            pendingTarget = null
                                            emit(true)
                                        }

                                        lux > enterThresholdLux -> {
                                            val exitZoneMillis = timeToReachThreshold(
                                                start = updatedFiltered,
                                                target = lux,
                                                threshold = enterThresholdLux,
                                                timeConstantMillis = smoothingTimeConstantMillis,
                                            )
                                            if (remaining <= exitZoneMillis) {
                                                delay(remaining)
                                                isNightMode = true
                                                pendingTarget = null
                                                emit(true)
                                            } else {
                                                delay(exitZoneMillis)
                                                pendingTarget = null
                                            }
                                        }

                                        else -> pendingTarget = null
                                    }
                                } else {
                                    pendingTarget = null
                                    if (lux < enterThresholdLux) {
                                        val enterZoneMillis = timeToReachThreshold(
                                            start = updatedFiltered,
                                            target = lux,
                                            threshold = enterThresholdLux,
                                            timeConstantMillis = smoothingTimeConstantMillis,
                                        )
                                        delay(enterZoneMillis)
                                        pendingTarget = true
                                        pendingSinceMillis = now + enterZoneMillis
                                        delay(enterDelayMillis)
                                        isNightMode = true
                                        pendingTarget = null
                                        emit(true)
                                    }
                                }
                            } else {
                                if (updatedFiltered > exitThresholdLux) {
                                    if (pendingTarget != false) {
                                        pendingTarget = false
                                        pendingSinceMillis = now
                                    }
                                    val remaining = (exitDelayMillis - (now - pendingSinceMillis))
                                        .coerceAtLeast(0L)
                                    when {
                                        lux > exitThresholdLux -> {
                                            delay(remaining)
                                            isNightMode = false
                                            pendingTarget = null
                                            emit(false)
                                        }

                                        lux < exitThresholdLux -> {
                                            val exitZoneMillis = timeToReachThreshold(
                                                start = updatedFiltered,
                                                target = lux,
                                                threshold = exitThresholdLux,
                                                timeConstantMillis = smoothingTimeConstantMillis,
                                            )
                                            if (remaining <= exitZoneMillis) {
                                                delay(remaining)
                                                isNightMode = false
                                                pendingTarget = null
                                                emit(false)
                                            } else {
                                                delay(exitZoneMillis)
                                                pendingTarget = null
                                            }
                                        }

                                        else -> pendingTarget = null
                                    }
                                } else {
                                    pendingTarget = null
                                    if (lux > exitThresholdLux) {
                                        val enterZoneMillis = timeToReachThreshold(
                                            start = updatedFiltered,
                                            target = lux,
                                            threshold = exitThresholdLux,
                                            timeConstantMillis = smoothingTimeConstantMillis,
                                        )
                                        delay(enterZoneMillis)
                                        pendingTarget = false
                                        pendingSinceMillis = now + enterZoneMillis
                                        delay(exitDelayMillis)
                                        isNightMode = false
                                        pendingTarget = null
                                        emit(false)
                                    }
                                }
                            }
                        }
                    }
                },
        )
    }.distinctUntilChanged()

    private fun advanceExponentialFilter(
        current: Float,
        target: Float,
        elapsedMillis: Long,
        timeConstantMillis: Long,
    ): Float {
        if (elapsedMillis <= 0L) return current
        if (timeConstantMillis == 0L) return target
        val decay = exp(-elapsedMillis.toDouble() / timeConstantMillis.toDouble())
        return (target + (current - target) * decay).toFloat()
    }

    private fun timeToReachThreshold(
        start: Float,
        target: Float,
        threshold: Float,
        timeConstantMillis: Long,
    ): Long {
        if (timeConstantMillis == 0L) return 0L
        val denominator = (target - threshold).toDouble()
        if (denominator == 0.0) return 0L
        val ratio = (target - start).toDouble() / denominator
        if (ratio <= 1.0) return 0L
        return ceil(timeConstantMillis.toDouble() * ln(ratio)).toLong().coerceAtLeast(0L)
    }

    companion object {
        const val DEFAULT_ENTER_THRESHOLD_LUX = 3f
        const val DEFAULT_EXIT_THRESHOLD_LUX = 15f
        const val DEFAULT_ENTER_DELAY_MILLIS = 5_000L
        const val DEFAULT_EXIT_DELAY_MILLIS = 3_000L
        const val DEFAULT_SMOOTHING_TIME_CONSTANT_MILLIS = 500L
        private const val NANOS_PER_MILLI = 1_000_000L
    }
}
