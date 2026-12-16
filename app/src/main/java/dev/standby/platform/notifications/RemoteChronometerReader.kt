package dev.standby.platform.notifications

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.InflateException
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.RemoteViews
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RemoteChronometer(
    val baseEpochMillis: Long,
    val countDown: Boolean,
)

/** Reads the first Chronometer from a notification RemoteViews off-screen on the main thread. */
class RemoteChronometerReader {

    suspend fun read(context: Context, remoteViews: RemoteViews): RemoteChronometer? =
        withContext(Dispatchers.Main.immediate) {
            try {
                val inflated = remoteViews.apply(context, FrameLayout(context))
                val chronometer = findChronometer(inflated) ?: return@withContext null
                val base = chronometer.base
                val countDown = chronometer.isCountDown
                chronometer.stop()
                val baseEpochMillis = base - SystemClock.elapsedRealtime() + System.currentTimeMillis()
                if (baseEpochMillis <= 0L) return@withContext null
                RemoteChronometer(
                    baseEpochMillis = baseEpochMillis,
                    countDown = countDown,
                )
            } catch (error: InflateException) {
                Log.w(TAG, "Could not inflate remote chronometer view", error)
                null
            } catch (error: SecurityException) {
                Log.w(TAG, "Android denied remote chronometer view inflation", error)
                null
            } catch (error: RuntimeException) {
                Log.w(TAG, "Could not read remote chronometer view", error)
                null
            }
        }

    private fun findChronometer(view: View): Chronometer? {
        if (view is Chronometer) return view
        if (view !is ViewGroup) return null
        for (index in 0 until view.childCount) {
            val found = findChronometer(view.getChildAt(index))
            if (found != null) return found
        }
        return null
    }

    private companion object {
        const val TAG = "StandbyNotifications"
    }
}
