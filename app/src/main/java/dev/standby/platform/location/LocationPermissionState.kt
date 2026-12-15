package dev.standby.platform.location

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LocationPermissionStatus { Granted, Denied, DeniedPermanently }

/** Tracks runtime ACCESS_COARSE_LOCATION status for the optional weather location setting. */
class LocationPermissionState(context: Context) {

    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PERMISSION_PREFS, Context.MODE_PRIVATE)
    private val mutableStatus = MutableStateFlow(LocationPermissionStatus.Denied)

    val status: StateFlow<LocationPermissionStatus> = mutableStatus.asStateFlow()

    fun refreshGrantedState() {
        val isGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        when {
            isGranted -> mutableStatus.value = LocationPermissionStatus.Granted
            mutableStatus.value == LocationPermissionStatus.Granted ->
                mutableStatus.value = LocationPermissionStatus.Denied
        }
    }

    fun refresh(activity: Activity) {
        mutableStatus.value = when {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED -> LocationPermissionStatus.Granted

            preferences.getBoolean(KEY_REQUESTED, false) &&
                !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION) ->
                LocationPermissionStatus.DeniedPermanently

            else -> LocationPermissionStatus.Denied
        }
    }

    fun markRequestLaunched() {
        preferences.edit { putBoolean(KEY_REQUESTED, true) }
    }

    private companion object {
        const val PERMISSION_PREFS = "runtime_permissions"
        const val KEY_REQUESTED = "coarse_location_requested"
    }
}
