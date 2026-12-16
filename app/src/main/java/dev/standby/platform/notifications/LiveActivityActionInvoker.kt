package dev.standby.platform.notifications

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.os.Build
import android.util.Log

/** Holds notification action PendingIntents in memory only and invokes them by exact index. */
class LiveActivityActionInvoker {

    private val lock = Any()
    private val actionsByKey = HashMap<String, List<PendingIntent?>>()

    fun register(key: String, actions: Array<Notification.Action>?) = synchronized(lock) {
        if (actions.isNullOrEmpty()) {
            actionsByKey.remove(key)
        } else {
            actionsByKey[key] = actions.map { it.actionIntent }
        }
    }

    fun unregister(key: String) = synchronized(lock) {
        actionsByKey.remove(key)
        Unit
    }

    fun clear() = synchronized(lock) {
        actionsByKey.clear()
    }

    fun invoke(key: String, index: Int): Boolean {
        val pendingIntent = synchronized(lock) {
            actionsByKey[key]?.getOrNull(index)
        } ?: return false

        return try {
            if (Build.VERSION.SDK_INT >= 34) {
                val startMode = if (Build.VERSION.SDK_INT >= 36) {
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
                } else {
                    @Suppress("DEPRECATION")
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                }
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(startMode)
                    .toBundle()
                pendingIntent.send(options)
            } else {
                pendingIntent.send()
            }
            true
        } catch (error: PendingIntent.CanceledException) {
            Log.w(TAG, "Live activity action PendingIntent was canceled", error)
            false
        } catch (error: SecurityException) {
            Log.w(TAG, "Android denied invoking live activity action", error)
            false
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not invoke live activity action", error)
            false
        }
    }

    private companion object {
        const val TAG = "StandbyLiveActivity"
    }
}
