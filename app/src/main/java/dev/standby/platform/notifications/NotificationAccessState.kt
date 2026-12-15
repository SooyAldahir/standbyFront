package dev.standby.platform.notifications

import android.content.Context
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shared, refreshable view of the special notification-listener access. */
class NotificationAccessState(context: Context) {

    private val applicationContext = context.applicationContext
    private val mutableGranted = MutableStateFlow(false)

    val granted: StateFlow<Boolean> = mutableGranted.asStateFlow()

    fun refresh() {
        mutableGranted.value = try {
            applicationContext.packageName in
                NotificationManagerCompat.getEnabledListenerPackages(applicationContext)
        } catch (error: SecurityException) {
            Log.e(TAG, "Could not check notification-listener access", error)
            false
        }
    }

    private companion object {
        const val TAG = "StandbyNotifications"
    }
}
