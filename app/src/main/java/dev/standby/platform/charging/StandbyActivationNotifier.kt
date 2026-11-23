package dev.standby.platform.charging

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.standby.R

/** Publishes the one-time full-screen prompt that hands control to the system dream launcher. */
object StandbyActivationNotifier {
    const val CHANNEL_ID = "standby_activation"
    const val NOTIFICATION_ID = 23_303
    private const val TAG = "StandbyActivation"

    fun post(context: Context): Boolean {
        val appContext = context.applicationContext
        try {
            if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) {
                Log.i(TAG, "notification not posted: app notifications are disabled")
                return false
            }
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.i(TAG, "notification not posted: POST_NOTIFICATIONS permission is not granted")
                return false
            }

            if (Build.VERSION.SDK_INT >= 34) {
                val manager = appContext.getSystemService(NotificationManager::class.java)
                if (!manager.canUseFullScreenIntent()) {
                    Log.i(TAG, "notification not posted: full-screen intent access is disabled")
                    return false
                }
            }

            createChannelIfMissing(appContext)
            val launchIntent = Intent(appContext, StandbyLaunchTrampolineActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(appContext.getString(R.string.activation_notification_title))
                .setContentText(appContext.getString(R.string.activation_notification_text))
                // This describes a ready-to-start status event; the full-screen behavior is separately permission-gated.
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setFullScreenIntent(pendingIntent, true)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
            Log.i(TAG, "activation notification published")
            return true
        } catch (error: SecurityException) {
            Log.i(TAG, "notification not posted: Android denied access", error)
            return false
        }
    }

    private fun createChannelIfMissing(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.activation_notification_channel),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }
    }
}
