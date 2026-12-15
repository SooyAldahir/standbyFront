package dev.standby.domain

import dev.standby.domain.model.BatteryChargingState
import dev.standby.domain.model.BatteryStatus
import dev.standby.domain.model.ChargingSource
import kotlin.math.roundToInt

/** Android BatteryManager status constants mirrored in pure domain to remain framework-independent. */
object BatteryStatusCodes {
    const val STATUS_UNKNOWN = 1
    const val STATUS_CHARGING = 2
    const val STATUS_DISCHARGING = 3
    const val STATUS_NOT_CHARGING = 4
    const val STATUS_FULL = 5

    const val PLUGGED_NONE = 0
    const val PLUGGED_AC = 1
    const val PLUGGED_USB = 2
    const val PLUGGED_WIRELESS = 4
    const val PLUGGED_DOCK = 8
}

fun mapBatteryStatus(
    level: Int,
    scale: Int,
    status: Int,
    plugged: Int,
): BatteryStatus? {
    if (level < 0 || scale <= 0) return null
    val percent = ((level.toDouble() * 100.0) / scale.toDouble()).roundToInt().coerceIn(0, 100)
    val source = mapChargingSource(plugged)
    val chargingState = when {
        status == BatteryStatusCodes.STATUS_FULL -> BatteryChargingState.Full
        status == BatteryStatusCodes.STATUS_CHARGING -> when (source) {
            ChargingSource.Wireless -> BatteryChargingState.ChargingWireless
            ChargingSource.Ac -> BatteryChargingState.ChargingAc
            ChargingSource.Usb -> BatteryChargingState.ChargingUsb
            ChargingSource.Dock -> BatteryChargingState.ChargingDock
            ChargingSource.None -> BatteryChargingState.Charging
        }
        status == BatteryStatusCodes.STATUS_NOT_CHARGING && source != ChargingSource.None ->
            BatteryChargingState.NotChargingPlugged
        else -> BatteryChargingState.Discharging
    }
    return BatteryStatus(
        levelPercent = percent,
        chargingState = chargingState,
        chargingSource = source,
    )
}

private fun mapChargingSource(plugged: Int): ChargingSource = when {
    plugged and BatteryStatusCodes.PLUGGED_WIRELESS != 0 -> ChargingSource.Wireless
    plugged and BatteryStatusCodes.PLUGGED_AC != 0 -> ChargingSource.Ac
    plugged and BatteryStatusCodes.PLUGGED_USB != 0 -> ChargingSource.Usb
    plugged and BatteryStatusCodes.PLUGGED_DOCK != 0 -> ChargingSource.Dock
    else -> ChargingSource.None
}
