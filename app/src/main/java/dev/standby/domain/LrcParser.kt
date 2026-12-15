package dev.standby.domain

import dev.standby.domain.model.LyricLine
import dev.standby.domain.model.Lyrics

object LrcParser {
    private val leadingTagPattern = Regex("""^\[([^\]]*)\]""")
    private val timeTagPattern = Regex("""(\d+):(\d{2})(?:\.(\d{2}|\d{3}))?""")
    private val offsetPattern = Regex("""\[offset:([+-]?\d+)\]""", RegexOption.IGNORE_CASE)

    fun parse(input: String?): Lyrics.Synced? {
        if (input.isNullOrBlank()) return null

        val offsetMs = offsetPattern.findAll(input)
            .mapNotNull { it.groupValues[1].toLongOrNull() }
            .lastOrNull() ?: 0L
        val lines = buildList {
            input.lineSequence().forEach { sourceLine ->
                var remainder = sourceLine.trimStart()
                val timestamps = mutableListOf<Long>()
                while (true) {
                    val tag = leadingTagPattern.find(remainder) ?: break
                    parseTimestamp(tag.groupValues[1])?.let(timestamps::add)
                    remainder = remainder.substring(tag.range.last + 1)
                }
                if (timestamps.isNotEmpty()) {
                    val text = remainder.trimStart()
                    timestamps.forEach { timestamp ->
                        add(LyricLine(applyOffset(timestamp, offsetMs), text))
                    }
                }
            }
        }.sortedBy(LyricLine::timeMs)

        return if (lines.isEmpty()) null else Lyrics.Synced(lines)
    }

    private fun parseTimestamp(tag: String): Long? {
        val match = timeTagPattern.matchEntire(tag) ?: return null
        val minutes = match.groupValues[1].toLongOrNull() ?: return null
        val seconds = match.groupValues[2].toLongOrNull() ?: return null
        if (seconds !in 0L..59L) return null

        val fractionText = match.groupValues[3]
        val fractionMs = when (fractionText.length) {
            0 -> 0L
            2 -> fractionText.toLongOrNull()?.times(10L) ?: return null
            3 -> fractionText.toLongOrNull() ?: return null
            else -> return null
        }
        val remainderMs = seconds * 1_000L + fractionMs
        if (minutes > (Long.MAX_VALUE - remainderMs) / 60_000L) return null
        return minutes * 60_000L + remainderMs
    }

    private fun applyOffset(timestampMs: Long, offsetMs: Long): Long = try {
        java.lang.Math.addExact(timestampMs, offsetMs).coerceAtLeast(0L)
    } catch (_: ArithmeticException) {
        if (offsetMs >= 0L) Long.MAX_VALUE else 0L
    }
}

/** Returns the last line at or before [positionMs], or null before the first line. */
fun activeLyricLineIndex(lines: List<LyricLine>, positionMs: Long): Int? {
    var activeIndex: Int? = null
    var activeTimeMs = Long.MIN_VALUE
    lines.forEachIndexed { index, line ->
        if (line.timeMs <= positionMs && line.timeMs >= activeTimeMs) {
            activeIndex = index
            activeTimeMs = line.timeMs
        }
    }
    return activeIndex
}
