package dev.standby.domain

enum class DeviceOrientation {
    Portrait,
    LandscapeLeft,
    LandscapeRight,
    Flat,
    Unknown;

    val isLandscape: Boolean
        get() = this == LandscapeLeft || this == LandscapeRight
}
