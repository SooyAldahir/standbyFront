package dev.standby.domain

import dev.standby.domain.model.SavedWeatherLocation
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private const val DEFAULT_FALLBACK_LATITUDE = 20.0
private const val DEGREES_PER_HOUR = 15.0
private const val MINUTES_PER_DAY = 1440.0
private const val SUNRISE_ZENITH_DEGREES = 90.833
private const val MIN_LATITUDE = -89.9
private const val MAX_LATITUDE = 89.9
private const val MIN_LONGITUDE = -180.0
private const val MAX_LONGITUDE = 180.0
private const val INTERPOLATED_STOP_COUNT = 9

data class SolarCoordinates(
    val latitude: Double,
    val longitude: Double,
    val isTimezoneFallback: Boolean,
)

data class SolarPosition(
    val elevationDegrees: Double,
    /** Solar hour angle in [-180, 180): negative before solar noon (rising), positive after (setting). */
    val hourAngleDegrees: Double,
    val sunrise: LocalTime?,
    val sunset: LocalTime?,
    val solarNoon: LocalTime,
)

enum class SolarPhase { Night, Sunrise, Day, Sunset }

data class SolarRgb(
    val r: Int,
    val g: Int,
    val b: Int,
) {
    fun toArgbInt(alpha: Int = 255): Int {
        val a = alpha.coerceIn(0, 255)
        val red = r.coerceIn(0, 255)
        val green = g.coerceIn(0, 255)
        val blue = b.coerceIn(0, 255)
        return (a shl 24) or (red shl 16) or (green shl 8) or blue
    }

    /** WCAG relative luminance in [0.0, 1.0], useful to enforce dark nightstand-safe bounds. */
    fun relativeLuminance(): Double {
        fun linearize(channel: Int): Double {
            val s = channel.coerceIn(0, 255) / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }
}

data class SolarPalette(
    val phase: SolarPhase,
    /** Multi-stop vertical gradient (top to bottom) to reduce color banding on AMOLED displays. */
    val gradientStops: List<SolarRgb>,
    val sunGlowColor: SolarRgb,
    val sunGlowAlpha: Float,
    /** Vertical anchor in [0f, 1f]: 0f top edge, 1f bottom edge. */
    val sunVerticalFraction: Float,
    /** Horizontal anchor in [0f, 1f]: drifts gently from left (east) through center to right (west). */
    val sunHorizontalFraction: Float,
)

/**
 * Resolves coordinates for solar calculations without requesting new permissions.
 * Uses the rounded weather location if saved (D-020); otherwise approximates longitude from the
 * timezone UTC offset (offsetHours * 15°) with a default latitude of 20°.
 */
fun resolveSolarCoordinates(
    savedLocation: SavedWeatherLocation?,
    zoneOffset: ZoneOffset,
): SolarCoordinates {
    if (savedLocation != null &&
        savedLocation.latitude.isFinite() &&
        savedLocation.longitude.isFinite()
    ) {
        return SolarCoordinates(
            latitude = savedLocation.latitude.coerceIn(MIN_LATITUDE, MAX_LATITUDE),
            longitude = savedLocation.longitude.coerceIn(MIN_LONGITUDE, MAX_LONGITUDE),
            isTimezoneFallback = false,
        )
    }
    val offsetHours = zoneOffset.totalSeconds / 3600.0
    val approxLongitude = (offsetHours * DEGREES_PER_HOUR).coerceIn(MIN_LONGITUDE, MAX_LONGITUDE)
    return SolarCoordinates(
        latitude = DEFAULT_FALLBACK_LATITUDE,
        longitude = approxLongitude,
        isTimezoneFallback = true,
    )
}

/**
 * Simplified NOAA solar position and sunrise/sunset calculation for the given zoned date-time
 * and coordinates. Pure JVM math with no Android dependencies.
 */
fun computeSolarPosition(
    dateTime: ZonedDateTime,
    coordinates: SolarCoordinates,
): SolarPosition {
    val latDeg = coordinates.latitude.coerceIn(MIN_LATITUDE, MAX_LATITUDE)
    val lonDeg = coordinates.longitude.coerceIn(MIN_LONGITUDE, MAX_LONGITUDE)
    val latRad = Math.toRadians(latDeg)
    val daysInYear = if (dateTime.toLocalDate().isLeapYear) 366.0 else 365.0
    val tzOffsetMinutes = dateTime.offset.totalSeconds / 60.0

    val hourDecimal = dateTime.hour + dateTime.minute / 60.0 + dateTime.second / 3600.0
    val gamma = (2.0 * PI / daysInYear) * (dateTime.dayOfYear - 1 + (hourDecimal - 12.0) / 24.0)
    val eqTime = equationOfTimeMinutes(gamma)
    val declination = solarDeclinationRadians(gamma)

    val timeOffset = eqTime + 4.0 * lonDeg - tzOffsetMinutes
    val trueSolarTime = positiveMod(hourDecimal * 60.0 + timeOffset, MINUTES_PER_DAY)
    val hourAngleDeg = normalizeSignedDegrees(trueSolarTime / 4.0 - 180.0)
    val hourAngleRad = Math.toRadians(hourAngleDeg)

    val cosZenith = (sin(latRad) * sin(declination) +
        cos(latRad) * cos(declination) * cos(hourAngleRad)).coerceIn(-1.0, 1.0)
    val zenithDeg = Math.toDegrees(acos(cosZenith))
    val elevationDeg = 90.0 - zenithDeg

    // Representative solar noon parameters for the date's sunrise and sunset times.
    val noonGamma = (2.0 * PI / daysInYear) * (dateTime.dayOfYear - 1)
    val noonEqTime = equationOfTimeMinutes(noonGamma)
    val noonDeclination = solarDeclinationRadians(noonGamma)
    val solarNoonLocalMinutes = 720.0 - 4.0 * lonDeg - noonEqTime + tzOffsetMinutes
    val solarNoon = minutesToLocalTime(solarNoonLocalMinutes)

    val cosSunriseHa = (cos(Math.toRadians(SUNRISE_ZENITH_DEGREES)) /
        (cos(latRad) * cos(noonDeclination))) - tan(latRad) * tan(noonDeclination)

    val sunrise: LocalTime?
    val sunset: LocalTime?
    if (cosSunriseHa in -1.0..1.0) {
        val sunriseHaDeg = Math.toDegrees(acos(cosSunriseHa))
        sunrise = minutesToLocalTime(solarNoonLocalMinutes - 4.0 * sunriseHaDeg)
        sunset = minutesToLocalTime(solarNoonLocalMinutes + 4.0 * sunriseHaDeg)
    } else {
        // Polar day (cosSunriseHa < -1) or polar night (cosSunriseHa > 1).
        sunrise = null
        sunset = null
    }

    return SolarPosition(
        elevationDegrees = elevationDeg,
        hourAngleDegrees = hourAngleDeg,
        sunrise = sunrise,
        sunset = sunset,
        solarNoon = solarNoon,
    )
}

fun solarPaletteFor(position: SolarPosition): SolarPalette =
    solarPaletteFor(
        elevationDegrees = position.elevationDegrees,
        hourAngleDegrees = position.hourAngleDegrees,
    )

/**
 * Maps solar elevation and hour angle continuously onto a muted, nightstand-safe solar gradient
 * palette without discontinuities across midnight, sunrise, solar noon, or sunset.
 */
fun solarPaletteFor(
    elevationDegrees: Double,
    hourAngleDegrees: Double,
): SolarPalette {
    val elevation = elevationDegrees.coerceIn(-90.0, 90.0)
    val haRad = Math.toRadians(normalizeSignedDegrees(hourAngleDegrees))
    // 0f near sunrise (ha = -90°), 1f near sunset (ha = +90°), smoothly 0.5f at solar noon/midnight.
    val eveningWeight = ((sin(haRad) + 1.0) * 0.5).toFloat().coerceIn(0f, 1f)

    val morningAnchor = sampleMorningAnchor(elevation)
    val eveningAnchor = sampleEveningAnchor(elevation)
    val blended = lerpAnchor(morningAnchor, eveningAnchor, eveningWeight)

    val phase = classifySolarPhase(elevation, hourAngleDegrees)
    val elevNorm = ((elevation + 6.0) / 66.0).coerceIn(0.0, 1.0).toFloat()
    val sunVerticalFraction = (0.94f - elevNorm * 0.78f).coerceIn(0.14f, 0.96f)
    val sunHorizontalFraction = (0.5f + (sin(haRad) * 0.26).toFloat()).coerceIn(0.20f, 0.80f)

    return SolarPalette(
        phase = phase,
        gradientStops = expandStops(blended.stops, INTERPOLATED_STOP_COUNT),
        sunGlowColor = blended.sunColor,
        sunGlowAlpha = blended.sunAlpha,
        sunVerticalFraction = sunVerticalFraction,
        sunHorizontalFraction = sunHorizontalFraction,
    )
}

private fun classifySolarPhase(elevation: Double, hourAngleDegrees: Double): SolarPhase = when {
    elevation <= -12.0 -> SolarPhase.Night
    elevation >= 14.0 -> SolarPhase.Day
    normalizeSignedDegrees(hourAngleDegrees) < 0.0 -> SolarPhase.Sunrise
    else -> SolarPhase.Sunset
}

private data class SolarPaletteAnchor(
    val stops: List<SolarRgb>,
    val sunColor: SolarRgb,
    val sunAlpha: Float,
)

// All anchors are deliberately darkened for low-glare AMOLED nightstand comfort (no bright whites).
private val DeepNightAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(2, 3, 10),
        SolarRgb(4, 7, 19),
        SolarRgb(7, 12, 29),
        SolarRgb(10, 17, 40),
    ),
    sunColor = SolarRgb(21, 32, 66),
    sunAlpha = 0f,
)

// Sunrise progression: twilight violet -> warm orange -> daytime sky blue.
private val DawnVioletAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(13, 10, 32),
        SolarRgb(31, 18, 56),
        SolarRgb(58, 27, 68),
        SolarRgb(76, 36, 52),
    ),
    sunColor = SolarRgb(128, 62, 54),
    sunAlpha = 0.16f,
)

private val SunriseHorizonAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(21, 16, 46),
        SolarRgb(46, 26, 68),
        SolarRgb(94, 44, 54),
        SolarRgb(136, 68, 34),
    ),
    sunColor = SolarRgb(176, 98, 46),
    sunAlpha = 0.36f,
)

private val MorningWarmAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(16, 29, 58),
        SolarRgb(30, 50, 82),
        SolarRgb(62, 70, 88),
        SolarRgb(118, 78, 52),
    ),
    sunColor = SolarRgb(166, 118, 66),
    sunAlpha = 0.38f,
)

// Sunset progression: daytime sky -> warm orange -> rose -> violet -> deep night.
private val EveningGoldenAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(20, 30, 62),
        SolarRgb(52, 36, 72),
        SolarRgb(108, 52, 56),
        SolarRgb(144, 74, 38),
    ),
    sunColor = SolarRgb(180, 96, 48),
    sunAlpha = 0.38f,
)

private val SunsetRoseAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(24, 16, 48),
        SolarRgb(66, 28, 74),
        SolarRgb(118, 42, 74),
        SolarRgb(134, 58, 48),
    ),
    sunColor = SolarRgb(174, 76, 72),
    sunAlpha = 0.34f,
)

private val DuskVioletAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(12, 10, 30),
        SolarRgb(34, 17, 54),
        SolarRgb(58, 24, 68),
        SolarRgb(44, 22, 58),
    ),
    sunColor = SolarRgb(112, 46, 78),
    sunAlpha = 0.14f,
)

// Day progression: warm sky blue -> clear muted sky blue with soft diffused sun orb.
private val LowDayAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(11, 29, 60),
        SolarRgb(19, 49, 88),
        SolarRgb(31, 71, 111),
        SolarRgb(50, 93, 124),
    ),
    sunColor = SolarRgb(154, 134, 88),
    sunAlpha = 0.34f,
)

private val HighDayAnchor = SolarPaletteAnchor(
    stops = listOf(
        SolarRgb(14, 38, 74),
        SolarRgb(24, 62, 108),
        SolarRgb(38, 86, 134),
        SolarRgb(58, 108, 146),
    ),
    sunColor = SolarRgb(166, 148, 102),
    sunAlpha = 0.38f,
)

private fun sampleMorningAnchor(elevation: Double): SolarPaletteAnchor = when {
    elevation <= -18.0 -> DeepNightAnchor
    elevation < -7.5 -> lerpAnchor(DeepNightAnchor, DawnVioletAnchor, smoothStep(-18.0, -7.5, elevation))
    elevation < 2.0 -> lerpAnchor(DawnVioletAnchor, SunriseHorizonAnchor, smoothStep(-7.5, 2.0, elevation))
    elevation < 9.0 -> lerpAnchor(SunriseHorizonAnchor, MorningWarmAnchor, smoothStep(2.0, 9.0, elevation))
    elevation < 24.0 -> lerpAnchor(MorningWarmAnchor, LowDayAnchor, smoothStep(9.0, 24.0, elevation))
    elevation < 55.0 -> lerpAnchor(LowDayAnchor, HighDayAnchor, smoothStep(24.0, 55.0, elevation))
    else -> HighDayAnchor
}

private fun sampleEveningAnchor(elevation: Double): SolarPaletteAnchor = when {
    elevation <= -18.0 -> DeepNightAnchor
    elevation < -10.0 -> lerpAnchor(DeepNightAnchor, DuskVioletAnchor, smoothStep(-18.0, -10.0, elevation))
    elevation < 3.5 -> lerpAnchor(DuskVioletAnchor, SunsetRoseAnchor, smoothStep(-10.0, 3.5, elevation))
    elevation < 8.5 -> lerpAnchor(SunsetRoseAnchor, EveningGoldenAnchor, smoothStep(3.5, 8.5, elevation))
    elevation < 24.0 -> lerpAnchor(EveningGoldenAnchor, LowDayAnchor, smoothStep(8.5, 24.0, elevation))
    elevation < 55.0 -> lerpAnchor(LowDayAnchor, HighDayAnchor, smoothStep(24.0, 55.0, elevation))
    else -> HighDayAnchor
}

private fun lerpAnchor(
    a: SolarPaletteAnchor,
    b: SolarPaletteAnchor,
    t: Float,
): SolarPaletteAnchor {
    val clamped = t.coerceIn(0f, 1f)
    return SolarPaletteAnchor(
        stops = a.stops.indices.map { i -> lerpRgb(a.stops[i], b.stops[i], clamped) },
        sunColor = lerpRgb(a.sunColor, b.sunColor, clamped),
        sunAlpha = a.sunAlpha + (b.sunAlpha - a.sunAlpha) * clamped,
    )
}

private fun expandStops(anchors: List<SolarRgb>, count: Int): List<SolarRgb> {
    if (anchors.size <= 1 || count <= 1) return anchors
    val maxAnchor = anchors.lastIndex
    return List(count) { idx ->
        val position = idx.toFloat() / (count - 1).toFloat() * maxAnchor
        val lower = floor(position.toDouble()).toInt().coerceIn(0, maxAnchor)
        val upper = (lower + 1).coerceAtMost(maxAnchor)
        val frac = position - lower
        lerpRgb(anchors[lower], anchors[upper], frac)
    }
}

private fun lerpRgb(a: SolarRgb, b: SolarRgb, t: Float): SolarRgb {
    val f = t.coerceIn(0f, 1f)
    return SolarRgb(
        r = (a.r + (b.r - a.r) * f).roundToInt().coerceIn(0, 255),
        g = (a.g + (b.g - a.g) * f).roundToInt().coerceIn(0, 255),
        b = (a.b + (b.b - a.b) * f).roundToInt().coerceIn(0, 255),
    )
}

private fun smoothStep(edge0: Double, edge1: Double, x: Double): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
    return (t * t * (3.0 - 2.0 * t)).toFloat()
}

private fun equationOfTimeMinutes(gamma: Double): Double =
    229.18 * (
        0.000075 +
            0.001868 * cos(gamma) -
            0.032077 * sin(gamma) -
            0.014615 * cos(2.0 * gamma) -
            0.040849 * sin(2.0 * gamma)
        )

private fun solarDeclinationRadians(gamma: Double): Double =
    0.006918 -
        0.399912 * cos(gamma) +
        0.070257 * sin(gamma) -
        0.006758 * cos(2.0 * gamma) +
        0.000907 * sin(2.0 * gamma) -
        0.002697 * cos(3.0 * gamma) +
        0.00148 * sin(3.0 * gamma)

private fun positiveMod(value: Double, modulus: Double): Double {
    val rem = value % modulus
    return if (rem < 0.0) rem + modulus else rem
}

private fun normalizeSignedDegrees(degrees: Double): Double {
    val wrapped = positiveMod(degrees + 180.0, 360.0) - 180.0
    return if (wrapped == 180.0) -180.0 else wrapped
}

private fun minutesToLocalTime(minutes: Double): LocalTime {
    val wrappedSeconds = (positiveMod(minutes, MINUTES_PER_DAY) * 60.0).roundToInt() % 86_400
    return LocalTime.ofSecondOfDay(wrappedSeconds.toLong())
}
