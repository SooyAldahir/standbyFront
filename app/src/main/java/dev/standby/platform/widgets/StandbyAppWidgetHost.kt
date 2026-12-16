package dev.standby.platform.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import dev.standby.domain.isSamsungProvider
import dev.standby.domain.samsungFirst

data class HostedWidgetSummary(
    val appWidgetId: Int,
    val label: String,
    val appName: String,
    val icon: ImageBitmap?,
)

data class InstalledWidgetProvider(
    val providerInfo: AppWidgetProviderInfo,
    val packageName: String,
    val label: String,
    val appName: String,
    val preview: ImageBitmap?,
    val icon: ImageBitmap?,
    val isSamsung: Boolean,
)

/**
 * Wraps [AppWidgetHost] with a fixed [HOST_ID] and defensive handling of platform/provider errors.
 * Create one instance per host surface (Activity/Dream) so each controls listening independently.
 */
class StandbyAppWidgetHost(context: Context) {

    private val appContext = context.applicationContext
    private val host = AppWidgetHost(appContext, HOST_ID)
    private val appWidgetManager: AppWidgetManager? = AppWidgetManager.getInstance(appContext)
    private var isListening = false

    fun allocateId(): Int = try {
        host.allocateAppWidgetId()
    } catch (error: SecurityException) {
        Log.e(TAG, "Android denied allocating an app widget id", error)
        AppWidgetManager.INVALID_APPWIDGET_ID
    } catch (error: IllegalStateException) {
        Log.e(TAG, "Could not allocate an app widget id in the current state", error)
        AppWidgetManager.INVALID_APPWIDGET_ID
    } catch (error: RuntimeException) {
        Log.e(TAG, "Failed to allocate an app widget id", error)
        AppWidgetManager.INVALID_APPWIDGET_ID
    }

    fun deleteId(id: Int) {
        if (id <= 0) return
        try {
            host.deleteAppWidgetId(id)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied deleting app widget id $id", error)
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not delete app widget id $id in the current state", error)
        } catch (error: RuntimeException) {
            Log.e(TAG, "Failed to delete app widget id $id", error)
        }
    }

    fun startListening() {
        if (isListening) return
        try {
            host.startListening()
            isListening = true
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied starting app widget host listening", error)
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not start app widget host listening in the current state", error)
        } catch (error: RuntimeException) {
            Log.e(TAG, "Failed to start app widget host listening", error)
        }
    }

    fun stopListening() {
        if (!isListening) return
        isListening = false
        try {
            host.stopListening()
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied stopping app widget host listening", error)
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not stop app widget host listening in the current state", error)
        } catch (error: RuntimeException) {
            Log.e(TAG, "Failed to stop app widget host listening", error)
        }
    }

    fun getProviderInfo(id: Int): AppWidgetProviderInfo? {
        if (id <= 0) return null
        return try {
            appWidgetManager?.getAppWidgetInfo(id)
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied reading app widget info for id $id", error)
            null
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not read app widget info for id $id", error)
            null
        } catch (error: RuntimeException) {
            Log.e(TAG, "Failed to read app widget info for id $id", error)
            null
        }
    }

    fun createView(context: Context, id: Int): AppWidgetHostView? {
        val info = getProviderInfo(id) ?: return null
        return try {
            host.createView(context, id, info).apply {
                setAppWidget(id, info)
            }
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied creating view for app widget id $id", error)
            null
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not create view for app widget id $id", error)
            null
        } catch (error: RuntimeException) {
            Log.e(TAG, "Provider failed while creating view for app widget id $id", error)
            null
        }
    }

    fun existingIds(): Set<Int> = try {
        host.appWidgetIds.filter { it > 0 }.toSet()
    } catch (error: SecurityException) {
        Log.e(TAG, "Android denied reading existing app widget ids", error)
        emptySet()
    } catch (error: IllegalStateException) {
        Log.e(TAG, "Could not read existing app widget ids", error)
        emptySet()
    } catch (error: RuntimeException) {
        Log.e(TAG, "Failed to read existing app widget ids", error)
        emptySet()
    }

    fun bindIfAllowed(appWidgetId: Int, providerInfo: AppWidgetProviderInfo): Boolean {
        if (appWidgetId <= 0) return false
        return try {
            appWidgetManager?.bindAppWidgetIdIfAllowed(
                appWidgetId,
                providerInfo.profile,
                providerInfo.provider,
                null,
            ) == true
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied binding app widget id $appWidgetId", error)
            false
        } catch (error: IllegalArgumentException) {
            Log.e(TAG, "Invalid arguments binding app widget id $appWidgetId", error)
            false
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not bind app widget id $appWidgetId in the current state", error)
            false
        } catch (error: RuntimeException) {
            Log.e(TAG, "Failed to bind app widget id $appWidgetId", error)
            false
        }
    }

    fun loadHostedWidgetSummary(id: Int): HostedWidgetSummary? {
        val info = getProviderInfo(id) ?: return null
        val pm = appContext.packageManager
        val packageName = info.provider.packageName
        val label = loadProviderLabel(info, pm)
        val appName = loadAppName(packageName, pm)
        val icon = loadIconBitmap(info)
        return HostedWidgetSummary(
            appWidgetId = id,
            label = label,
            appName = appName,
            icon = icon,
        )
    }

    fun loadInstalledProviders(): List<InstalledWidgetProvider> {
        val providers = try {
            appWidgetManager?.installedProviders.orEmpty()
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied reading installed app widget providers", error)
            emptyList()
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not read installed app widget providers in the current state", error)
            emptyList()
        } catch (error: RuntimeException) {
            Log.e(TAG, "Failed to read installed app widget providers", error)
            emptyList()
        }
        val pm = appContext.packageManager
        val ownPackage = appContext.packageName
        val items = providers
            .asSequence()
            .filter { info ->
                val pkg = info.provider.packageName
                val supportsHome = info.widgetCategory == 0 ||
                    (info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0
                pkg != ownPackage && supportsHome
            }
            .map { info ->
                val pkg = info.provider.packageName
                val label = loadProviderLabel(info, pm)
                val appName = loadAppName(pkg, pm)
                val preview = loadPreviewBitmap(info)
                val icon = loadIconBitmap(info)
                InstalledWidgetProvider(
                    providerInfo = info,
                    packageName = pkg,
                    label = label,
                    appName = appName,
                    preview = preview,
                    icon = icon,
                    isSamsung = isSamsungProvider(pkg),
                )
            }
            .toList()
        return samsungFirst(items, packageOf = { it.packageName }, labelOf = { it.label })
    }

    fun startConfigureActivity(activity: Activity, appWidgetId: Int, requestCode: Int): Boolean {
        if (appWidgetId <= 0) return false
        return try {
            host.startAppWidgetConfigureActivityForResult(activity, appWidgetId, 0, requestCode, null)
            true
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "Widget configuration activity not found for id $appWidgetId", error)
            false
        } catch (error: IntentSender.SendIntentException) {
            Log.e(TAG, "Failed to launch widget configuration for id $appWidgetId", error)
            false
        } catch (error: SecurityException) {
            Log.e(TAG, "Android denied launching widget configuration for id $appWidgetId", error)
            false
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Could not launch widget configuration for id $appWidgetId", error)
            false
        } catch (error: RuntimeException) {
            Log.e(TAG, "Unexpected error launching widget configuration for id $appWidgetId", error)
            false
        }
    }

    private fun loadProviderLabel(info: AppWidgetProviderInfo, pm: PackageManager): String = try {
        info.loadLabel(pm).toString().trim().ifEmpty { info.provider.shortClassName }
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not load label for provider ${info.provider}", error)
        info.provider.shortClassName
    }

    private fun loadAppName(packageName: String, pm: PackageManager): String = try {
        val appInfo = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { packageName }
    } catch (error: PackageManager.NameNotFoundException) {
        Log.w(TAG, "Application info not found for $packageName", error)
        packageName
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not load app name for $packageName", error)
        packageName
    }

    private fun loadPreviewBitmap(info: AppWidgetProviderInfo): ImageBitmap? = try {
        info.loadPreviewImage(appContext, 0)?.toBoundedImageBitmap(PREVIEW_MAX_WIDTH_PX, PREVIEW_MAX_HEIGHT_PX)
    } catch (error: OutOfMemoryError) {
        Log.w(TAG, "Out of memory loading preview for ${info.provider}", error)
        null
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not load preview for ${info.provider}", error)
        null
    }

    private fun loadIconBitmap(info: AppWidgetProviderInfo): ImageBitmap? = try {
        info.loadIcon(appContext, 0)?.toBoundedImageBitmap(ICON_MAX_SIZE_PX, ICON_MAX_SIZE_PX)
    } catch (error: OutOfMemoryError) {
        Log.w(TAG, "Out of memory loading icon for ${info.provider}", error)
        null
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not load icon for ${info.provider}", error)
        null
    }

    private fun Drawable.toBoundedImageBitmap(maxWidthPx: Int, maxHeightPx: Int): ImageBitmap? = try {
        val rawWidth = intrinsicWidth.takeIf { it > 0 } ?: maxWidthPx
        val rawHeight = intrinsicHeight.takeIf { it > 0 } ?: maxHeightPx
        val scale = minOf(
            1f,
            maxWidthPx.toFloat() / rawWidth.toFloat(),
            maxHeightPx.toFloat() / rawHeight.toFloat(),
        )
        val width = (rawWidth * scale).toInt().coerceAtLeast(1)
        val height = (rawHeight * scale).toInt().coerceAtLeast(1)
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, width, height)
        draw(canvas)
        bitmap.asImageBitmap()
    } catch (error: OutOfMemoryError) {
        Log.w(TAG, "Out of memory rasterizing widget drawable", error)
        null
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not rasterize widget drawable", error)
        null
    }

    companion object {
        const val HOST_ID = 7601
        private const val TAG = "StandbyAppWidgetHost"
        private const val PREVIEW_MAX_WIDTH_PX = 240
        private const val PREVIEW_MAX_HEIGHT_PX = 160
        private const val ICON_MAX_SIZE_PX = 96
    }
}
