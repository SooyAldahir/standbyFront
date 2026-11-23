package dev.standby.domain.model

import java.time.Instant

data class StandbyNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String?,
    val text: String?,
    val postedAt: Instant,
)
