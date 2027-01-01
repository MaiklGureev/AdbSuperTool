package ru.gureev.feature.logcat

import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.shared.LogFiltering
import ru.gureev.workbench.Activity

internal val logBufferCapacities = listOf(5_000, 10_000, 25_000, 50_000, 100_000)

internal data class LogcatState(
    val activity: Activity = Activity.Idle,
    val entries: List<LogLine> = emptyList(),
    val bufferCapacity: Int = LogLine.BUFFER_CAPACITY,
    val filters: LogcatFilters = LogcatFilters(),
)

internal fun appendLogLines(
    entries: List<LogLine>,
    pending: Collection<LogLine>,
    capacity: Int,
): List<LogLine> {
    require(capacity > 0)
    return (entries + pending).takeLast(capacity)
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
