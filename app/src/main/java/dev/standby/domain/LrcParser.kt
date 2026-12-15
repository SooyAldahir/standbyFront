package dev.standby.domain

import dev.standby.domain.model.LyricLine
import dev.standby.domain.model.LyricWord
import dev.standby.domain.model.Lyrics

object LrcParser {
    private val leadingTagPattern = Regex("""^\[([^\]]*)\]""")
    private val timeTagPattern = Regex("""(\d+):(\d{2})(?:\.(\d{2}|\d{3}))?""")
    private val wordTagPattern = Regex("""<([^>]+)>""")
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
                    val rawText = remainder.trimStart()
                    val firstTimestamp = timestamps.first()
                    timestamps.forEach { timestamp ->
                        val lineTimeMs = applyOffset(timestamp, offsetMs)
                        val shiftMs = safeSubtract(timestamp, firstTimestamp)
                        val (text, words) = parseEnhancedWords(rawText, lineTimeMs, offsetMs, shiftMs)
                        add(LyricLine(lineTimeMs, text, words))
                    }
                }
            }
        }.sortedBy(LyricLine::timeMs)

        return if (lines.isEmpty()) null else Lyrics.Synced(lines)
    }

    private fun parseEnhancedWords(
        rawText: String,
        lineTimeMs: Long,
        offsetMs: Long,
        shiftMs: Long,
    ): Pair<String, List<LyricWord>> {
        val validTags = wordTagPattern.findAll(rawText)
            .mapNotNull { match ->
                val rawTimeMs = parseTimestamp(match.groupValues[1]) ?: return@mapNotNull null
                val shiftedMs = safeAdd(rawTimeMs, shiftMs)
                WordTagMatch(match.range, applyOffset(shiftedMs, offsetMs))
            }
            .toList()
        if (validTags.isEmpty()) return rawText to emptyList()

        val words = mutableListOf<LyricWord>()
        var lastWordTimeMs = lineTimeMs

        val leadingText = rawText.substring(0, validTags.first().range.first)
        if (leadingText.isNotEmpty()) {
            words.add(LyricWord(lineTimeMs, leadingText))
        }

        validTags.forEachIndexed { index, tag ->
            val segmentStart = tag.range.last + 1
            val segmentEnd = validTags.getOrNull(index + 1)?.range?.first ?: rawText.length
            val segmentText = rawText.substring(segmentStart, segmentEnd)
            val wordTimeMs = tag.timeMs.coerceAtLeast(lastWordTimeMs)
            lastWordTimeMs = wordTimeMs
            if (segmentText.isNotEmpty() || index == validTags.lastIndex) {
                words.add(LyricWord(wordTimeMs, segmentText))
            }
        }

        val plainText = words.joinToString(separator = "") { it.text }
        return plainText to words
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

    private fun applyOffset(timestampMs: Long, offsetMs: Long): Long =
        safeAdd(timestampMs, offsetMs).coerceAtLeast(0L)

    private fun safeAdd(a: Long, b: Long): Long = try {
        Math.addExact(a, b)
    } catch (_: ArithmeticException) {
        if (b >= 0L) Long.MAX_VALUE else Long.MIN_VALUE
    }

    private fun safeSubtract(a: Long, b: Long): Long = try {
        Math.subtractExact(a, b)
    } catch (_: ArithmeticException) {
        if (a >= b) Long.MAX_VALUE else Long.MIN_VALUE
    }

    private data class WordTagMatch(val range: IntRange, val timeMs: Long)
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
