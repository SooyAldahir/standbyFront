package dev.standby.domain.model

enum class ChargingSource {
    None,
    Ac,
    Usb,
    Wireless,
    Dock,
}

enum class BatteryChargingState {
    Discharging,
    Charging,
    ChargingAc,
    ChargingUsb,
    ChargingWireless,
    ChargingDock,
    Full,
    NotChargingPlugged,
}

data class BatteryStatus(
    val levelPercent: Int,
    val chargingState: BatteryChargingState,
    val chargingSource: ChargingSource,
) {
    val isCharging: Boolean
        get() = when (chargingState) {
            BatteryChargingState.Charging,
            BatteryChargingState.ChargingAc,
            BatteryChargingState.ChargingUsb,
            BatteryChargingState.ChargingWireless,
            BatteryChargingState.ChargingDock -> true

            BatteryChargingState.Discharging,
            BatteryChargingState.Full,
            BatteryChargingState.NotChargingPlugged -> false
        }
}
