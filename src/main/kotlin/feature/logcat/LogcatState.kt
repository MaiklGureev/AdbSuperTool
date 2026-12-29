package ru.gureev.feature.logcat

import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.shared.LogFiltering
import ru.gureev.workbench.Activity

internal data class LogcatState(
    val activity: Activity = Activity.Idle,
    val entries: List<LogLine> = emptyList(),
    val filters: LogcatFilters = LogcatFilters(),
)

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
