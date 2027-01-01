package ru.gureev.feature.logcat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.gureev.adb.AdbLogcat
import ru.gureev.model.AndroidApp
import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.Activity
import ru.gureev.workbench.WorkbenchRuntime
import java.nio.file.Path

internal class LogcatViewModel(private val runtime: WorkbenchRuntime) {
    private var logcatJob: Job? = null

    fun pickLogBuffer(buffer: String) = updateLogFilters { copy(buffer = buffer) }

    fun setLogBufferCapacity(capacity: Int) {
        require(capacity in logBufferCapacities)
        runtime.mutable.update {
            it.copy(
                logcat = it.logcat.copy(
                    bufferCapacity = capacity,
                    entries = it.logcat.entries.takeLast(capacity),
                ),
            )
        }
    }

    fun pickLogApp(app: AndroidApp?) = updateLogFilters {
        copy(packageName = app?.packageName.orEmpty(), uid = app?.uid.orEmpty())
    }

    fun setLogUid(uid: String) = updateLogFilters {
        copy(uid = uid.filter(Char::isDigit), packageName = "")
    }

    fun setLogPid(pid: String) = updateLogFilters { copy(pid = pid.filter(Char::isDigit)) }

    fun setLogQuery(query: String) = updateLogFilters { copy(query = query) }

    fun toggleLogFollow() = updateLogFilters { copy(follow = !follow) }

    fun toggleLogLevel(level: LogLevel) = updateLogFilters {
        val code = level.code
        copy(levels = if (code in levels) levels.replace(code.toString(), "") else levels + code)
    }

    private fun updateLogFilters(transform: LogcatFilters.() -> LogcatFilters) {
        runtime.mutable.update {
            it.copy(logcat = it.logcat.copy(filters = it.logcat.filters.transform()))
        }
    }

    fun startLogcat() {
        if (logcatJob?.isActive == true) return
        val filters = runtime.state.logcat.filters
        runtime.mutable.update {
            it.copy(
                logcat = it.logcat.copy(
                    entries = emptyList(),
                    activity = Activity.Running(message("logcat.started")),
                ),
            )
        }
        logcatJob = runtime.scope.launch {
            try {
                val args = AdbLogcat.arguments(filters.buffer, filters.uid.ifBlank { null }, filters.pid)
                val serial = runtime.readySerial()
                val pending = ArrayDeque<LogLine>()
                var previous: LogLevel? = null
                val publisher = launch {
                    while (isActive) {
                        delay(LOG_PUBLISH_INTERVAL_MS)
                        if (pending.isNotEmpty()) {
                            runtime.mutable.update {
                                val entries = appendLogLines(it.logcat.entries, pending, it.logcat.bufferCapacity)
                                it.copy(logcat = it.logcat.copy(entries = entries))
                            }
                            pending.clear()
                        }
                    }
                }
                try {
                    runtime.adb.lines(serial, args).collect { line ->
                        val parsed = AdbLogcat.parseLine(line, previous)
                        previous = parsed.level
                        val capacity = runtime.state.logcat.bufferCapacity
                        while (pending.size >= capacity) pending.removeFirst()
                        pending.addLast(parsed)
                    }
                    runtime.mutable.update {
                        it.copy(logcat = it.logcat.copy(activity = Activity.Done(message("logcat.finished"))))
                    }
                } finally {
                    publisher.cancel()
                    if (isActive && pending.isNotEmpty()) {
                        runtime.mutable.update {
                            val entries = appendLogLines(it.logcat.entries, pending, it.logcat.bufferCapacity)
                            it.copy(logcat = it.logcat.copy(entries = entries))
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val failed = runtime.failed(message("navigation.logcat"), failure)
                runtime.mutable.update { it.copy(logcat = it.logcat.copy(activity = failed)) }
            }
        }
    }

    fun stopLogcat() {
        logcatJob?.cancel()
        runtime.mutable.update { it.copy(logcat = it.logcat.copy(activity = Activity.Idle)) }
    }

    fun reset() {
        stopLogcat()
        runtime.mutable.update {
            it.copy(
                logcat = it.logcat.copy(
                    entries = emptyList(),
                    filters = it.logcat.filters.copy(packageName = "", uid = "", pid = ""),
                ),
            )
        }
    }

    fun exportLogcat(target: Path) {
        val state = runtime.state.logcat
        runtime.exportText(
            message("logcat.export"),
            target,
            state.filters.applyTo(state.entries).joinToString("\n", transform = LogLine::text),
        )
    }

    private companion object {
        const val LOG_PUBLISH_INTERVAL_MS = 120L
    }
}
