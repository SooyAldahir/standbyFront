package dev.standby.presentation.standby.music

import org.junit.Assert.assertEquals
import org.junit.Test

class LyricCenteringOffsetTest {

    @Test
    fun centersItemWithoutContentPadding() {
        val viewportHeight = 400
        val itemSize = 64

        val scrollOffset = centeredLyricScrollOffset(
            viewportStartOffset = 0,
            viewportEndOffset = viewportHeight,
            itemSize = itemSize,
        )

        assertEquals(-(viewportHeight / 2 - itemSize / 2), scrollOffset)
        val finalItemTop = -scrollOffset
        val finalItemCenter = finalItemTop + itemSize / 2
        assertEquals(viewportHeight / 2, finalItemCenter)
    }

    @Test
    fun centersItemWithHalfViewportContentPadding() {
        val viewportHeight = 400
        val halfViewport = viewportHeight / 2
        val itemSize = 64

        val scrollOffset = centeredLyricScrollOffset(
            viewportStartOffset = -halfViewport,
            viewportEndOffset = viewportHeight - halfViewport,
            itemSize = itemSize,
        )

        assertEquals(itemSize / 2, scrollOffset)
        val screenTop = halfViewport - scrollOffset
        val screenCenter = screenTop + itemSize / 2
        assertEquals(halfViewport, screenCenter)
    }

    @Test
    fun centersTwoLineTallItemAccurately() {
        val viewportHeight = 360
        val halfViewport = viewportHeight / 2
        val singleLineSize = 60
        val twoLineSize = 124

        val singleOffset = centeredLyricScrollOffset(
            viewportStartOffset = -halfViewport,
            viewportEndOffset = viewportHeight - halfViewport,
            itemSize = singleLineSize,
        )
        val twoLineOffset = centeredLyricScrollOffset(
            viewportStartOffset = -halfViewport,
            viewportEndOffset = viewportHeight - halfViewport,
            itemSize = twoLineSize,
        )

        assertEquals(halfViewport, halfViewport - singleOffset + singleLineSize / 2)
        assertEquals(halfViewport, halfViewport - twoLineOffset + twoLineSize / 2)
        assertEquals((twoLineSize - singleLineSize) / 2, twoLineOffset - singleOffset)
    }

    @Test
    fun centersItemWithArbitraryBeforePadding() {
        val viewportHeight = 1080
        val beforePadding = 258
        val itemSize = 90

        val scrollOffset = centeredLyricScrollOffset(
            viewportStartOffset = -beforePadding,
            viewportEndOffset = viewportHeight - beforePadding,
            itemSize = itemSize,
        )

        val screenTop = beforePadding - scrollOffset
        val screenCenter = screenTop + itemSize / 2
        assertEquals(viewportHeight / 2, screenCenter)
    }
}
