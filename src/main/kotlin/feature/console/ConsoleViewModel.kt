package ru.gureev.feature.console

import kotlinx.coroutines.flow.collect
import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.WorkbenchRuntime

internal class ConsoleViewModel(private val runtime: WorkbenchRuntime) {
    fun console(input: String, local: Boolean) = runtime.run(message("navigation.console")) {
        val args = AdbShell.arguments(input)
        require(args.isNotEmpty()) { message("console.argumentsRequired") }
        runtime.adb.lines(if (local) null else runtime.readySerial(), args).collect(runtime::append)
    }

    fun showAdbHelp() = runtime.command(message("console.help"), listOf("help"), local = true)

    fun showAdbVersion() = runtime.command(message("console.version"), listOf("version"), local = true)
}
