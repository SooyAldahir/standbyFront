package dev.standby.domain

data class PixelShiftPosition(val xDp: Int, val yDp: Int)

/** Small repeating sequence for slowly moving the Standby surface and reducing static pixel load. */
object PixelShiftSequence {
    const val MAX_OFFSET_DP = 6

    private val positions = listOf(
        PixelShiftPosition(0, 0),
        PixelShiftPosition(4, -2),
        PixelShiftPosition(-3, -5),
        PixelShiftPosition(5, 3),
        PixelShiftPosition(-5, 1),
        PixelShiftPosition(2, 5),
        PixelShiftPosition(-1, -3),
        PixelShiftPosition(0, 0),
    )

    fun positionAt(step: Int): PixelShiftPosition {
        require(step >= 0) { "Pixel shift step must not be negative" }
        return positions[step % positions.size]
    }

    fun size(): Int = positions.size
}
