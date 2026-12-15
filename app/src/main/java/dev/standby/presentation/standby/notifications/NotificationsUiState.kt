package dev.standby.presentation.standby.notifications

import androidx.compose.ui.graphics.ImageBitmap
import dev.standby.domain.model.StandbyNotification

data class NotificationUiItem(
    val notification: StandbyNotification,
    val appIcon: ImageBitmap?,
)

data class NotificationsUiState(
    val notifications: List<NotificationUiItem>,
    val hasNotificationAccess: Boolean = true,
)
