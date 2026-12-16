package dev.standby.platform.photos

import android.content.Context
import android.graphics.ImageDecoder
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import dev.standby.domain.photoTargetSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Decodes user-selected photos off the main thread using [ImageDecoder], scaling to cover the
 * target viewport with hardware-backed bitmaps and EXIF orientation applied automatically.
 * Never copies photo bytes to disk and never logs full photo URIs.
 */
class PhotoDecoder(context: Context) {

    private val appContext = context.applicationContext

    suspend fun decode(uri: String, boxWidth: Int, boxHeight: Int): ImageBitmap? {
        if (uri.isBlank()) return null
        return withContext(Dispatchers.IO) {
            try {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri.toUri())
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val target = photoTargetSize(
                        sourceWidth = info.size.width,
                        sourceHeight = info.size.height,
                        boxWidth = boxWidth,
                        boxHeight = boxHeight,
                    )
                    decoder.setTargetSize(target.width, target.height)
                    decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
                }.asImageBitmap()
            } catch (error: ImageDecoder.DecodeException) {
                Log.w(TAG, "Could not decode photo image", error)
                null
            } catch (error: FileNotFoundException) {
                Log.w(TAG, "Photo file no longer available", error)
                null
            } catch (error: SecurityException) {
                Log.w(TAG, "Read permission revoked for photo", error)
                null
            } catch (error: IOException) {
                Log.w(TAG, "I/O error while reading photo", error)
                null
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Invalid photo URI", error)
                null
            }
        }
    }

    private companion object {
        const val TAG = "PhotoDecoder"
    }
}
