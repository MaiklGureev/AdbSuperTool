package ru.gureev.feature.processes

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.gureev.adb.AndroidProcesses
import ru.gureev.model.AndroidProcess
import ru.gureev.model.Device
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.WorkbenchRuntime
import java.nio.file.Path

internal class ProcessesViewModel(private val runtime: WorkbenchRuntime) {
    private var updates: Job? = null
    private val lock = Mutex()

    fun startProcessUpdates() {
        if (updates?.isActive == true) return
        updates = runtime.scope.launch {
            var initial = true
            while (isActive) {
                val snapshot = runtime.state
                val serial = snapshot.device?.takeIf(Device::ready)?.serial
                if (serial != null && (initial || snapshot.processes.autoRefresh) && !runtime.isBusy) {
                    try {
                        load(serial)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        runtime.logger.info(
                            "Could not refresh Android processes: ${failure.message ?: failure.javaClass.simpleName}",
                        )
                    }
                }
                initial = false
                delay(snapshot.processes.refreshIntervalSeconds.coerceIn(2, 30) * 1_000L)
            }
        }
    }

    fun stopProcessUpdates() {
        updates?.cancel()
        updates = null
        update { copy(loading = false) }
    }

    fun reset() {
        stopProcessUpdates()
        update { copy(entries = emptyList(), loaded = false, updatedAt = null, error = null) }
    }

    fun refreshProcesses() = runtime.run(message("processes.listTask"), clear = false) {
        load(runtime.readySerial())
    }

    fun setProcessAutoRefresh(enabled: Boolean) {
        update { copy(autoRefresh = enabled) }
    }

    fun setProcessRefreshInterval(seconds: Int) {
        update { copy(refreshIntervalSeconds = seconds.coerceIn(2, 30)) }
    }

    fun terminateProcess(process: AndroidProcess, force: Boolean) = runtime.run(
        message(
            when {
                process.packageName != null -> "processes.stopAppTask"
                force -> "processes.forceStopTask"
                else -> "processes.stopTask"
            },
        ),
        clear = false,
    ) {
        val serial = runtime.readySerial()
        val commandOutput = mutableListOf<String>()
        try {
            runtime.adb.lines(serial, AndroidProcesses.terminationArgs(process, force)).collect { line ->
                commandOutput += line
                runtime.append(line)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: IllegalStateException) {
            val detail = commandOutput.lastOrNull(String::isNotBlank) ?: failure.message.orEmpty()
            throw IllegalStateException(message("processes.stopFailed", process.name, process.pid, detail), failure)
        }
        runtime.append(
            message(
                if (process.packageName != null) "processes.appStopped" else "processes.signalSent",
                process.name,
                process.pid,
            ),
        )
        delay(250)
        load(serial)
    }

    fun setProcessPriority(process: AndroidProcess, priority: Int) = runtime.run(
        message("processes.priorityTask"), clear = false,
    ) {
        val serial = runtime.readySerial()
        runtime.adb.lines(serial, AndroidProcesses.priorityArgs(process.pid, priority)).collect(runtime::append)
        runtime.append(message("processes.prioritySet", process.name, process.pid, priority))
        load(serial)
    }

    fun exportProcesses(processes: List<AndroidProcess>, target: Path) = runtime.exportText(
        message("processes.exportTask"), target, AndroidProcesses.csv(processes),
    )

    private suspend fun load(serial: String) = lock.withLock {
        update { copy(loading = true, error = null) }
        try {
            val entries = try {
                AndroidProcesses.parse(runtime.adb.text(serial, AndroidProcesses.listArgs)).ifEmpty {
                    throw IllegalStateException(message("processes.parseError"))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AndroidProcesses.parse(runtime.adb.text(serial, AndroidProcesses.fallbackListArgs)).ifEmpty {
                    throw IllegalStateException(message("processes.parseError"))
                }
            }
            if (runtime.state.device?.serial == serial && runtime.state.device?.ready == true) {
                update {
                    copy(
                        entries = entries.sortedBy(AndroidProcess::pid),
                        loaded = true,
                        updatedAt = System.currentTimeMillis(),
                        error = null,
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (runtime.state.device?.serial == serial) {
                update { copy(error = failure.message ?: failure.javaClass.simpleName) }
            }
            throw failure
        } finally {
            update { copy(loading = false) }
        }
    }

    private fun update(transform: ProcessBrowserState.() -> ProcessBrowserState) {
        runtime.mutable.update { current -> current.copy(processes = current.processes.transform()) }
    }
}
