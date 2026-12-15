package dev.standby.platform.notifications

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log

/** Opens Android's notification-listener access screen with the same API 30+ detail route everywhere. */
object NotificationAccessSettingsLauncher {

    fun open(context: Context) {
        val listenerComponent = ComponentName(context, StandbyNotificationListener::class.java)
        val detailIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    listenerComponent.flattenToString(),
                )
        } else {
            null
        }

        if (detailIntent != null && start(context, detailIntent)) return
        if (start(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) return
        Log.e(TAG, "No system screen is available to grant notification-listener access")
    }

    private fun start(context: Context, intent: Intent): Boolean {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Notification-listener settings screen is unavailable", error)
            false
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied opening notification-listener settings", error)
            false
        }
    }

    private const val TAG = "StandbyNotifications"
}
