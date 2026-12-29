package ru.gureev.adb

import ru.gureev.model.AndroidProcess
import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message

internal object AndroidProcesses {
    val listArgs = listOf(
        "shell", "ps", "-A", "-o", "USER,PID,PPID,VSZ,RSS,TTY,STAT,TIME,NAME",
    )
    val fallbackListArgs = listOf("shell", "ps", "-A")

    fun parse(output: String): List<AndroidProcess> {
        val lines = output.lines()
        val headerIndex = lines.indexOfFirst { line ->
            val columns = line.trim().split(WHITESPACE)
            "PID" in columns && columns.any { it in NAME_COLUMNS }
        }
        if (headerIndex < 0) return emptyList()

        val headers = lines[headerIndex].trim().split(WHITESPACE).map(String::uppercase)
        return lines.drop(headerIndex + 1).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val values = line.trim().split(WHITESPACE, limit = headers.size)
            fun value(vararg names: String): String? {
                val index = headers.indexOfFirst { it in names }
                return values.getOrNull(index)?.takeIf(String::isNotBlank)
            }

            val pid = value("PID")?.toIntOrNull() ?: return@mapNotNull null
            val name = value(*NAME_COLUMNS.toTypedArray()) ?: values.lastOrNull() ?: return@mapNotNull null
            AndroidProcess(
                user = value("USER") ?: "—",
                pid = pid,
                parentPid = value("PPID")?.toIntOrNull(),
                virtualSizeKb = value("VSZ")?.toLongOrNull(),
                residentSizeKb = value("RSS")?.toLongOrNull(),
                terminal = value("TTY"),
                state = value("STAT", "S"),
                cpuTime = value("TIME"),
                name = name,
            )
        }
    }

    fun terminationArgs(process: AndroidProcess, force: Boolean): List<String> {
        val packageName = process.packageName
        return if (packageName != null) {
            listOf("shell", "am", "force-stop", AdbShell.quote(packageName))
        } else {
            signalArgs(listOf(process.pid), force)
        }
    }

    fun signalArgs(pids: Collection<Int>, force: Boolean): List<String> {
        val targets = pids.distinct()
        require(targets.isNotEmpty() && targets.all { it > 0 }) { message("processes.invalidPid") }
        return listOf("shell", "kill", if (force) "-KILL" else "-TERM") + targets.map(Int::toString)
    }

    fun priorityArgs(pid: Int, priority: Int): List<String> {
        require(pid > 0) { message("processes.invalidPid") }
        require(priority in -20..19) { message("processes.invalidPriority") }
        return listOf("shell", "renice", priority.toString(), "-p", pid.toString())
    }

    fun csv(processes: List<AndroidProcess>): String = buildString {
        appendLine("USER,PID,PPID,VSZ_KB,RSS_KB,TTY,STATE,CPU_TIME,NAME")
        for (process in processes) {
            appendLine(
                listOf(
                    process.user,
                    process.pid.toString(),
                    process.parentPid?.toString().orEmpty(),
                    process.virtualSizeKb?.toString().orEmpty(),
                    process.residentSizeKb?.toString().orEmpty(),
                    process.terminal.orEmpty(),
                    process.state.orEmpty(),
                    process.cpuTime.orEmpty(),
                    process.name,
                ).joinToString(",", transform = ::csvValue),
            )
        }
    }

    private fun csvValue(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else value

    private val WHITESPACE = Regex("\\s+")
    private val NAME_COLUMNS = setOf("NAME", "CMD", "COMMAND", "ARGS")
}
