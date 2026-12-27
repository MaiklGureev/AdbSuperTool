package ru.gureev

internal enum class LogLevel(val code: Char, val title: String) {
    Verbose('V', "Verbose"), Debug('D', "Debug"), Info('I', "Info"),
    Warn('W', "Warn"), Error('E', "Error"), Fatal('F', "Fatal"),
}

internal data class LogLine(val text: String, val level: LogLevel?)

private val threadTime = Regex("""^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d+\s+\d+\s+\d+\s+([VDIWEF])\s""")

internal fun logLine(text: String, previous: LogLevel?): LogLine {
    val header = threadTime.find(text)
    val level = when {
        header != null -> LogLevel.entries.first { it.code == header.groupValues[1].single() }
        text.startsWith("---------") -> null
        else -> previous
    }
    return LogLine(text, level)
}

internal fun filterLogLines(lines: List<LogLine>, levels: String, query: String): List<LogLine> =
    lines.filter { line ->
        val level = line.level
        (if (level == null) levels.length == LogLevel.entries.size else level.code in levels) &&
            line.text.contains(query, ignoreCase = true)
    }

internal fun logcatArgs(buffer: String, uid: String?, pid: String): List<String> = buildList {
    addAll(listOf("logcat", "-v", "threadtime", "-b", buffer))
    if (uid != null) {
        require(uid.toIntOrNull()?.let { it >= 0 } == true) { "UID должен быть неотрицательным числом." }
        add("--uid=$uid")
    }
    if (pid.isNotBlank()) {
        val process = pid.trim().toIntOrNull()
        require(process != null && process > 0) { "PID должен быть положительным числом." }
        add("--pid=$process")
    }
    add("*:V")
}
