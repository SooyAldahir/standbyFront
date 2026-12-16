package dev.standby.platform.photos

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.ext.SdkExtensions
import android.provider.MediaStore
import android.util.Log
import androidx.core.net.toUri
import dev.standby.domain.MAX_PHOTOS

/**
 * Manages persistable URI read permissions for user-selected photos and queries the system
 * photo picker item limit when supported. Never logs full photo URIs.
 */
class PhotoAccess(context: Context) {

    private val appContext = context.applicationContext

    fun persist(uris: List<String>): List<String> {
        val resolver = appContext.contentResolver
        val alreadyPersisted by lazy {
            try {
                resolver.persistedUriPermissions
                    .filter { it.isReadPermission }
                    .mapTo(HashSet()) { it.uri.toString() }
            } catch (error: SecurityException) {
                Log.w(TAG, "Could not inspect persisted photo permissions", error)
                emptySet<String>()
            }
        }
        val persisted = ArrayList<String>(uris.size.coerceAtMost(MAX_PHOTOS))
        val normalized = uris.asSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .take(MAX_PHOTOS)

        for (raw in normalized) {
            val granted = try {
                resolver.takePersistableUriPermission(
                    raw.toUri(),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                true
            } catch (error: SecurityException) {
                if (raw in alreadyPersisted) {
                    true
                } else {
                    Log.w(TAG, "Could not persist read permission for selected photo", error)
                    false
                }
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Skipped invalid photo URI while persisting permission", error)
                false
            }
            if (granted) persisted += raw
        }
        return persisted
    }

    fun release(uris: List<String>) {
        val resolver = appContext.contentResolver
        for (raw in uris.asSequence().map(String::trim).filter(String::isNotEmpty).distinct()) {
            try {
                resolver.releasePersistableUriPermission(
                    raw.toUri(),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (error: SecurityException) {
                Log.w(TAG, "Could not release read permission for photo", error)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Skipped invalid photo URI while releasing permission", error)
            }
        }
    }

    fun pickMaxItems(): Int {
        val systemLimit = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) >= 2)
        ) {
            MediaStore.getPickImagesMaxLimit()
        } else {
            MAX_PHOTOS
        }
        return minOf(MAX_PHOTOS, systemLimit).coerceAtLeast(2)
    }

    private companion object {
        const val TAG = "PhotoAccess"
    }
}
