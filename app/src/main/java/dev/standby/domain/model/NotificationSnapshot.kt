package dev.standby.domain.model

import java.time.Instant

/** Android-free notification data used by the privacy and filtering rules. */
data class NotificationSnapshot(
    val key: String,
    val packageName: String,
    val isOngoing: Boolean,
    val isGroupSummary: Boolean,
    val isForegroundService: Boolean,
    val hasMediaSession: Boolean,
    val visibility: NotificationVisibility,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val hasPublicVersion: Boolean,
    val publicTitle: String?,
    val publicText: String?,
    val publicBigText: String?,
    val postTime: Instant,
    val category: String? = null,
    val showChronometer: Boolean = false,
    val chronometerCountDown: Boolean = false,
    val whenEpochMillis: Long = 0L,
    val progress: Int = 0,
    val progressMax: Int = 0,
    val progressIndeterminate: Boolean = false,
    val isPromotedOngoing: Boolean = false,
    val shortCriticalText: String? = null,
    val actionLabels: List<String> = emptyList(),
    val hasSamsungOngoingActivity: Boolean = false,
    val samsungPrimaryInfo: String? = null,
    val samsungSecondaryInfo: String? = null,
    val chronometerFromRemoteView: Boolean = false,
)

enum class NotificationVisibility { Public, Private, Secret }
