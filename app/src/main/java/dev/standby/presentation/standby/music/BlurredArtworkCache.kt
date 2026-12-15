package dev.standby.presentation.standby.music

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import dev.standby.domain.model.MediaInfo

/**
 * Generates API 29-compatible blurred background bitmaps off the main thread by downscaling
 * artwork with bilinear filtering and caching results per track in memory.
 */
internal class BlurredArtworkCache(private val capacity: Int = DEFAULT_CAPACITY) {

    private val cache = object : LinkedHashMap<BlurredArtworkKey, ImageBitmap>(capacity, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<BlurredArtworkKey, ImageBitmap>?): Boolean =
            size > capacity
    }

    fun getOrCreate(mediaInfo: MediaInfo, source: Bitmap): ImageBitmap? {
        if (source.width <= 0 || source.height <= 0) return null
        val key = BlurredArtworkKey.from(mediaInfo, source)
        synchronized(cache) {
            cache[key]?.let { return it }
        }
        val blurred = createBlurredBackground(source) ?: return null
        synchronized(cache) {
            cache[key] = blurred
        }
        return blurred
    }

    private fun createBlurredBackground(source: Bitmap): ImageBitmap? {
        val longestSide = maxOf(source.width, source.height)
        if (longestSide <= 0) return null

        val intermediate = if (longestSide > INTERMEDIATE_MAX_PX) {
            source.scaleLongestSide(INTERMEDIATE_MAX_PX)
        } else {
            source
        }
        val downscaled = intermediate.scaleLongestSide(BLUR_TARGET_MAX_PX)
        return downscaled.asImageBitmap()
    }

    private fun Bitmap.scaleLongestSide(maxSidePx: Int): Bitmap {
        val longestSide = maxOf(width, height)
        if (longestSide <= maxSidePx) return this
        val ratio = maxSidePx.toFloat() / longestSide.toFloat()
        val targetWidth = (width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)
        return scale(targetWidth, targetHeight, filter = true)
    }

    private data class BlurredArtworkKey(
        val packageName: String,
        val title: String?,
        val artist: String?,
        val album: String?,
        val fallbackId: Int,
    ) {
        companion object {
            fun from(mediaInfo: MediaInfo, bitmap: Bitmap): BlurredArtworkKey {
                val hasTextIdentity = !mediaInfo.title.isNullOrBlank() ||
                    !mediaInfo.artist.isNullOrBlank() ||
                    !mediaInfo.album.isNullOrBlank()
                return BlurredArtworkKey(
                    packageName = mediaInfo.packageName,
                    title = mediaInfo.title,
                    artist = mediaInfo.artist,
                    album = mediaInfo.album,
                    fallbackId = if (hasTextIdentity) 0 else bitmap.generationId,
                )
            }
        }
    }

    private companion object {
        const val DEFAULT_CAPACITY = 8
        const val LOAD_FACTOR = 0.75f
        const val INTERMEDIATE_MAX_PX = 96
        const val BLUR_TARGET_MAX_PX = 28
    }
}
