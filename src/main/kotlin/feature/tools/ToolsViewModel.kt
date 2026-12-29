package ru.gureev.feature.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import ru.gureev.model.Tool
import ru.gureev.shared.AppInfo
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.Activity
import ru.gureev.workbench.WorkbenchRuntime
import java.nio.file.Path

internal class ToolsViewModel(
    private val runtime: WorkbenchRuntime,
    private val refreshDevices: () -> Unit,
) {
    val logDirectory: Path get() = runtime.logDirectory

    fun install(tool: Tool) = runtime.run(message("tools.installTask", tool.title)) {
        val binary = runtime.tools.install(tool) { progress ->
            runtime.mutable.update { it.copy(activity = Activity.Running(progress)) }
        }
        runtime.append(binary.toString())
        refreshDevices()
    }

    fun openLogDirectory() = runtime.run(message("tools.openFolderTask"), clear = false) {
        withContext(Dispatchers.IO) { java.awt.Desktop.getDesktop().open(logDirectory.toFile()) }
    }

    fun openRepository() = runtime.run(message("app.repositoryTask"), clear = false) {
        withContext(Dispatchers.IO) { java.awt.Desktop.getDesktop().browse(java.net.URI(AppInfo.REPOSITORY)) }
    }
}
