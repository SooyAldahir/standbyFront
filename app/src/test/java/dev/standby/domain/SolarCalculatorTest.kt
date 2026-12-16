package dev.standby.domain

import dev.standby.domain.model.SavedWeatherLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs

class SolarCalculatorTest {

    @Test
    fun resolveSolarCoordinates_usesSavedWeatherLocationWhenAvailable() {
        val saved = SavedWeatherLocation("Madrid", 40.42, -3.70)
        val coords = resolveSolarCoordinates(saved, ZoneOffset.ofHours(-6))

        assertEquals(40.42, coords.latitude, 0.001)
        assertEquals(-3.70, coords.longitude, 0.001)
        assertFalse(coords.isTimezoneFallback)
    }

    @Test
    fun resolveSolarCoordinates_fallsBackToTimezoneApproximation() {
        val utcMinus6 = resolveSolarCoordinates(null, ZoneOffset.ofHours(-6))
        assertEquals(20.0, utcMinus6.latitude, 0.001)
        assertEquals(-90.0, utcMinus6.longitude, 0.001)
        assertTrue(utcMinus6.isTimezoneFallback)

        val india = resolveSolarCoordinates(null, ZoneOffset.ofHoursMinutes(5, 30))
        assertEquals(20.0, india.latitude, 0.001)
        assertEquals(82.5, india.longitude, 0.001)
        assertTrue(india.isTimezoneFallback)
    }

    @Test
    fun computeSolarPosition_equinoxAtEquator_matchesNoonMidnightSunriseAndSunset() {
        val equator = SolarCoordinates(latitude = 0.0, longitude = 0.0, isTimezoneFallback = false)
        val noon = computeSolarPosition(
            ZonedDateTime.of(2026, 3, 20, 12, 7, 0, 0, ZoneOffset.UTC),
            equator,
        )
        val midnight = computeSolarPosition(
            ZonedDateTime.of(2026, 3, 20, 0, 7, 0, 0, ZoneOffset.UTC),
            equator,
        )

        assertTrue("Expected near-zenith elevation at equinox noon, got ${noon.elevationDegrees}", noon.elevationDegrees > 87.0)
        assertTrue("Expected deep negative elevation at equinox midnight, got ${midnight.elevationDegrees}", midnight.elevationDegrees < -87.0)
        assertNotNull(noon.sunrise)
        assertNotNull(noon.sunset)
        assertEquals(6, noon.sunrise!!.hour)
        assertEquals(18, noon.sunset!!.hour)
    }

    @Test
    fun computeSolarPosition_madridSummerSolstice_matchesKnownSolarGeometry() {
        val madrid = SolarCoordinates(latitude = 40.42, longitude = -3.70, isTimezoneFallback = false)
        val zone = ZoneOffset.ofHours(2)
        val solarNoonSample = computeSolarPosition(
            ZonedDateTime.of(2026, 6, 21, 14, 16, 0, 0, zone),
            madrid,
        )

        // Expected peak elevation: 90 - (40.42 - 23.44) ≈ 73.0°
        assertEquals(73.0, solarNoonSample.elevationDegrees, 1.5)
        assertNotNull(solarNoonSample.sunrise)
        assertNotNull(solarNoonSample.sunset)

        val sunriseMinutes = solarNoonSample.sunrise!!.hour * 60 + solarNoonSample.sunrise!!.minute
        val sunsetMinutes = solarNoonSample.sunset!!.hour * 60 + solarNoonSample.sunset!!.minute
        // Madrid summer solstice sunrise ~06:44 (404 min), sunset ~21:48 (1308 min).
        assertEquals(404.0, sunriseMinutes.toDouble(), 8.0)
        assertEquals(1308.0, sunsetMinutes.toDouble(), 8.0)
    }

    @Test
    fun computeSolarPosition_southernHemisphereJune_hasWinterGeometry() {
        val buenosAires = SolarCoordinates(latitude = -34.60, longitude = -58.38, isTimezoneFallback = false)
        val zone = ZoneOffset.ofHours(-3)
        val noon = computeSolarPosition(
            ZonedDateTime.of(2026, 6, 21, 12, 55, 0, 0, zone),
            buenosAires,
        )

        // Expected peak elevation: 90 - (34.60 + 23.44) ≈ 32.0°
        assertEquals(32.0, noon.elevationDegrees, 1.8)
        assertNotNull(noon.sunrise)
        assertNotNull(noon.sunset)
        val dayMinutes = Duration.between(noon.sunrise, noon.sunset).toMinutes()
        assertTrue("Expected short winter day (< 10.5 h), got $dayMinutes min", dayMinutes in 540..630)
    }

    @Test
    fun computeSolarPosition_polarSummerAndWinter_returnNullSunriseAndSunset() {
        val svalbard = SolarCoordinates(latitude = 78.22, longitude = 15.63, isTimezoneFallback = false)
        val summerMidnight = computeSolarPosition(
            ZonedDateTime.of(2026, 6, 21, 0, 0, 0, 0, ZoneOffset.ofHours(2)),
            svalbard,
        )
        val winterNoon = computeSolarPosition(
            ZonedDateTime.of(2026, 12, 21, 12, 0, 0, 0, ZoneOffset.ofHours(1)),
            svalbard,
        )

        assertNull(summerMidnight.sunrise)
        assertNull(summerMidnight.sunset)
        assertTrue(summerMidnight.elevationDegrees > 5.0)

        assertNull(winterNoon.sunrise)
        assertNull(winterNoon.sunset)
        assertTrue(winterNoon.elevationDegrees < -5.0)
    }

    @Test
    fun computeSolarPosition_mismatchedLocationAndTimezone_handlesWrapSafely() {
        val tokyo = SolarCoordinates(latitude = 35.68, longitude = 139.65, isTimezoneFallback = false)
        val result = computeSolarPosition(
            ZonedDateTime.of(2026, 9, 22, 10, 0, 0, 0, ZoneOffset.ofHours(-8)),
            tokyo,
        )

        assertTrue(result.elevationDegrees.isFinite())
        assertTrue(result.hourAngleDegrees in -180.0..180.0)
        assertNotNull(result.sunrise)
        assertNotNull(result.sunset)
    }

    @Test
    fun solarPaletteFor_mapsPhasesToDistinctCharacterAndNightstandSafeBrightness() {
        val night = solarPaletteFor(elevationDegrees = -30.0, hourAngleDegrees = -170.0)
        val sunrise = solarPaletteFor(elevationDegrees = 1.0, hourAngleDegrees = -90.0)
        val day = solarPaletteFor(elevationDegrees = 48.0, hourAngleDegrees = 0.0)
        val sunset = solarPaletteFor(elevationDegrees = -1.0, hourAngleDegrees = 90.0)

        assertEquals(SolarPhase.Night, night.phase)
        assertEquals(0f, night.sunGlowAlpha, 0.001f)
        assertTrue(night.gradientStops.all { it.b >= it.r && it.relativeLuminance() < 0.02 })

        assertEquals(SolarPhase.Sunrise, sunrise.phase)
        assertTrue(sunrise.sunGlowAlpha > 0.2f)
        // Sunrise bottom is warm orange (R > B), top is violet/blueish (B > G).
        assertTrue(sunrise.gradientStops.last().r > sunrise.gradientStops.last().b)
        assertTrue(sunrise.gradientStops.first().b > sunrise.gradientStops.first().g)

        assertEquals(SolarPhase.Day, day.phase)
        assertTrue(day.sunGlowAlpha > 0.2f)
        // Day sky is predominantly blue across stops and sun sits higher than at sunrise.
        assertTrue(day.gradientStops.all { it.b > it.r })
        assertTrue(day.sunVerticalFraction < sunrise.sunVerticalFraction)

        assertEquals(SolarPhase.Sunset, sunset.phase)
        assertTrue(sunset.sunGlowAlpha > 0.2f)
        // Sunset features warm/rose reds near lower half and violet toward the top.
        assertTrue(sunset.gradientStops.last().r > sunset.gradientStops.last().g)
        assertTrue(sunset.gradientStops.first().b > sunset.gradientStops.first().g)

        // Multi-stop anti-banding & dark nightstand-safe luminance ceiling (no bright whites).
        listOf(night, sunrise, day, sunset).forEach { palette ->
            assertTrue("Expected >= 7 gradient stops to reduce banding", palette.gradientStops.size >= 7)
            palette.gradientStops.forEach { stop ->
                assertTrue(
                    "Stop $stop is too bright for nightstand use (L=${stop.relativeLuminance()})",
                    stop.relativeLuminance() < 0.22,
                )
            }
            assertTrue(palette.sunGlowAlpha <= 0.42f)
        }
    }

    @Test
    fun solarPaletteFor_transitionsContinuouslyAcrossEntireDayWithoutJumps() {
        val madrid = SolarCoordinates(latitude = 40.42, longitude = -3.70, isTimezoneFallback = false)
        val start = ZonedDateTime.of(2026, 6, 21, 0, 0, 0, 0, ZoneOffset.ofHours(2))
        assertContinuousDayTransitions(madrid, start)
    }

    @Test
    fun solarPaletteFor_highLatitudeSummer_transitionsContinuouslyWithoutJumps() {
        val oslo = SolarCoordinates(latitude = 59.91, longitude = 10.75, isTimezoneFallback = false)
        val start = ZonedDateTime.of(2026, 6, 21, 0, 0, 0, 0, ZoneOffset.ofHours(2))
        assertContinuousDayTransitions(oslo, start)
    }

    @Test
    fun solarPaletteFor_winterSolstice_transitionsContinuouslyWithoutJumps() {
        val madrid = SolarCoordinates(latitude = 40.42, longitude = -3.70, isTimezoneFallback = false)
        val start = ZonedDateTime.of(2026, 12, 21, 0, 0, 0, 0, ZoneOffset.ofHours(1))
        assertContinuousDayTransitions(madrid, start)
    }

    @Test
    fun solarPaletteFor_equatorEquinox_transitionsContinuouslyWithoutJumps() {
        val equator = SolarCoordinates(latitude = 0.0, longitude = 0.0, isTimezoneFallback = false)
        val start = ZonedDateTime.of(2026, 3, 20, 0, 0, 0, 0, ZoneOffset.UTC)
        assertContinuousDayTransitions(equator, start)
    }

    private fun assertContinuousDayTransitions(
        coordinates: SolarCoordinates,
        start: ZonedDateTime,
    ) {
        var previous = solarPaletteFor(computeSolarPosition(start, coordinates))
        for (minute in 5..1440 step 5) {
            val current = solarPaletteFor(computeSolarPosition(start.plusMinutes(minute.toLong()), coordinates))
            assertEquals(previous.gradientStops.size, current.gradientStops.size)
            previous.gradientStops.indices.forEach { i ->
                val a = previous.gradientStops[i]
                val b = current.gradientStops[i]
                assertTrue("Jump in R at min $minute stop $i: $a -> $b", abs(a.r - b.r) <= 14)
                assertTrue("Jump in G at min $minute stop $i: $a -> $b", abs(a.g - b.g) <= 14)
                assertTrue("Jump in B at min $minute stop $i: $a -> $b", abs(a.b - b.b) <= 14)
            }
            assertTrue(
                "Jump in sun glow alpha at min $minute",
                abs(previous.sunGlowAlpha - current.sunGlowAlpha) <= 0.08f,
            )
            assertTrue(
                "Jump in sun vertical position at min $minute",
                abs(previous.sunVerticalFraction - current.sunVerticalFraction) <= 0.05f,
            )
            previous = current
        }
    }
}
