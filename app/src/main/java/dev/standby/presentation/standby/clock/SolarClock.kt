package dev.standby.presentation.standby.clock

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import dev.standby.domain.SolarPalette
import dev.standby.domain.computeSolarPosition
import dev.standby.domain.model.SavedWeatherLocation
import dev.standby.domain.resolveSolarCoordinates
import dev.standby.domain.solarPaletteFor
import dev.standby.presentation.theme.Black
import dev.standby.presentation.theme.Inter
import dev.standby.presentation.theme.NIGHT_MODE_TRANSITION_MS
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Solar clock style: large thin numerals over a subtle, dithered, multi-stop solar sky gradient
 * and diffused sun glow driven by solar elevation. Cached per minute and smoothly replaced by
 * pure AMOLED black when Night mode (manual or automatic) is active.
 */
@Composable
internal fun SolarClock(
    now: LocalDateTime,
    zoneId: ZoneId,
    savedLocation: SavedWeatherLocation?,
    timeText: String,
    period: String?,
    weekday: String,
    date: String,
    alarmText: String?,
    showWeekday: Boolean,
    showDate: Boolean,
    fontSize: TextUnit,
    color: Color,
    secondaryColor: Color,
    isNightMode: Boolean,
    modifier: Modifier = Modifier,
    paletteOverride: SolarPalette? = null,
) {
    // Recompute the solar position & gradient palette at most once per minute (or when location/zone changes).
    val palette = paletteOverride ?: remember(
        now.year,
        now.dayOfYear,
        now.hour,
        now.minute,
        zoneId,
        savedLocation,
    ) {
        val zonedDateTime = now.atZone(zoneId)
        val coordinates = resolveSolarCoordinates(savedLocation, zonedDateTime.offset)
        val position = computeSolarPosition(zonedDateTime, coordinates)
        solarPaletteFor(position)
    }

    val backgroundAlpha by animateFloatAsState(
        targetValue = if (isNightMode) 0f else 1f,
        animationSpec = tween(durationMillis = NIGHT_MODE_TRANSITION_MS),
        label = "solarBackgroundAlpha",
    )

    val metadata = buildList {
        if (showWeekday) add(weekday)
        if (showDate) add(date)
    }.joinToString("  ·  ")

    Box(
        modifier = modifier
            .fillMaxSize()
            .solarGradientBackground(
                palette = palette,
                alphaProvider = { backgroundAlpha },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            TimeLine(
                timeText = timeText,
                period = period,
                fontSize = fontSize,
                fontFamily = Inter,
                fontWeight = FontWeight.ExtraLight,
                color = color,
                secondaryColor = secondaryColor,
            )
            if (metadata.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = metadata,
                    color = secondaryColor,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
            }
            if (alarmText != null) {
                Spacer(Modifier.height(if (metadata.isNotEmpty()) 6.dp else 8.dp))
                NextAlarmIndicator(
                    alarmText = alarmText,
                    color = secondaryColor,
                )
            }
        }
    }
}

private fun Modifier.solarGradientBackground(
    palette: SolarPalette,
    alphaProvider: () -> Float,
): Modifier = drawWithCache {
    val width = size.width
    val height = size.height
    val stopCount = palette.gradientStops.size
    val stopColors = IntArray(stopCount) { index ->
        palette.gradientStops[index].toArgbInt()
    }
    val stopPositions = FloatArray(stopCount) { index ->
        if (stopCount <= 1) 0f else index.toFloat() / (stopCount - 1).toFloat()
    }

    val skyPaint = if (width > 0f && height > 0f && stopCount >= 2) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height,
                stopColors,
                stopPositions,
                Shader.TileMode.CLAMP,
            )
        }
    } else {
        null
    }

    val sunAlpha = palette.sunGlowAlpha.coerceIn(0f, 1f)
    val sunPaint = if (width > 0f && height > 0f && sunAlpha > 0.005f) {
        val sunCenterX = width * palette.sunHorizontalFraction
        val sunCenterY = height * palette.sunVerticalFraction
        val sunRadius = maxOf(width, height) * 0.52f
        val glow = palette.sunGlowColor
        val sunColors = intArrayOf(
            glow.toArgbInt((255f * sunAlpha).roundToInt()),
            glow.toArgbInt((255f * sunAlpha * 0.72f).roundToInt()),
            glow.toArgbInt((255f * sunAlpha * 0.38f).roundToInt()),
            glow.toArgbInt((255f * sunAlpha * 0.14f).roundToInt()),
            glow.toArgbInt(0),
        )
        val sunPositions = floatArrayOf(0f, 0.24f, 0.52f, 0.78f, 1f)
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = RadialGradient(
                sunCenterX,
                sunCenterY,
                sunRadius,
                sunColors,
                sunPositions,
                Shader.TileMode.CLAMP,
            )
        }
    } else {
        null
    }

    // Soft top/bottom vignette keeps edges comfortably dark on AMOLED panels.
    val vignettePaint = if (width > 0f && height > 0f) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height,
                intArrayOf(0x38000000, 0x00000000, 0x00000000, 0x42000000),
                floatArrayOf(0f, 0.22f, 0.78f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
    } else {
        null
    }

    onDrawBehind {
        drawRect(color = Black)
        val alpha = alphaProvider()
        if (alpha <= 0.005f || skyPaint == null) return@onDrawBehind
        val layerAlpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            skyPaint.alpha = layerAlpha
            native.drawRect(0f, 0f, size.width, size.height, skyPaint)
            if (sunPaint != null) {
                sunPaint.alpha = layerAlpha
                native.drawRect(0f, 0f, size.width, size.height, sunPaint)
            }
            if (vignettePaint != null) {
                vignettePaint.alpha = layerAlpha
                native.drawRect(0f, 0f, size.width, size.height, vignettePaint)
            }
        }
    }
}
