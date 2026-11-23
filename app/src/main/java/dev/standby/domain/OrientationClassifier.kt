package dev.standby.domain

import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Classifies a gravity vector without Android dependencies.
 *
 * Flat means the phone is within 20 degrees of face-up or face-down. A landscape side is entered
 * above 60 degrees of lateral tilt and exited below 30 degrees; the interval between those
 * thresholds retains [previous]. Callers should pass the latest non-flat classification as [previous].
 */
object OrientationClassifier {
    private const val FLAT_VERTICAL_GRAVITY_RATIO = 0.9396926f // cos(20°)
    private const val LANDSCAPE_ENTER_DEGREES = 60.0
    private const val LANDSCAPE_EXIT_DEGREES = 30.0

    fun classify(x: Float, y: Float, z: Float, previous: DeviceOrientation): DeviceOrientation {
        val magnitude = sqrt(x * x + y * y + z * z)
        if (magnitude <= 0f) return DeviceOrientation.Unknown

        if (kotlin.math.abs(z) / magnitude >= FLAT_VERTICAL_GRAVITY_RATIO) {
            return DeviceOrientation.Flat
        }

        val lateralAngle = Math.toDegrees(atan2(kotlin.math.abs(x), kotlin.math.abs(y)).toDouble())
        val landscapeSide = if (x < 0f) {
            DeviceOrientation.LandscapeLeft
        } else {
            DeviceOrientation.LandscapeRight
        }
        return when {
            lateralAngle > LANDSCAPE_ENTER_DEGREES -> landscapeSide
            lateralAngle < LANDSCAPE_EXIT_DEGREES -> DeviceOrientation.Portrait
            previous == DeviceOrientation.Portrait || previous.isLandscape -> previous
            else -> DeviceOrientation.Unknown
        }
    }
}
