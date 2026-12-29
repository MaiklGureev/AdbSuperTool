package ru.gureev.workbench

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.gureev.adb.Adb
import ru.gureev.adb.Processes
import ru.gureev.adb.Tools
import ru.gureev.model.Device
import ru.gureev.shared.Messages.message
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

internal class WorkbenchRuntime(
    val directory: Path,
    val logger: Logger,
    val mutable: MutableStateFlow<WorkbenchState>,
) : AutoCloseable {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val processes = Processes(logger)
    val tools = Tools(directory.resolve("tools"), processes)
    val adb = Adb(tools, processes)

    val state: WorkbenchState get() = mutable.value
    val isBusy: Boolean get() = task?.isActive == true
    val logDirectory: Path get() = directory.resolve("logs")

    private val deviceResetHandlers = mutableListOf<() -> Unit>()
    private var task: Job? = null

    fun readySerial(): String = checkNotNull(state.device?.takeIf(Device::ready)?.serial) {
        message("device.required")
    }

    fun command(title: String, args: List<String>, local: Boolean = false) = run(title) {
        adb.lines(if (local) null else readySerial(), args).collect(::append)
    }

    fun run(title: String, clear: Boolean = true, operation: suspend () -> Unit) {
        if (isBusy) return
        mutable.update { it.copy(activity = Activity.Running(title), output = if (clear) "" else it.output) }
        task = scope.launch {
            try {
                operation()
                mutable.update { it.copy(activity = Activity.Done(title)) }
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(activity = Activity.Idle) }
                throw cancelled
            } catch (failure: Exception) {
                mutable.update { it.copy(activity = failed(title, failure)) }
            }
        }
    }

    fun stopTask() {
        task?.cancel()
    }

    fun append(line: String) {
        mutable.update { it.copy(output = (it.output + line + "\n").takeLast(MAX_OUTPUT)) }
    }

    fun failed(operation: String, failure: Exception): Activity.Failed {
        logger.warning("$operation failed: ${failure.javaClass.simpleName}")
        return Activity.Failed(failure.message ?: failure.javaClass.simpleName)
    }

    fun exportText(title: String, target: Path, text: String) = run(title, clear = false) {
        withContext(Dispatchers.IO) {
            val temporary = Files.createTempFile(target.toAbsolutePath().parent, ".adb-output-", ".tmp")
            try {
                Files.writeString(temporary, text)
                Files.move(temporary, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }

    fun exportOutput(target: Path) = exportText(message("output.saveTask"), target, state.output)

    fun clearOutput() {
        mutable.update { it.copy(output = "") }
    }

    fun addDeviceResetHandler(handler: () -> Unit) {
        deviceResetHandlers += handler
    }

    fun resetDeviceWork() {
        deviceResetHandlers.forEach { it() }
    }

    override fun close() {
        scope.cancel()
    }

    private companion object {
        const val MAX_OUTPUT = 160_000
    }
}
