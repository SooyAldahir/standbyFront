package dev.standby.platform.notifications

import android.app.Notification
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.service.notification.StatusBarNotification
import android.util.Log
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import dev.standby.domain.model.NotificationSnapshot
import dev.standby.domain.model.NotificationVisibility
import java.time.Instant

// Stable framework extra key; Notification.EXTRA_BUILDER_APPLICATION_INFO is hidden from the public SDK.
private const val EXTRA_BUILDER_APPLICATION_INFO = "android.appInfo"
private const val EXTRA_SAMSUNG_ONGOING_STYLE = "android.ongoingActivityNoti.style"
private const val EXTRA_SAMSUNG_PRIMARY_INFO = "android.ongoingActivityNoti.nowbarPrimaryInfo"
private const val EXTRA_SAMSUNG_SECONDARY_INFO = "android.ongoingActivityNoti.secondaryInfo"
private const val EXTRA_SAMSUNG_CHRONOMETER_REMOTE_VIEW = "android.ongoingActivityNoti.chronometerRemoteView"

/** Extracts notification fields on a worker thread without logging their content. */
class NotificationSnapshotExtractor(
    private val remoteChronometerReader: RemoteChronometerReader = RemoteChronometerReader(),
) {

    suspend fun snapshot(
        context: Context,
        statusBarNotification: StatusBarNotification,
    ): NotificationSnapshot {
        val notification = statusBarNotification.notification
        val extras = notification.extras
        val publicVersion = notification.publicVersion
        val isOngoing = notification.flags and Notification.FLAG_ONGOING_EVENT != 0
        val isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        val isPromotedOngoing = Build.VERSION.SDK_INT >= 36 &&
            notification.flags and Notification.FLAG_PROMOTED_ONGOING != 0
        val shortCriticalText = if (Build.VERSION.SDK_INT >= 36) {
            notification.shortCriticalText
        } else {
            null
        }
        val actionLabels = notification.actions
            ?.map { action -> action.title?.toString().orEmpty() }
            .orEmpty()
        val hasSamsungOngoingActivity = extras.containsKey(EXTRA_SAMSUNG_ONGOING_STYLE)
        val samsungPrimaryInfo = extras.charSequence(EXTRA_SAMSUNG_PRIMARY_INFO)
        val samsungSecondaryInfo = extras.charSequence(EXTRA_SAMSUNG_SECONDARY_INFO)

        var showChronometer = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        var chronometerCountDown = extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
        var whenEpochMillis = notification.`when`
        var chronometerFromRemoteView = false

        if (!showChronometer && isOngoing && !isGroupSummary) {
            val remoteViews = try {
                BundleCompat.getParcelable(
                    extras,
                    EXTRA_SAMSUNG_CHRONOMETER_REMOTE_VIEW,
                    RemoteViews::class.java,
                )
            } catch (error: RuntimeException) {
                Log.w(TAG, "Could not read remote chronometer parcelable", error)
                null
            }
            if (remoteViews != null) {
                val remoteChronometer = remoteChronometerReader.read(context, remoteViews)
                if (remoteChronometer != null) {
                    showChronometer = true
                    whenEpochMillis = remoteChronometer.baseEpochMillis
                    chronometerCountDown = remoteChronometer.countDown
                    chronometerFromRemoteView = true
                }
            }
        }

        return NotificationSnapshot(
            key = statusBarNotification.key,
            packageName = statusBarNotification.packageName,
            isOngoing = isOngoing,
            isGroupSummary = isGroupSummary,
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
            category = notification.category,
            showChronometer = showChronometer,
            chronometerCountDown = chronometerCountDown,
            whenEpochMillis = whenEpochMillis,
            progress = extras.getInt(Notification.EXTRA_PROGRESS, 0),
            progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0),
            progressIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false),
            isPromotedOngoing = isPromotedOngoing,
            shortCriticalText = shortCriticalText,
            actionLabels = actionLabels,
            hasSamsungOngoingActivity = hasSamsungOngoingActivity,
            samsungPrimaryInfo = samsungPrimaryInfo,
            samsungSecondaryInfo = samsungSecondaryInfo,
            chronometerFromRemoteView = chronometerFromRemoteView,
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

    private companion object {
        const val TAG = "StandbyNotifications"
    }
}
