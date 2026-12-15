package dev.standby.domain

import dev.standby.domain.model.LyricLine
import dev.standby.domain.model.Lyrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesHundredthsMillisecondsAndWholeSeconds() {
        val result = LrcParser.parse("[00:01.23]one\n[02:03.456]two\n[03:04]three")

        assertEquals(
            Lyrics.Synced(
                listOf(
                    LyricLine(1_230L, "one"),
                    LyricLine(123_456L, "two"),
                    LyricLine(184_000L, "three"),
                ),
            ),
            result,
        )
    }

    @Test
    fun parsesMultipleTimestampsOnOneLineAndSortsByTime() {
        val result = LrcParser.parse("[00:02.00][00:01.00]shared\n[00:03.00]last")

        assertEquals(
            listOf(
                LyricLine(1_000L, "shared"),
                LyricLine(2_000L, "shared"),
                LyricLine(3_000L, "last"),
            ),
            result?.lines,
        )
    }

    @Test
    fun ignoresMetadataAndAppliesPositiveAndNegativeOffset() {
        val positive = LrcParser.parse("[ar:Artist]\n[offset:+500]\n[00:01.00]line")
        val negative = LrcParser.parse("[00:01.00]line\n[offset:-1500]")

        assertEquals(listOf(LyricLine(1_500L, "line")), positive?.lines)
        assertEquals(listOf(LyricLine(0L, "line")), negative?.lines)
    }

    @Test
    fun keepsTimestampedEmptyLines() {
        val result = LrcParser.parse("[00:00.00]\n[00:01.00]next")

        assertEquals(listOf(LyricLine(0L, ""), LyricLine(1_000L, "next")), result?.lines)
    }

    @Test
    fun invalidOrMetadataOnlyInputReturnsNullWithoutThrowing() {
        assertNull(LrcParser.parse(null))
        assertNull(LrcParser.parse(""))
        assertNull(LrcParser.parse("[ar:Artist]\n[offset:+nope]"))
        assertNull(LrcParser.parse("[00:99.00]invalid\n[bad]text"))
    }

    @Test
    fun rejectsTimestampOverflow() {
        assertNull(LrcParser.parse("[999999999999999999999:00]invalid"))
    }
}

class ActiveLyricLineIndexTest {

    private val lines = listOf(
        LyricLine(1_000L, "first"),
        LyricLine(2_000L, "second"),
        LyricLine(2_000L, "same time, later in list"),
        LyricLine(5_000L, "last"),
    )

    @Test
    fun returnsNullBeforeFirstLineAndForEmptyList() {
        assertNull(activeLyricLineIndex(lines, 999L))
        assertNull(activeLyricLineIndex(emptyList(), 10_000L))
    }

    @Test
    fun returnsLastLineAtOrBeforePosition() {
        assertEquals(0, activeLyricLineIndex(lines, 1_000L))
        assertEquals(2, activeLyricLineIndex(lines, 2_000L))
        assertEquals(2, activeLyricLineIndex(lines, 4_999L))
        assertEquals(3, activeLyricLineIndex(lines, 5_000L))
    }
}
