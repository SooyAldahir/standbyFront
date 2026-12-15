package dev.standby.platform.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.ContextCompat
import dev.standby.domain.BatteryStatusCodes
import dev.standby.domain.mapBatteryStatus
import dev.standby.domain.model.BatteryStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Observes phone battery percentage and charging source via sticky ACTION_BATTERY_CHANGED. */
class BatteryMonitor(context: Context) {
    private val appContext = context.applicationContext

    fun observeBattery(): Flow<BatteryStatus?> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                    trySend(parseIntent(intent))
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val stickyIntent = ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        trySend(parseIntent(stickyIntent))

        awaitClose {
            try {
                appContext.unregisterReceiver(receiver)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Battery receiver was already unregistered", error)
            }
        }
    }.distinctUntilChanged()

    private fun parseIntent(intent: Intent?): BatteryStatus? {
        if (intent == null) return null
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryStatusCodes.STATUS_UNKNOWN)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, BatteryStatusCodes.PLUGGED_NONE)
        return mapBatteryStatus(
            level = level,
            scale = scale,
            status = status,
            plugged = plugged,
        )
    }

    private companion object {
        const val TAG = "BatteryMonitor"
    }
}
