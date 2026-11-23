package dev.standby.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class OrientationClassifierTest {
    @Test
    fun verticalVectorIsPortrait() {
        assertEquals(
            DeviceOrientation.Portrait,
            OrientationClassifier.classify(x = 0f, y = 9.81f, z = 0f, previous = DeviceOrientation.Unknown),
        )
    }

    @Test
    fun lateralTiltInEitherDirectionIsLandscape() {
        assertEquals(
            DeviceOrientation.LandscapeRight,
            OrientationClassifier.classify(x = 9.81f, y = 0f, z = 0f, previous = DeviceOrientation.Portrait),
        )
        assertEquals(
            DeviceOrientation.LandscapeLeft,
            OrientationClassifier.classify(x = -9.81f, y = 0f, z = 0f, previous = DeviceOrientation.Portrait),
        )
    }

    @Test
    fun faceUpAndFaceDownVectorsAreFlat() {
        assertEquals(
            DeviceOrientation.Flat,
            OrientationClassifier.classify(x = 0f, y = 0f, z = 9.81f, previous = DeviceOrientation.Portrait),
        )
        assertEquals(
            DeviceOrientation.Flat,
            OrientationClassifier.classify(x = 0f, y = 0f, z = -9.81f, previous = DeviceOrientation.LandscapeLeft),
        )
    }

    @Test
    fun fortyFiveDegreeTiltRetainsPortraitState() {
        val component = 9.81f / kotlin.math.sqrt(2f)
        assertEquals(
            DeviceOrientation.Portrait,
            OrientationClassifier.classify(
                x = component,
                y = component,
                z = 0f,
                previous = DeviceOrientation.Portrait,
            ),
        )
    }

    @Test
    fun fortyFiveDegreeTiltRetainsLandscapeState() {
        val component = 9.81f / kotlin.math.sqrt(2f)
        assertEquals(
            DeviceOrientation.LandscapeLeft,
            OrientationClassifier.classify(
                x = -component,
                y = component,
                z = 0f,
                previous = DeviceOrientation.LandscapeLeft,
            ),
        )
        assertEquals(
            DeviceOrientation.LandscapeRight,
            OrientationClassifier.classify(
                x = component,
                y = component,
                z = 0f,
                previous = DeviceOrientation.LandscapeRight,
            ),
        )
    }

    @Test
    fun zeroVectorIsUnknown() {
        assertEquals(
            DeviceOrientation.Unknown,
            OrientationClassifier.classify(x = 0f, y = 0f, z = 0f, previous = DeviceOrientation.Portrait),
        )
    }
}
