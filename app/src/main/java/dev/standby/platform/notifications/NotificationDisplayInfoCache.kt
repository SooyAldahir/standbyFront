package dev.standby.platform.notifications

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/** Resolves app labels and keeps at most 30 decoded launcher icons in memory. */
class NotificationDisplayInfoCache(context: Context) {

    private val applicationContext = context.applicationContext
    private val packageManager = applicationContext.packageManager
    private val iconSizePx = (48 * applicationContext.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
    private val iconCache = LruCache<String, ImageBitmap>(MAX_ICONS)
    private val mutableIcons = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())

    val icons: StateFlow<Map<String, ImageBitmap>> = mutableIcons.asStateFlow()

    fun appName(packageName: String, builderApplicationInfo: ApplicationInfo?): String {
        val packageLabel = try {
            applicationInfo(packageName)?.let { packageManager.getApplicationLabel(it).toString() }
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied notification app label lookup", error)
            null
        }
        packageLabel?.takeIf(String::isNotBlank)?.let { return it }

        val builderLabel = try {
            builderApplicationInfo?.let { packageManager.getApplicationLabel(it).toString() }
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied notification builder label lookup", error)
            null
        }
        return builderLabel?.takeIf(String::isNotBlank) ?: packageName
    }

    fun appIcon(packageName: String, builderApplicationInfo: ApplicationInfo?): ImageBitmap? {
        synchronized(iconCache) {
            iconCache.get(packageName)?.let { return it }
        }

        val drawable = try {
            packageManager.getApplicationIcon(packageName)
        } catch (error: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Could not resolve notification app icon", error)
            loadBuilderIcon(builderApplicationInfo) ?: return null
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied notification app icon lookup", error)
            loadBuilderIcon(builderApplicationInfo) ?: return null
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not resolve notification app icon", error)
            loadBuilderIcon(builderApplicationInfo) ?: return null
        }

        val bitmap = try {
            drawable.toBitmap(iconSizePx, iconSizePx, Bitmap.Config.ARGB_8888).asImageBitmap()
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not decode notification app icon", error)
            return null
        }
        synchronized(iconCache) {
            iconCache.put(packageName, bitmap)
            mutableIcons.value = iconCache.snapshot()
        }
        return bitmap
    }

    private fun loadBuilderIcon(applicationInfo: ApplicationInfo?): android.graphics.drawable.Drawable? = try {
        applicationInfo?.loadIcon(packageManager)
    } catch (error: SecurityException) {
        Log.w(TAG, "Android denied notification builder icon lookup", error)
        null
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not load notification builder icon", error)
        null
    }

    private fun applicationInfo(packageName: String): ApplicationInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
    } catch (error: PackageManager.NameNotFoundException) {
        Log.w(TAG, "Could not resolve notification app package", error)
        null
    } catch (error: SecurityException) {
        Log.w(TAG, "Android denied notification app package lookup", error)
        null
    }

    private companion object {
        const val TAG = "StandbyNotifications"
        const val MAX_ICONS = 30
    }
}
