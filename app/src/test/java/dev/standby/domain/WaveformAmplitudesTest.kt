package dev.standby.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformAmplitudesTest {

    @Test
    fun sameTrackProducesDeterministicAmplitudes() {
        val first = deterministicWaveformAmplitudes("Niebla de cobre", "Dúo Horizonte")
        val second = deterministicWaveformAmplitudes("Niebla de cobre", "Dúo Horizonte")

        assertArrayEquals(first.sample(40, phaseRadians = 0f), second.sample(40, phaseRadians = 0f), 0f)
        assertArrayEquals(first.sample(40, phaseRadians = 1.25f), second.sample(40, phaseRadians = 1.25f), 0f)
    }

    @Test
    fun differentTracksProduceDistinctWaveforms() {
        val songA = deterministicWaveformAmplitudes("Track A", "Artist One").sample(32)
        val songB = deterministicWaveformAmplitudes("Track B", "Artist Two").sample(32)

        assertFalse(songA.contentEquals(songB))
    }

    @Test
    fun amplitudesStayNormalizedAndRespondToPhase() {
        val waveform = deterministicWaveformAmplitudes("Song", "Artist")
        val staticBars = waveform.sample(48, phaseRadians = 0f)
        val animatedBars = waveform.sample(48, phaseRadians = 1.5f)

        assertEquals(48, staticBars.size)
        assertTrue(staticBars.all { it in 0f..1f })
        assertTrue(animatedBars.all { it in 0f..1f })
        assertFalse(staticBars.contentEquals(animatedBars))
        assertEquals(0, waveform.sample(0).size)
        assertEquals(1, waveform.sample(1).size)
    }
}
