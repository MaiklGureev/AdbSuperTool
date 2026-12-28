package ru.gureev.adb

import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.shared.Messages.message

internal object AdbLogcat {
    fun parseLine(text: String, previous: LogLevel?): LogLine {
        val header = threadTime.find(text)
        val level = when {
            header != null -> LogLevel.entries.first { it.code == header.groupValues[1].single() }
            text.startsWith("---------") -> null
            else -> previous
        }
        return LogLine(text, level)
    }

    fun arguments(buffer: String, uid: String?, pid: String): List<String> = buildList {
        addAll(listOf("logcat", "-v", "threadtime", "-b", buffer))
        if (uid != null) {
            require(uid.toIntOrNull()?.let { it >= 0 } == true) { message("logcat.uidInvalid") }
            add("--uid=$uid")
        }
        if (pid.isNotBlank()) {
            val process = pid.trim().toIntOrNull()
            require(process != null && process > 0) { message("logcat.pidInvalid") }
            add("--pid=$process")
        }
        add("*:V")
    }

    private val threadTime = Regex("""^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d+\s+\d+\s+\d+\s+([VDIWEF])\s""")
}
