package ru.gureev.viewmodel

import ru.gureev.model.AndroidApp
import ru.gureev.model.Device
import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.model.Tool
import ru.gureev.shared.LogFiltering
import ru.gureev.shared.Messages.message
import java.nio.file.Path

internal enum class Theme(val title: String) { System(message("theme.system")), Light(message("theme.light")), Dark(message("theme.dark")) }

internal sealed interface DeviceState {
    data object Loading : DeviceState
    data object MissingAdb : DeviceState
    data class Failed(val message: String) : DeviceState
    data class Available(val devices: List<Device>, val selected: Device?) : DeviceState
}

internal sealed interface Activity {
    data object Idle : Activity
    data class Running(val title: String) : Activity
    data class Done(val title: String) : Activity
    data class Failed(val message: String) : Activity
}

internal data class WorkbenchState(
    val devices: DeviceState = DeviceState.Loading,
    val paths: Map<Tool, Path> = emptyMap(),
    val apps: List<AndroidApp> = emptyList(),
    val activity: Activity = Activity.Idle,
    val screen: Activity = Activity.Idle,
    val logcat: Activity = Activity.Idle,
    val output: String = "",
    val screenOutput: String = "",
    val logs: List<LogLine> = emptyList(),
    val logFilters: LogcatFilters = LogcatFilters(),
    val theme: Theme = Theme.System,
) {
    val device: Device? get() = (devices as? DeviceState.Available)?.selected
}

internal data class LogcatFilters(
    val buffer: String = "main",
    val levels: String = LogLevel.entries.joinToString("") { it.code.toString() },
    val packageName: String = "",
    val uid: String = "",
    val pid: String = "",
    val query: String = "",
    val follow: Boolean = true,
) {
    fun applyTo(logs: List<LogLine>): List<LogLine> = LogFiltering.apply(logs, levels, query)
}
