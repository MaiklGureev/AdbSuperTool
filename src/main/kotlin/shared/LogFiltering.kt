package ru.gureev.shared

import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine

internal object LogFiltering {
    fun apply(lines: List<LogLine>, levels: String, query: String): List<LogLine> =
        lines.filter { line ->
            val level = line.level
            (if (level == null) levels.length == LogLevel.entries.size else level.code in levels) &&
                line.text.contains(query, ignoreCase = true)
        }
}
