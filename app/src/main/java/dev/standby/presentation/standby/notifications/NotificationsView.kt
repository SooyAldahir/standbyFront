package dev.standby.presentation.standby.notifications

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.Surface2
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun NotificationsView(
    state: NotificationsUiState,
    modifier: Modifier = Modifier,
    onHideNotification: (String) -> Unit = {},
) {
    val locale = LocalConfiguration.current.locales[0]
    if (!state.hasNotificationAccess) {
        NotificationAccessRequiredView(modifier)
        return
    }
    val recentNotifications = state.notifications
        .sortedByDescending { it.notification.postedAt }
        .take(5)

    if (recentNotifications.isEmpty()) {
        EmptyNotificationsView(modifier)
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val bodyMaxLines = if (maxHeight < 430.dp) 1 else 2
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            items(recentNotifications, key = { it.notification.key }) { item ->
                NotificationRow(
                    item = item,
                    bodyMaxLines = bodyMaxLines,
                    locale = locale,
                    onHide = { onHideNotification(item.notification.key) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NotificationRow(
    item: NotificationUiItem,
    bodyMaxLines: Int,
    locale: Locale,
    onHide: () -> Unit,
) {
    val notification = item.notification
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val timeText = notification.postedAt.atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    val hideLabel = stringResource(R.string.notification_hide_action)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(hideLabel) {
                        onHide()
                        true
                    },
                )
            }
            .combinedClickable(
                onClick = {},
                onLongClickLabel = hideLabel,
                onLongClick = onHide,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            appIcon = item.appIcon,
            appName = notification.appName,
            locale = locale,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = notification.appName,
                    color = secondaryColor,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = timeText,
                    color = secondaryColor.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
            notification.title?.takeIf(String::isNotBlank)?.let { title ->
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            notification.text?.takeIf(String::isNotBlank)?.let { body ->
                Text(
                    text = body,
                    color = secondaryColor,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = bodyMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AppIcon(appIcon: ImageBitmap?, appName: String, locale: Locale) {
    val iconDescription = stringResource(R.string.notification_app_icon_description, appName)
    val isNightMode = LocalStandbyNightMode.current
    val placeholderBackground by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.30f) else Surface2,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "notificationIconPlaceholder",
    )
    if (appIcon != null) {
        Image(
            bitmap = appIcon,
            contentDescription = iconDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape),
        )
    } else {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(placeholderBackground)
                .semantics { contentDescription = iconDescription },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = appName.firstOrNull()?.uppercase(locale).orEmpty(),
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.titleMedium,
                fontSize = 16.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyNotificationsView(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.notifications_empty_title),
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun NotificationAccessRequiredView(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.notification_access_required),
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
