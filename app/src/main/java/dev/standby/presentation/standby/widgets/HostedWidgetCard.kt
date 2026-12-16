package dev.standby.presentation.standby.widgets

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import android.util.SizeF
import android.view.ViewGroup
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.standby.R
import dev.standby.presentation.standby.clock.formatClockTime
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.Inter
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import dev.standby.presentation.theme.NightRed
import java.time.LocalTime

private const val HOSTED_WIDGET_NIGHT_SCRIM_ALPHA = 0.85f
private const val TAG = "HostedWidgetCard"

@Composable
fun HostedWidgetCard(
    appWidgetId: Int,
    createView: (Context, Int) -> AppWidgetHostView?,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
    timeText: String? = null,
    appName: String? = null,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val isInspection = LocalInspectionMode.current
    val hostView = remember(appWidgetId, context, isInspection) {
        if (isInspection) null else createView(context, appWidgetId)
    }
    val resolvedAppName = appName ?: remember(hostView, context) {
        resolveHostViewAppName(context, hostView)
    }
    val cardDescription = when {
        hostView == null -> stringResource(R.string.hosted_widget_unavailable)
        resolvedAppName != null -> stringResource(R.string.hosted_widget_description, resolvedAppName)
        else -> stringResource(R.string.hosted_widget_fallback_description)
    }

    val nightScrimAlpha by animateFloatAsState(
        targetValue = if (isNightMode) HOSTED_WIDGET_NIGHT_SCRIM_ALPHA else 0f,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "hostedWidgetNightScrim",
    )
    val nightTimeAlpha by animateFloatAsState(
        targetValue = if (isNightMode) 1f else 0f,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "hostedWidgetNightTime",
    )
    val resolvedTimeText = timeText ?: formatClockTime(
        time = LocalTime.now(),
        use24Hour = DateFormat.is24HourFormat(context),
        locale = locale,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(32.dp))
            .background(Black)
            .semantics {
                contentDescription = cardDescription
            },
    ) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(1)
        val heightDp = maxHeight.value.toInt().coerceAtLeast(1)

        if (hostView != null) {
            LaunchedEffect(hostView, widthDp, heightDp) {
                updateHostViewSize(hostView, widthDp, heightDp)
            }
            AndroidView(
                factory = {
                    (hostView.parent as? ViewGroup)?.removeView(hostView)
                    hostView.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    hostView
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.hosted_widget_unavailable),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (nightScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Black.copy(alpha = nightScrimAlpha)),
            )
        }

        if (nightTimeAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = resolvedTimeText,
                    color = NightRed.copy(alpha = nightTimeAlpha),
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 48.sp,
                        lineHeight = 52.sp,
                        letterSpacing = (-1.2).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

private fun updateHostViewSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
    val options = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
    }
    try {
        if (Build.VERSION.SDK_INT >= 31) {
            view.updateAppWidgetSize(options, listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())))
        } else {
            @Suppress("DEPRECATION")
            view.updateAppWidgetSize(options, widthDp, heightDp, widthDp, heightDp)
        }
    } catch (error: RuntimeException) {
        Log.w(TAG, "Failed to update app widget size", error)
    }
}

private fun resolveHostViewAppName(context: Context, hostView: AppWidgetHostView?): String? {
    val packageName = hostView?.appWidgetInfo?.provider?.packageName ?: return null
    val pm = context.packageManager
    return try {
        val appInfo = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { null }
    } catch (error: PackageManager.NameNotFoundException) {
        Log.w(TAG, "Application info not found for hosted widget package $packageName", error)
        null
    } catch (error: RuntimeException) {
        Log.w(TAG, "Could not resolve app name for hosted widget package $packageName", error)
        null
    }
}
