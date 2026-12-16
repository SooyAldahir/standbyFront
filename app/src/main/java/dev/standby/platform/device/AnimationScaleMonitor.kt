package dev.standby.platform.device

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Observes Android's global animator duration scale so floating clock animations stop cleanly
 * when the user enables "Remove animations" (Settings.Global.ANIMATOR_DURATION_SCALE == 0).
 */
object AnimationScaleMonitor {

    private const val TAG = "AnimationScaleMonitor"

    fun isReducedMotion(context: Context): Boolean =
        isAnimatorScaleDisabled(readAnimatorDurationScale(context))

    fun observeReducedMotion(context: Context): Flow<Boolean> = callbackFlow {
        val resolver = context.applicationContext.contentResolver
        trySend(isAnimatorScaleDisabled(readAnimatorDurationScale(context)))

        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        if (uri == null) {
            awaitClose { }
            return@callbackFlow
        }

        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(isAnimatorScaleDisabled(readAnimatorDurationScale(context)))
            }
        }
        try {
            resolver.registerContentObserver(uri, false, observer)
        } catch (error: SecurityException) {
            Log.w(TAG, "Unable to observe animator duration scale", error)
        }

        awaitClose {
            try {
                resolver.unregisterContentObserver(observer)
            } catch (error: SecurityException) {
                Log.w(TAG, "Unable to unregister animator scale observer", error)
            }
        }
    }.distinctUntilChanged()

    private fun readAnimatorDurationScale(context: Context): Float = try {
        Settings.Global.getFloat(
            context.applicationContext.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    } catch (error: SecurityException) {
        Log.w(TAG, "Unable to read animator duration scale, assuming animations enabled", error)
        1f
    }
}

internal fun isAnimatorScaleDisabled(scale: Float): Boolean = scale == 0f
