package dev.standby.domain

import kotlin.math.PI
import kotlin.math.sin

/**
 * Provides normalized bar amplitudes in `[0f, 1f]` for the playback progress waveform.
 * Abstracted so a real platform audio source could be plugged in later without touching the UI.
 */
interface WaveformAmplitudes {
    fun sample(barCount: Int, phaseRadians: Float = 0f): FloatArray
}

fun deterministicWaveformAmplitudes(title: String?, artist: String?): WaveformAmplitudes =
    DeterministicWaveformAmplitudes("${title.orEmpty()}\u0000${artist.orEmpty()}")

class DeterministicWaveformAmplitudes(seedKey: String) : WaveformAmplitudes {
    private val seed: Long = fnv1a64(seedKey)

    override fun sample(barCount: Int, phaseRadians: Float): FloatArray {
        if (barCount <= 0) return FloatArray(0)
        var state = seed
        if (state == 0L) state = FALLBACK_SEED

        val amplitudes = FloatArray(barCount)
        for (i in 0 until barCount) {
            state = nextXorShift(state)
            val randomHeight = ((state ushr 11) and 0xFFFFL).toFloat() / 65_535f

            state = nextXorShift(state)
            val barPhase = (((state ushr 11) and 0xFFFFL).toFloat() / 65_535f) * TWO_PI
            val speedBucket = ((state ushr 27) and 0x3L).toInt()
            val freqMultiplier = when (speedBucket) {
                0 -> 1.0f
                1 -> 1.5f
                2 -> 2.0f
                else -> 2.5f
            }

            // Gentle envelope tapers the very ends while keeping a distinct silhouette per track.
            val normalizedPos = if (barCount == 1) 0.5f else i.toFloat() / (barCount - 1).toFloat()
            val edgeEnvelope = 0.72f + 0.28f * sin(normalizedPos * PI).toFloat()
            val baseAmplitude = (0.24f + randomHeight * 0.68f) * edgeEnvelope
            val pulse = if (phaseRadians != 0f) {
                sin((phaseRadians * freqMultiplier + barPhase).toDouble()).toFloat() * PULSE_DEPTH
            } else {
                0f
            }
            amplitudes[i] = (baseAmplitude + pulse).coerceIn(MIN_AMPLITUDE, 1f)
        }
        return amplitudes
    }

    private companion object {
        const val MIN_AMPLITUDE = 0.16f
        const val PULSE_DEPTH = 0.15f
        const val TWO_PI = (2.0 * PI).toFloat()
        const val FNV_OFFSET_BASIS = -3750763034362895579L // 0xcbf29ce484222325
        const val FNV_PRIME = 1099511628211L
        const val FALLBACK_SEED = 0x5EED_CAFE_1234_5678L

        fun fnv1a64(input: String): Long {
            var hash = FNV_OFFSET_BASIS
            for (ch in input) {
                hash = hash xor ch.code.toLong()
                hash *= FNV_PRIME
            }
            return hash
        }

        fun nextXorShift(current: Long): Long {
            var x = current
            x = x xor (x shl 13)
            x = x xor (x ushr 7)
            x = x xor (x shl 17)
            return x
        }
    }
}
