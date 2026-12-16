package dev.standby.platform.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.getSystemService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class AccelerationSample(
    val x: Float,
    val y: Float,
    val z: Float,
    val timestampMillis: Long,
)

class MotionMonitor(context: Context) {
    private val appContext = context.applicationContext

    fun isSensorAvailable(): Boolean {
        val sensorManager = appContext.getSystemService<SensorManager>() ?: return false
        return sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }

    fun observeAcceleration(): Flow<AccelerationSample> = callbackFlow {
        val sensorManager = appContext.getSystemService<SensorManager>()
        if (sensorManager == null) {
            close()
            return@callbackFlow
        }

        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelerometer == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return
                trySend(
                    AccelerationSample(
                        x = x,
                        y = y,
                        z = z,
                        timestampMillis = event.timestamp / NANOS_PER_MILLI,
                    ),
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = sensorManager.registerListener(
            listener,
            accelerometer,
            SensorManager.SENSOR_DELAY_NORMAL,
        )
        if (!registered) {
            close()
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
