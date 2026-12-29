package ru.gureev.adb

import ru.gureev.shared.Messages.message

internal enum class Diagnostic(private val titleKey: String, vararg command: String) {
    Properties("diagnostics.properties", "shell", "getprop"),
    Display("diagnostics.display", "shell", "dumpsys", "display"),
    Battery("diagnostics.battery", "shell", "dumpsys", "battery"),
    Memory("diagnostics.memory", "shell", "dumpsys", "meminfo"),
    Storage("diagnostics.storage", "shell", "df", "-h"),
    Processes("diagnostics.processes", "shell", "ps", "-A"),
    Network("diagnostics.network", "shell", "ip", "addr"),
    Connectivity("diagnostics.connectivity", "shell", "dumpsys", "connectivity"),
    Users("diagnostics.users", "shell", "pm", "list", "users"),
    Features("diagnostics.features", "shell", "pm", "list", "features"),
    Services("diagnostics.services", "shell", "dumpsys", "-l"),
    Kernel("diagnostics.kernel", "shell", "uname", "-a");

    val title: String get() = message(titleKey)
    val args = command.toList()
}
