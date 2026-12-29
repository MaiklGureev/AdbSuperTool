package ru.gureev.feature.devices

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.gureev.adb.AdbOutput
import ru.gureev.model.Device
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.WorkbenchRuntime

internal class DevicesViewModel(private val runtime: WorkbenchRuntime) {
    private var selectedSerial: String? = null
    private var refreshJob: Job? = null

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = runtime.scope.launch {
            while (isActive) {
                refreshDevices()
                delay(DEVICE_REFRESH_INTERVAL_MS)
            }
        }
    }

    private suspend fun refreshDevices() {
        val paths = withContext(Dispatchers.IO) {
            Tool.entries.mapNotNull { tool -> runtime.tools.find(tool)?.let { tool to it } }.toMap()
        }
        val devices = if (Tool.Adb !in paths) DeviceState.MissingAdb else {
            try {
                val items = AdbOutput.parseDevices(runtime.adb.text(null, listOf("devices", "-l")))
                val selected = items.firstOrNull { it.serial == selectedSerial }
                    ?: items.firstOrNull(Device::ready) ?: items.firstOrNull()
                DeviceState.Available(items, selected)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                DeviceState.Failed(failure.message.orEmpty())
            }
        }
        val before = runtime.state.device
        val after = (devices as? DeviceState.Available)?.selected
        if (before?.serial != after?.serial || before?.ready == true && after?.ready != true) {
            runtime.resetDeviceWork()
        }
        runtime.mutable.update { it.copy(paths = paths, devices = devices) }
    }

    fun select(device: Device) {
        val available = runtime.state.devices as? DeviceState.Available ?: return
        selectedSerial = device.serial
        if (available.selected != device) {
            runtime.resetDeviceWork()
            runtime.mutable.update { it.copy(devices = available.copy(selected = device)) }
        }
    }

    fun reconnect() = runtime.command(message("device.reconnectTask"), listOf("reconnect"), local = true)

    fun connectWifi(endpoint: String) = runtime.command(
        message("device.wifiTask"), listOf("connect", endpoint.trim()), local = true,
    )

    fun disconnectWifi(endpoint: String) = runtime.command(
        message("device.disconnectTask"), listOf("disconnect", endpoint.trim()), local = true,
    )

    fun pair(endpoint: String, code: String) = runtime.run(message("device.pairTask")) {
        require(code.matches(Regex("[0-9]{6}"))) { message("device.pairCodeInvalid") }
        runtime.adb.pair(endpoint.trim(), code).collect(runtime::append)
    }

    private companion object {
        const val DEVICE_REFRESH_INTERVAL_MS = 4_000L
    }
}
