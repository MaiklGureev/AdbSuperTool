package ru.gureev.workbench

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.gureev.feature.apps.AppsViewModel
import ru.gureev.feature.console.ConsoleViewModel
import ru.gureev.feature.devices.DevicesViewModel
import ru.gureev.feature.diagnostics.DiagnosticsViewModel
import ru.gureev.feature.files.FilesViewModel
import ru.gureev.feature.logcat.LogcatViewModel
import ru.gureev.feature.processes.ProcessesViewModel
import ru.gureev.feature.screen.ScreenViewModel
import ru.gureev.feature.tools.ToolsViewModel
import ru.gureev.shared.Messages
import ru.gureev.shared.Messages.message
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

internal class WorkbenchViewModel(
    private val directory: Path,
    private val logger: Logger,
) : AutoCloseable {
    private val initialLanguage = readLanguage(directory)
    private val mutable = MutableStateFlow(
        WorkbenchState(theme = readTheme(directory), language = initialLanguage),
    )
    private val runtime = WorkbenchRuntime(directory, logger, mutable)
    val state = mutable.asStateFlow()

    val devices = DevicesViewModel(runtime)
    val screen = ScreenViewModel(runtime)
    val apps = AppsViewModel(runtime, screen::isRunning)
    val processes = ProcessesViewModel(runtime)
    val files = FilesViewModel(runtime)
    val logcat = LogcatViewModel(runtime)
    val diagnostics = DiagnosticsViewModel(runtime)
    val console = ConsoleViewModel(runtime)
    val tools = ToolsViewModel(runtime, devices::refresh)

    init {
        runtime.addDeviceResetHandler(logcat::reset)
        runtime.addDeviceResetHandler(processes::reset)
        runtime.addDeviceResetHandler(apps::reset)
        runtime.addDeviceResetHandler(files::reset)
        devices.refresh()
    }

    fun theme(theme: Theme) {
        mutable.update { it.copy(theme = theme) }
        runtime.scope.launch(Dispatchers.IO) {
            try {
                Files.writeString(directory.resolve("theme"), theme.name)
            } catch (failure: java.io.IOException) {
                logger.warning("Could not save theme: ${failure.javaClass.simpleName}")
            }
        }
    }

    fun language(language: Language) {
        Messages.setLocale(language.locale)
        mutable.update { it.copy(language = language) }
        runtime.scope.launch(Dispatchers.IO) {
            try {
                Files.writeString(directory.resolve("language"), language.name)
            } catch (failure: java.io.IOException) {
                logger.warning("Could not save language: ${failure.javaClass.simpleName}")
            }
        }
    }

    fun showProcessLogs(pid: Int) {
        require(pid > 0) { message("processes.invalidPid") }
        logcat.stopLogcat()
        logcat.setLogPid(pid.toString())
    }

    fun exportOutput(target: Path) = runtime.exportOutput(target)

    fun clearOutput() = runtime.clearOutput()

    fun stopTask() = runtime.stopTask()

    override fun close() {
        runtime.close()
    }
}

private fun readTheme(directory: Path): Theme {
    val file = directory.resolve("theme")
    val value = try {
        if (Files.isRegularFile(file)) Files.readString(file).trim() else ""
    } catch (_: java.io.IOException) {
        ""
    }
    return Theme.entries.firstOrNull { it.name == value } ?: Theme.System
}

private fun readLanguage(directory: Path): Language {
    val file = directory.resolve("language")
    val value = try {
        if (Files.isRegularFile(file)) Files.readString(file).trim() else ""
    } catch (_: java.io.IOException) {
        ""
    }
    return (Language.entries.firstOrNull { it.name == value } ?: Language.System).also {
        Messages.setLocale(it.locale)
    }
}
