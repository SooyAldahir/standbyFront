package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackProgressTest {

    @Test
    fun estimatesPlayingPositionUsingElapsedRealtimeAndSpeed() {
        assertEquals(
            12_500L,
            calculatePlaybackPositionMs(10_000L, 1_000L, 3_500L, 1f, true, 20_000L),
        )
        assertEquals(
            15_000L,
            calculatePlaybackPositionMs(10_000L, 1_000L, 3_500L, 2f, true, 20_000L),
        )
    }

    @Test
    fun pausedPlaybackDoesNotAdvanceAndPositionIsClamped() {
        assertEquals(
            10_000L,
            calculatePlaybackPositionMs(10_000L, 1_000L, 9_000L, 1f, false, 20_000L),
        )
        assertEquals(
            10_000L,
            calculatePlaybackPositionMs(10_000L, 1_000L, 9_000L, 1f, true, 10_000L),
        )
        assertEquals(
            0L,
            calculatePlaybackPositionMs(-10L, null, 0L, null, false, null),
        )
    }

    @Test
    fun missingPositionDoesNotProduceProgress() {
        assertNull(calculatePlaybackPositionMs(null, 0L, 1_000L, 1f, true, null))
    }

    @Test
    fun formatsPlaybackTimeAsMinutesSecondsOrHoursMinutesSeconds() {
        assertEquals("0:00", formatPlaybackTime(-5_000L))
        assertEquals("0:00", formatPlaybackTime(0L))
        assertEquals("0:05", formatPlaybackTime(5_000L))
        assertEquals("1:21", formatPlaybackTime(81_000L))
        assertEquals("59:59", formatPlaybackTime(3_599_000L))
        assertEquals("1:00:00", formatPlaybackTime(3_600_000L))
        assertEquals("1:02:05", formatPlaybackTime(3_725_000L))
    }
}
