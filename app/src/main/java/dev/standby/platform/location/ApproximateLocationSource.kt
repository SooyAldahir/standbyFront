package dev.standby.platform.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import dev.standby.data.weather.ApproximateCoordinates
import dev.standby.data.weather.ApproximateLocationProvider
import dev.standby.domain.roundCoordinate
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Reads an approximate (coarse) location on demand and rounds coordinates to 2 decimal places.
 * Never activates continuous location updates.
 */
class ApproximateLocationSource(context: Context) : ApproximateLocationProvider {
    private val appContext = context.applicationContext

    override suspend fun getApproximateLocation(): ApproximateCoordinates? {
        if (!hasCoarsePermission()) return null
        val locationManager = appContext.getSystemService<LocationManager>() ?: return null

        val location = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            requestCurrentLocationApi30(locationManager) ?: readLastKnownCoarseLocation(locationManager)
        } else {
            readLastKnownCoarseLocation(locationManager)
        } ?: return null

        if (!location.latitude.isFinite() || !location.longitude.isFinite()) return null
        return ApproximateCoordinates(
            latitude = roundCoordinate(location.latitude),
            longitude = roundCoordinate(location.longitude),
        )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun requestCurrentLocationApi30(locationManager: LocationManager): Location? {
        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val provider = selectCurrentLocationProvider(locationManager) ?: return null
        return withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
            suspendCancellableCoroutine { continuation ->
                val cancellationSignal = CancellationSignal()
                continuation.invokeOnCancellation { cancellationSignal.cancel() }
                try {
                    locationManager.getCurrentLocation(
                        provider,
                        cancellationSignal,
                        appContext.mainExecutor,
                    ) { location ->
                        if (continuation.isActive) {
                            continuation.resume(location)
                        }
                    }
                } catch (error: SecurityException) {
                    Log.w(TAG, "Coarse location permission was revoked while requesting location", error)
                    if (continuation.isActive) continuation.resume(null)
                } catch (error: IllegalArgumentException) {
                    Log.w(TAG, "Location provider became unavailable", error)
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }
    }

    private fun selectCurrentLocationProvider(locationManager: LocationManager): String? {
        val candidates = buildList {
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.PASSIVE_PROVIDER)
        }
        val availableProviders = try {
            locationManager.allProviders
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not query location providers", error)
            emptyList()
        }
        return candidates.firstOrNull { provider ->
            provider in availableProviders && isProviderEnabledSafely(locationManager, provider)
        }
    }

    private fun readLastKnownCoarseLocation(locationManager: LocationManager): Location? {
        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        return providers.mapNotNull { provider ->
            try {
                locationManager.getLastKnownLocation(provider)
            } catch (error: SecurityException) {
                Log.w(TAG, "Coarse location access denied for last known location", error)
                null
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Provider unavailable for last known location", error)
                null
            }
        }.maxByOrNull(Location::getTime)
    }

    private fun isProviderEnabledSafely(locationManager: LocationManager, provider: String): Boolean = try {
        locationManager.isProviderEnabled(provider)
    } catch (error: IllegalArgumentException) {
        Log.w(TAG, "Could not check provider availability", error)
        false
    } catch (error: SecurityException) {
        Log.w(TAG, "Could not check provider status due to permissions", error)
        false
    }

    private fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "StandbyLocation"
        const val LOCATION_TIMEOUT_MILLIS = 5_000L
    }
}
