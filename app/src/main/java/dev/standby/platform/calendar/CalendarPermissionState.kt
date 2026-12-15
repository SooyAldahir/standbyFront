package dev.standby.platform.calendar

import android.Manifest
import android.app.Activity
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CalendarPermissionStatus { Granted, Denied, DeniedPermanently }

/** Runtime permission state shared by settings, the Activity, and the Dream host. */
class CalendarPermissionState(context: Context) {

    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
    private val mutableStatus = MutableStateFlow(CalendarPermissionStatus.Denied)

    val status: StateFlow<CalendarPermissionStatus> = mutableStatus.asStateFlow()

    fun refreshGrantedState() {
        val isGranted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CALENDAR) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        when {
            isGranted -> mutableStatus.value = CalendarPermissionStatus.Granted
            mutableStatus.value == CalendarPermissionStatus.Granted ->
                mutableStatus.value = CalendarPermissionStatus.Denied
        }
    }

    fun refresh(activity: Activity) {
        mutableStatus.value = when {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CALENDAR) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED -> CalendarPermissionStatus.Granted
            preferences.getBoolean(KEY_REQUESTED, false) &&
                !activity.shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR) ->
                CalendarPermissionStatus.DeniedPermanently
            else -> CalendarPermissionStatus.Denied
        }
    }

    fun markRequestLaunched() {
        preferences.edit { putBoolean(KEY_REQUESTED, true) }
    }

    private companion object {
        const val PERMISSION_PREFS = "runtime_permissions"
        const val KEY_REQUESTED = "read_calendar_requested"
    }
}
