package dev.standby.platform.charging

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import dev.standby.presentation.standby.StandbyActivity

/** Invisible notification target: asks System UI to start the selected dream, then immediately exits. */
class StandbyLaunchTrampolineActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "trampoline started")
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        NotificationManagerCompat.from(this).cancel(StandbyActivationNotifier.NOTIFICATION_ID)

        try {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_DESK_DOCK)
                    .setComponent(ComponentName(SYSTEM_UI_PACKAGE, SOMNAMBULATOR_CLASS)),
            )
            Log.i(TAG, "Somnambulator launch request accepted")
        } catch (error: ActivityNotFoundException) {
            Log.i(TAG, "Somnambulator unavailable; opening Standby fallback", error)
            openStandbyFallback()
        } catch (error: SecurityException) {
            Log.i(TAG, "Somnambulator launch denied; opening Standby fallback", error)
            openStandbyFallback()
        }

        finish()
    }

    private fun openStandbyFallback() {
        try {
            startActivity(
                Intent(this, StandbyActivity::class.java)
                    .putExtra(StandbyActivity.EXTRA_OPENED_AUTOMATICALLY, true),
            )
            Log.i(TAG, "Standby fallback launch request accepted")
        } catch (error: ActivityNotFoundException) {
            Log.i(TAG, "Standby fallback activity unavailable", error)
        } catch (error: SecurityException) {
            Log.i(TAG, "Standby fallback launch denied", error)
        }
    }

    private companion object {
        const val TAG = "StandbyActivation"
        const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        const val SOMNAMBULATOR_CLASS = "com.android.systemui.Somnambulator"
    }
}
