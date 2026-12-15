package dev.standby.domain

import dev.standby.domain.model.LyricLine
import dev.standby.domain.model.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KaraokeTimingTest {

    @Test
    fun timingsAreMonotonicContiguousAndBoundedWithinInterval() {
        val text = "Brilla la noche, ¡sí!"
        val timings = computeCharTimings(text, startMs = 2_000L, endMs = 5_000L)

        assertEquals(text.length, timings.size)
        assertEquals(2_000L, timings.first().startMs)
        assertEquals(5_000L, timings.last().endMs)
        for (i in timings.indices) {
            assertEquals(i, timings[i].index)
            assertTrue(timings[i].startMs >= 2_000L)
            assertTrue(timings[i].endMs <= 5_000L)
            assertTrue(timings[i].startMs <= timings[i].endMs)
            if (i > 0) {
                assertEquals(timings[i - 1].endMs, timings[i].startMs)
            }
        }
    }

    @Test
    fun emptyAndZeroDurationInputsAreHandledSafely() {
        assertEquals(emptyList<CharTiming>(), computeCharTimings("", 1_000L, 2_000L))
        val collapsed = computeCharTimings("abc", 3_000L, 2_500L)
        assertEquals(3, collapsed.size)
        collapsed.forEach { timing ->
            assertEquals(3_000L, timing.startMs)
            assertEquals(3_000L, timing.endMs)
        }
    }

    @Test
    fun phoneticWeightsFollowSpecificationIncludingDiphthongsAndSpanishAccents() {
        val singleVowel = phoneticBaseWeight("sol", 1)
        val accentedVowel = phoneticBaseWeight("canción", 1)
        val diphthongFirst = phoneticBaseWeight("cielo", 1)
        val diphthongSecond = phoneticBaseWeight("cielo", 2)
        val accentedDiphthong = phoneticBaseWeight("canción", 4)
        val letterY = phoneticBaseWeight("hoy", 2)
        val sonorant = phoneticBaseWeight("mar", 2)
        val enye = phoneticBaseWeight("niño", 2)
        val consonant = phoneticBaseWeight("taza", 0)
        val space = phoneticBaseWeight("a b", 1)
        val punctuation = phoneticBaseWeight("hola!", 4)

        assertEquals(1.36, singleVowel, 1e-6)
        assertEquals(1.36, accentedVowel, 1e-6)
        assertEquals(1.18, diphthongFirst, 1e-6)
        assertEquals(1.18, diphthongSecond, 1e-6)
        assertEquals(1.18, accentedDiphthong, 1e-6)
        assertEquals(1.12, letterY, 1e-6)
        assertEquals(0.92, sonorant, 1e-6)
        assertEquals(0.92, enye, 1e-6)
        assertEquals(0.72, consonant, 1e-6)
        assertEquals(0.60, space, 1e-6)
        assertEquals(0.60, punctuation, 1e-6)
    }

    @Test
    fun bellCurveSlightlyShortensMiddleCharactersComparedToEdges() {
        val timings = computeCharTimings("ttttttt", startMs = 0L, endMs = 7_000L)
        val firstDuration = timings.first().endMs - timings.first().startMs
        val middleDuration = timings[3].endMs - timings[3].startMs
        val lastDuration = timings.last().endMs - timings.last().startMs

        assertTrue("Expected center ($middleDuration) < start ($firstDuration)", middleDuration < firstDuration)
        assertTrue("Expected center ($middleDuration) < end ($lastDuration)", middleDuration < lastDuration)
    }

    @Test
    fun resolveLineEndMsSubtractsGapAndCapsLongInstrumentalBreaks() {
        val lines = listOf(
            LyricLine(1_000L, "Hello world"),
            LyricLine(4_000L, "Short"),
            LyricLine(40_000L, "Final line"),
        )

        // Normal gap: nextStart (4000) - 150 = 3850
        assertEquals(3_850L, resolveLineEndMs(lines, 0, songDurationMs = 90_000L))
        // Instrumental gap (36s for 5 chars): capped at 5 * 450ms = 2250ms -> 4000 + 2250 = 6250
        assertEquals(6_250L, resolveLineEndMs(lines, 1, songDurationMs = 90_000L))
        // Last line with songDuration 90s: capped at 10 * 450ms = 4500ms -> 44500
        assertEquals(44_500L, resolveLineEndMs(lines, 2, songDurationMs = 90_000L))
        // Last line when song ends sooner than cap: uses songDurationMs
        assertEquals(42_000L, resolveLineEndMs(lines, 2, songDurationMs = 42_000L))
        // Last line without songDurationMs: estimated duration within bounds
        val estimatedEnd = resolveLineEndMs(lines, 2, songDurationMs = null)
        assertTrue(estimatedEnd > 40_000L)
        assertTrue(estimatedEnd <= 40_000L + 10L * KARAOKE_MAX_MS_PER_CHAR)
    }

    @Test
    fun enhancedWordAnchorsConstrainCharacterTimingsPerWord() {
        val line = LyricLine(
            timeMs = 10_000L,
            text = "Hola mundo",
            words = listOf(
                LyricWord(10_000L, "Hola "),
                LyricWord(12_000L, "mundo"),
                LyricWord(13_500L, ""),
            ),
        )
        val endMs = resolveLineEndMs(listOf(line), 0, songDurationMs = 20_000L)
        assertEquals(13_500L, endMs)

        val timings = computeLineCharTimings(line, endMs)
        assertEquals(line.text.length, timings.size)
        // First word "Hola " occupies [10_000, 12_000]
        assertEquals(10_000L, timings[0].startMs)
        assertEquals(12_000L, timings[4].endMs)
        // Second word "mundo" occupies [12_000, 13_500]
        assertEquals(12_000L, timings[5].startMs)
        assertEquals(13_500L, timings.last().endMs)
    }

    @Test
    fun charRevealStateInterpolatesAndFadesGlowAfterReveal() {
        val timing = CharTiming(index = 0, startMs = 1_000L, endMs = 1_200L)

        val pending = charRevealState(timing, positionMs = 900L)
        assertEquals(KARAOKE_PENDING_ALPHA, pending.alpha, 1e-5f)
        assertEquals(0f, pending.glow, 1e-5f)

        val halfway = charRevealState(timing, positionMs = 1_100L)
        assertEquals((KARAOKE_PENDING_ALPHA + KARAOKE_PLAYED_ALPHA) / 2f, halfway.alpha, 1e-4f)
        assertTrue(halfway.glow > 0f)

        val justRevealed = charRevealState(timing, positionMs = 1_210L)
        assertEquals(KARAOKE_PLAYED_ALPHA, justRevealed.alpha, 1e-5f)
        assertTrue(justRevealed.glow > 0.5f)

        val settled = charRevealState(timing, positionMs = 1_200L + KARAOKE_REVEAL_GLOW_MS)
        assertEquals(KARAOKE_PLAYED_ALPHA, settled.alpha, 1e-5f)
        assertEquals(0f, settled.glow, 1e-5f)
    }
}
