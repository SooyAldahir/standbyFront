package dev.standby.platform.notifications

import android.app.Notification
import android.content.pm.ApplicationInfo
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat
import dev.standby.domain.model.NotificationSnapshot
import dev.standby.domain.model.NotificationVisibility
import java.time.Instant

// Stable framework extra key; Notification.EXTRA_BUILDER_APPLICATION_INFO is hidden from the public SDK.
private const val EXTRA_BUILDER_APPLICATION_INFO = "android.appInfo"

/** Extracts notification fields on a worker thread without logging their content. */
class NotificationSnapshotExtractor {

    fun snapshot(statusBarNotification: StatusBarNotification): NotificationSnapshot {
        val notification = statusBarNotification.notification
        val extras = notification.extras
        val publicVersion = notification.publicVersion
        return NotificationSnapshot(
            key = statusBarNotification.key,
            packageName = statusBarNotification.packageName,
            isOngoing = notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
            isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            isForegroundService = notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
            hasMediaSession = extras.containsKey(Notification.EXTRA_MEDIA_SESSION),
            visibility = notification.visibility.toDomainVisibility(),
            title = extras.charSequence(Notification.EXTRA_TITLE),
            text = extras.charSequence(Notification.EXTRA_TEXT),
            bigText = extras.charSequence(Notification.EXTRA_BIG_TEXT),
            hasPublicVersion = publicVersion != null,
            publicTitle = publicVersion?.extras?.charSequence(Notification.EXTRA_TITLE),
            publicText = publicVersion?.extras?.charSequence(Notification.EXTRA_TEXT),
            publicBigText = publicVersion?.extras?.charSequence(Notification.EXTRA_BIG_TEXT),
            postTime = Instant.ofEpochMilli(statusBarNotification.postTime),
        )
    }

    fun builderApplicationInfo(notification: Notification): ApplicationInfo? {
        return BundleCompat.getParcelable(
            notification.extras,
            EXTRA_BUILDER_APPLICATION_INFO,
            ApplicationInfo::class.java,
        )
    }

    private fun android.os.Bundle.charSequence(key: String): String? =
        getCharSequence(key)?.toString()

    private fun Int.toDomainVisibility(): NotificationVisibility = when (this) {
        Notification.VISIBILITY_PUBLIC -> NotificationVisibility.Public
        Notification.VISIBILITY_PRIVATE -> NotificationVisibility.Private
        Notification.VISIBILITY_SECRET -> NotificationVisibility.Secret
        else -> NotificationVisibility.Private
    }
}
