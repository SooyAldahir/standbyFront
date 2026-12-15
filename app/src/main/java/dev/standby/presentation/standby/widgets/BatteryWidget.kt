package dev.standby.presentation.standby.widgets

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import dev.standby.R
import dev.standby.domain.model.BatteryChargingState
import dev.standby.presentation.theme.LocalStandbyNightMode
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRedDim
import dev.standby.presentation.theme.Outline

@Composable
fun BatteryWidget(
    state: BatteryWidgetState,
    modifier: Modifier = Modifier,
) {
    val isNightMode = LocalStandbyNightMode.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor by animateColorAsState(
        targetValue = if (isNightMode) NightRedDim.copy(alpha = 0.4f) else Outline.copy(alpha = 0.7f),
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "batteryRingTrack",
    )

    val status = state.status
    val percent = status?.levelPercent?.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (percent ?: 0) / 100f * 360f,
        animationSpec = tween(durationMillis = 450),
        label = "batterySweep",
    )

    val statusText = status?.chargingState?.labelRes()?.let { stringResource(it) }
        ?: stringResource(R.string.widget_battery_unavailable)
    val description = if (percent != null) {
        stringResource(R.string.widget_battery_description, percent, statusText)
    } else {
        statusText
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 22.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.widget_battery_title),
            color = secondaryColor,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val ringSize = min(maxWidth, maxHeight).coerceAtMost(192.dp)
            Box(
                modifier = Modifier.size(ringSize),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = (size.minDimension * 0.085f).coerceIn(10f, 22f)
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    if (animatedSweep > 0f) {
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (percent != null) "$percent%" else "—%",
                        color = primaryColor,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 38.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                    if (status?.isCharging == true) {
                        Spacer(Modifier.height(2.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_battery_bolt),
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (status?.isCharging == true) {
                Icon(
                    painter = painterResource(R.drawable.ic_battery_bolt),
                    contentDescription = null,
                    tint = secondaryColor,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = statusText,
                color = secondaryColor,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@StringRes
private fun BatteryChargingState.labelRes(): Int = when (this) {
    BatteryChargingState.Discharging -> R.string.widget_battery_status_discharging
    BatteryChargingState.Charging -> R.string.widget_battery_status_charging
    BatteryChargingState.ChargingAc -> R.string.widget_battery_status_charging_ac
    BatteryChargingState.ChargingUsb -> R.string.widget_battery_status_charging_usb
    BatteryChargingState.ChargingWireless -> R.string.widget_battery_status_charging_wireless
    BatteryChargingState.ChargingDock -> R.string.widget_battery_status_charging_dock
    BatteryChargingState.Full -> R.string.widget_battery_status_full
    BatteryChargingState.NotChargingPlugged -> R.string.widget_battery_status_connected
}
