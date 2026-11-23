package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelShiftSequenceTest {
    @Test
    fun positionsAreDeterministicBoundedAndRepeat() {
        val sequence = (0 until PixelShiftSequence.size()).map { PixelShiftSequence.positionAt(it) }

        assertEquals(PixelShiftPosition(0, 0), sequence.first())
        assertEquals(sequence.first(), PixelShiftSequence.positionAt(PixelShiftSequence.size()))
        sequence.forEach { position ->
            assertTrue(kotlin.math.abs(position.xDp) <= PixelShiftSequence.MAX_OFFSET_DP)
            assertTrue(kotlin.math.abs(position.yDp) <= PixelShiftSequence.MAX_OFFSET_DP)
        }
    }
}
