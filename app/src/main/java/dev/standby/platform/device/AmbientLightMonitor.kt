package dev.standby.platform.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.getSystemService
import dev.standby.domain.AmbientLightReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

class AmbientLightMonitor(context: Context) {
    private val appContext = context.applicationContext

    fun isSensorAvailable(): Boolean {
        val sensorManager = appContext.getSystemService<SensorManager>() ?: return false
        return sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT) != null
    }

    fun observeLight(): Flow<AmbientLightReading> = callbackFlow {
        val sensorManager = appContext.getSystemService<SensorManager>()
        if (sensorManager == null) {
            trySend(AmbientLightReading.Unavailable)
            close()
            return@callbackFlow
        }

        val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (lightSensor == null) {
            trySend(AmbientLightReading.Unavailable)
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val lux = event.values.firstOrNull() ?: return
                if (!lux.isFinite()) return
                trySend(AmbientLightReading.Sample(lux.coerceAtLeast(0f)))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = sensorManager.registerListener(
            listener,
            lightSensor,
            SensorManager.SENSOR_DELAY_NORMAL,
        )
        if (!registered) {
            trySend(AmbientLightReading.Unavailable)
            close()
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }.distinctUntilChanged()
}
