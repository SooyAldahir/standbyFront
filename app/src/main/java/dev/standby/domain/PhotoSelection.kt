package dev.standby.domain

import kotlin.math.roundToInt
import kotlin.random.Random

const val MAX_PHOTOS = 50

fun serializePhotoUris(uris: List<String>): String =
    uris.asSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .take(MAX_PHOTOS)
        .joinToString(separator = "\n")

fun parsePhotoUris(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .take(MAX_PHOTOS)
        .toList()
}

/**
 * Shuffled session order over a list of photo URIs. Visits every photo before repeating,
 * avoids showing the same photo twice in a row across reshuffles, and lets callers drop
 * unreadable or revoked URIs cleanly.
 */
class PhotoRotation(
    uris: List<String>,
    private val random: Random = Random.Default,
) {
    private val order: MutableList<String> = uris.asSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .take(MAX_PHOTOS)
        .toMutableList()
        .apply { if (size > 1) shuffle(random) }

    private var nextOrder: MutableList<String>? = null
    private var index: Int = 0

    val isEmpty: Boolean
        get() = order.isEmpty()

    val size: Int
        get() = order.size

    val currentIndex: Int
        get() = if (order.isEmpty()) -1 else index

    val current: String?
        get() = order.getOrNull(index)

    fun peekNext(): String? {
        if (order.isEmpty()) return null
        if (order.size == 1) return order[0]
        return if (index + 1 < order.size) {
            order[index + 1]
        } else {
            ensureNextOrder().firstOrNull()
        }
    }

    fun next(): String? {
        if (order.isEmpty()) return null
        if (order.size == 1) return order[0]
        if (index + 1 < order.size) {
            index++
            return order[index]
        }
        val upcoming = ensureNextOrder()
        order.clear()
        order.addAll(upcoming)
        nextOrder = null
        index = 0
        return order[0]
    }

    fun remove(uri: String): String? {
        val removedIndex = order.indexOf(uri)
        if (removedIndex < 0) return current
        order.removeAt(removedIndex)
        nextOrder = null
        if (order.isEmpty()) {
            index = 0
            return null
        }
        when {
            removedIndex < index -> index--
            removedIndex == index && index >= order.size -> {
                if (order.size > 1) order.shuffle(random)
                index = 0
            }
        }
        return current
    }

    private fun ensureNextOrder(): MutableList<String> {
        nextOrder?.let { return it }
        val upcoming = order.toMutableList()
        if (upcoming.size > 1) {
            upcoming.shuffle(random)
            if (upcoming.first() == current) {
                val first = upcoming[0]
                upcoming[0] = upcoming[1]
                upcoming[1] = first
            }
        }
        nextOrder = upcoming
        return upcoming
    }
}

data class PhotoSize(val width: Int, val height: Int)

/**
 * Computes target decode dimensions that cover [boxWidth] x [boxHeight] (for center-crop),
 * without ever upscaling the original image and keeping the longest side <= [maxLongSide].
 */
fun photoTargetSize(
    sourceWidth: Int,
    sourceHeight: Int,
    boxWidth: Int,
    boxHeight: Int,
    maxLongSide: Int = 2560,
): PhotoSize {
    if (sourceWidth <= 0 || sourceHeight <= 0) return PhotoSize(1, 1)
    val safeMaxLongSide = maxLongSide.coerceAtLeast(1)
    val sourceLongSide = maxOf(sourceWidth, sourceHeight).toDouble()
    val capScale = safeMaxLongSide.toDouble() / sourceLongSide
    val coverScale = if (boxWidth > 0 && boxHeight > 0) {
        maxOf(
            boxWidth.toDouble() / sourceWidth.toDouble(),
            boxHeight.toDouble() / sourceHeight.toDouble(),
        )
    } else {
        1.0
    }
    val scale = minOf(1.0, coverScale, capScale)
    val targetWidth = (sourceWidth * scale).roundToInt().coerceIn(1, safeMaxLongSide)
    val targetHeight = (sourceHeight * scale).roundToInt().coerceIn(1, safeMaxLongSide)
    return PhotoSize(targetWidth, targetHeight)
}
