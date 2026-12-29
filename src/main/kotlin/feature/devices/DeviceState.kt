package ru.gureev.feature.devices

import ru.gureev.model.Device

internal sealed interface DeviceState {
    data object Loading : DeviceState
    data object MissingAdb : DeviceState
    data class Failed(val message: String) : DeviceState
    data class Available(val devices: List<Device>, val selected: Device?) : DeviceState
}
