package dev.standby.domain

import dev.standby.domain.model.BatteryChargingState
import dev.standby.domain.model.ChargingSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryStatusMapperTest {

    @Test
    fun invalidExtras_returnNull() {
        assertNull(mapBatteryStatus(level = -1, scale = 100, status = BatteryStatusCodes.STATUS_CHARGING, plugged = 1))
        assertNull(mapBatteryStatus(level = 50, scale = 0, status = BatteryStatusCodes.STATUS_CHARGING, plugged = 1))
    }

    @Test
    fun chargingSourcesAndSamsungNotChargingPlugged_mapCorrectly() {
        val wireless = mapBatteryStatus(
            level = 78,
            scale = 100,
            status = BatteryStatusCodes.STATUS_CHARGING,
            plugged = BatteryStatusCodes.PLUGGED_WIRELESS,
        )
        assertEquals(78, wireless?.levelPercent)
        assertEquals(BatteryChargingState.ChargingWireless, wireless?.chargingState)
        assertEquals(ChargingSource.Wireless, wireless?.chargingSource)
        assertTrue(wireless?.isCharging == true)

        val ac = mapBatteryStatus(
            level = 42,
            scale = 100,
            status = BatteryStatusCodes.STATUS_CHARGING,
            plugged = BatteryStatusCodes.PLUGGED_AC,
        )
        assertEquals(BatteryChargingState.ChargingAc, ac?.chargingState)
        assertEquals(ChargingSource.Ac, ac?.chargingSource)

        val usb = mapBatteryStatus(
            level = 30,
            scale = 100,
            status = BatteryStatusCodes.STATUS_CHARGING,
            plugged = BatteryStatusCodes.PLUGGED_USB,
        )
        assertEquals(BatteryChargingState.ChargingUsb, usb?.chargingState)

        val pausedAt80 = mapBatteryStatus(
            level = 80,
            scale = 100,
            status = BatteryStatusCodes.STATUS_NOT_CHARGING,
            plugged = BatteryStatusCodes.PLUGGED_AC,
        )
        assertEquals(BatteryChargingState.NotChargingPlugged, pausedAt80?.chargingState)
        assertFalse(pausedAt80?.isCharging == true)

        val full = mapBatteryStatus(
            level = 100,
            scale = 100,
            status = BatteryStatusCodes.STATUS_FULL,
            plugged = BatteryStatusCodes.PLUGGED_AC,
        )
        assertEquals(BatteryChargingState.Full, full?.chargingState)
        assertFalse(full?.isCharging == true)

        val discharging = mapBatteryStatus(
            level = 65,
            scale = 100,
            status = BatteryStatusCodes.STATUS_DISCHARGING,
            plugged = BatteryStatusCodes.PLUGGED_NONE,
        )
        assertEquals(BatteryChargingState.Discharging, discharging?.chargingState)
        assertEquals(ChargingSource.None, discharging?.chargingSource)
    }
}
