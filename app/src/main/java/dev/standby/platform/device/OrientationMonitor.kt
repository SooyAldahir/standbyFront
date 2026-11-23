package dev.standby.platform.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dev.standby.domain.DeviceOrientation
import dev.standby.domain.OrientationClassifier
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class OrientationMonitor(context: Context) {
    private val appContext = context.applicationContext

    fun observeOrientation(): Flow<DeviceOrientation> = callbackFlow {
        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            trySend(DeviceOrientation.Unknown)
            close()
            return@callbackFlow
        }

        val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val sensor = gravitySensor ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor == null) {
            trySend(DeviceOrientation.Unknown)
            close()
            return@callbackFlow
        }

        val usesAccelerometer = gravitySensor == null
        var hasFilteredVector = false
        var filteredX = 0f
        var filteredY = 0f
        var filteredZ = 0f
        var previousNonFlat = DeviceOrientation.Unknown

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val values = event.values
                if (usesAccelerometer) {
                    if (!hasFilteredVector) {
                        filteredX = values[0]
                        filteredY = values[1]
                        filteredZ = values[2]
                        hasFilteredVector = true
                    } else {
                        // Low-pass filter: reject short movement spikes while retaining slow rotation.
                        filteredX = ACCELEROMETER_FILTER_ALPHA * filteredX +
                            (1f - ACCELEROMETER_FILTER_ALPHA) * values[0]
                        filteredY = ACCELEROMETER_FILTER_ALPHA * filteredY +
                            (1f - ACCELEROMETER_FILTER_ALPHA) * values[1]
                        filteredZ = ACCELEROMETER_FILTER_ALPHA * filteredZ +
                            (1f - ACCELEROMETER_FILTER_ALPHA) * values[2]
                    }
                } else {
                    filteredX = values[0]
                    filteredY = values[1]
                    filteredZ = values[2]
                }

                val classification = OrientationClassifier.classify(
                    x = filteredX,
                    y = filteredY,
                    z = filteredZ,
                    previous = previousNonFlat,
                )
                if (classification == DeviceOrientation.Portrait || classification.isLandscape) {
                    previousNonFlat = classification
                }
                trySend(classification)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = sensorManager.registerListener(
            listener,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL,
        )
        if (!registered) {
            trySend(DeviceOrientation.Unknown)
            close()
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }.distinctUntilChanged()

    private companion object {
        const val ACCELEROMETER_FILTER_ALPHA = 0.8f
    }
}
