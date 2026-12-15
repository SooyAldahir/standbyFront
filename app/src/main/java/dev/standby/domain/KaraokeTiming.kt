package dev.standby.domain

import dev.standby.domain.model.LyricLine
import kotlin.math.PI
import kotlin.math.sin

const val KARAOKE_LINE_END_GAP_MS = 150L
const val KARAOKE_MAX_MS_PER_CHAR = 450L
const val KARAOKE_DEFAULT_MS_PER_CHAR = 120L
const val KARAOKE_MIN_ESTIMATED_LINE_MS = 1_500L
const val KARAOKE_PENDING_ALPHA = 0.35f
const val KARAOKE_PLAYED_ALPHA = 1.0f
const val KARAOKE_REVEAL_GLOW_MS = 75L

private const val WEIGHT_VOWEL = 1.36
private const val WEIGHT_DIPHTHONG_VOWEL = 1.18
private const val WEIGHT_Y = 1.12
private const val WEIGHT_SONORANT = 0.92
private const val WEIGHT_CONSONANT = 0.72
private const val WEIGHT_SPACE_OR_PUNCTUATION = 0.60
private const val BELL_AMPLITUDE = 0.10

data class CharTiming(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
)

data class CharRevealState(
    val alpha: Float,
    val glow: Float,
)

/**
 * Resolves the end time of [lines]`[index]` in milliseconds.
 *
 * Uses the next line's start minus ~150 ms (scaled down for very short intervals), capped at
 * [KARAOKE_MAX_MS_PER_CHAR] per character on average so instrumental breaks do not stretch
 * the preceding line. The last line uses [songDurationMs] (still capped) or a length estimate.
 */
fun resolveLineEndMs(
    lines: List<LyricLine>,
    index: Int,
    songDurationMs: Long? = null,
): Long {
    val line = lines.getOrNull(index) ?: return 0L
    val startMs = line.timeMs
    val charCount = line.text.length
    if (charCount == 0) return startMs

    val maxDurationMs = charCount.toLong() * KARAOKE_MAX_MS_PER_CHAR
    val nextStartMs = lines.getOrNull(index + 1)?.timeMs
    val explicitTrailingAnchorMs = line.words
        .lastOrNull()
        ?.takeIf { it.text.isEmpty() && it.timeMs >= startMs }
        ?.timeMs

    val candidateEndMs = when {
        explicitTrailingAnchorMs != null -> explicitTrailingAnchorMs
        nextStartMs != null -> {
            val rawGap = (nextStartMs - startMs).coerceAtLeast(0L)
            val gap = minOf(KARAOKE_LINE_END_GAP_MS, rawGap / 3L)
            (nextStartMs - gap).coerceAtLeast(startMs)
        }
        songDurationMs != null && songDurationMs > startMs -> songDurationMs
        else -> {
            val estimated = (charCount.toLong() * KARAOKE_DEFAULT_MS_PER_CHAR)
                .coerceIn(minOf(KARAOKE_MIN_ESTIMATED_LINE_MS, maxDurationMs), maxDurationMs)
            startMs + estimated
        }
    }

    val cappedEndMs = minOf(candidateEndMs, startMs + maxDurationMs).coerceAtLeast(startMs)
    val lastSpokenWordStartMs = line.words.lastOrNull { it.text.isNotEmpty() }?.timeMs
    return if (lastSpokenWordStartMs != null && lastSpokenWordStartMs > cappedEndMs) {
        minOf(candidateEndMs, lastSpokenWordStartMs + KARAOKE_MAX_MS_PER_CHAR * 4L)
            .coerceAtLeast(lastSpokenWordStartMs)
    } else {
        cappedEndMs
    }
}

/**
 * Distributes monotonic character start/end times inside `[startMs, endMs]` using phonetic
 * weights and a gentle bell curve (`1 - 0.10 * sin(pi * pos)`).
 */
fun computeCharTimings(
    text: String,
    startMs: Long,
    endMs: Long,
    charIndexOffset: Int = 0,
): List<CharTiming> {
    if (text.isEmpty()) return emptyList()
    val safeEndMs = maxOf(startMs, endMs)
    val durationMs = (safeEndMs - startMs).toDouble()
    val length = text.length

    val weights = DoubleArray(length) { i ->
        val pos = if (length == 1) 0.5 else (i.toDouble() + 0.5) / length.toDouble()
        val bell = 1.0 - BELL_AMPLITUDE * sin(PI * pos)
        phoneticBaseWeight(text, i) * bell
    }
    val totalWeight = weights.sum().coerceAtLeast(1e-9)

    var cumulative = 0.0
    var previousEnd = startMs
    return List(length) { i ->
        val charStart = previousEnd
        cumulative += weights[i]
        val rawEnd = if (i == length - 1) {
            safeEndMs
        } else {
            startMs + (durationMs * (cumulative / totalWeight)).toLong()
        }
        val charEnd = rawEnd.coerceIn(charStart, safeEndMs)
        previousEnd = charEnd
        CharTiming(index = charIndexOffset + i, startMs = charStart, endMs = charEnd)
    }
}

/**
 * Computes character timings for [line], honoring enhanced LRC word anchors when available
 * and falling back to phonetic distribution across `[line.timeMs, lineEndMs]`.
 */
fun computeLineCharTimings(
    line: LyricLine,
    lineEndMs: Long,
): List<CharTiming> {
    if (line.text.isEmpty()) return emptyList()
    if (line.words.isEmpty()) {
        return computeCharTimings(line.text, line.timeMs, lineEndMs)
    }

    val safeLineEndMs = maxOf(line.timeMs, lineEndMs)
    val result = ArrayList<CharTiming>(line.text.length)
    var charOffset = 0
    var previousEndMs = line.timeMs

    line.words.forEachIndexed { wordIndex, word ->
        if (word.text.isEmpty()) return@forEachIndexed
        val wordStartMs = word.timeMs.coerceAtLeast(previousEndMs)
        val nextAnchorMs = line.words.getOrNull(wordIndex + 1)?.timeMs
        val rawWordEndMs = nextAnchorMs?.coerceAtLeast(wordStartMs)
            ?: maxOf(safeLineEndMs, wordStartMs)
        val maxWordDurationMs = word.text.length.toLong() * KARAOKE_MAX_MS_PER_CHAR
        val wordEndMs = if (nextAnchorMs != null) {
            rawWordEndMs
        } else {
            minOf(rawWordEndMs, wordStartMs + maxWordDurationMs).coerceAtLeast(wordStartMs)
        }
        val wordTimings = computeCharTimings(
            text = word.text,
            startMs = wordStartMs,
            endMs = wordEndMs,
            charIndexOffset = charOffset,
        )
        result.addAll(wordTimings)
        charOffset += word.text.length
        previousEndMs = wordTimings.lastOrNull()?.endMs ?: wordEndMs
    }

    return result
}

fun smoothstep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/**
 * Computes the visual opacity and brief reveal glow (~75 ms) for a single character at [positionMs].
 */
fun charRevealState(timing: CharTiming, positionMs: Long): CharRevealState {
    if (positionMs <= timing.startMs) {
        return CharRevealState(alpha = KARAOKE_PENDING_ALPHA, glow = 0f)
    }
    if (positionMs < timing.endMs) {
        val duration = (timing.endMs - timing.startMs).coerceAtLeast(1L).toFloat()
        val progress = smoothstep((positionMs - timing.startMs).toFloat() / duration)
        val alpha = KARAOKE_PENDING_ALPHA + (KARAOKE_PLAYED_ALPHA - KARAOKE_PENDING_ALPHA) * progress
        return CharRevealState(alpha = alpha, glow = progress * 0.55f)
    }
    val sinceRevealMs = positionMs - timing.endMs
    val glow = if (sinceRevealMs < KARAOKE_REVEAL_GLOW_MS) {
        1f - smoothstep(sinceRevealMs.toFloat() / KARAOKE_REVEAL_GLOW_MS.toFloat())
    } else {
        0f
    }
    return CharRevealState(alpha = KARAOKE_PLAYED_ALPHA, glow = glow)
}

internal fun phoneticBaseWeight(text: String, index: Int): Double {
    val ch = text[index]
    if (ch.isWhitespace() || !ch.isLetterOrDigit()) return WEIGHT_SPACE_OR_PUNCTUATION
    val base = ch.baseLowercase()
    if (isVowelBase(base)) {
        val prevIsVowel = index > 0 && isVowelBase(text[index - 1].baseLowercase())
        val nextIsVowel = index + 1 < text.length && isVowelBase(text[index + 1].baseLowercase())
        return if (prevIsVowel || nextIsVowel) WEIGHT_DIPHTHONG_VOWEL else WEIGHT_VOWEL
    }
    return when (base) {
        'y' -> WEIGHT_Y
        'l', 'm', 'n', 'r' -> WEIGHT_SONORANT
        else -> WEIGHT_CONSONANT
    }
}

private fun isVowelBase(ch: Char): Boolean =
    ch == 'a' || ch == 'e' || ch == 'i' || ch == 'o' || ch == 'u'

private fun Char.baseLowercase(): Char = when (val lower = lowercaseChar()) {
    'á', 'à', 'â', 'ä', 'ã', 'å' -> 'a'
    'é', 'è', 'ê', 'ë' -> 'e'
    'í', 'ì', 'î', 'ï' -> 'i'
    'ó', 'ò', 'ô', 'ö', 'õ' -> 'o'
    'ú', 'ù', 'û', 'ü' -> 'u'
    'ñ' -> 'n'
    else -> lower
}
