package ru.gureev.adb

import ru.gureev.shared.Messages.message

internal enum class Diagnostic(val title: String, vararg command: String) {
    Properties(message("diagnostics.properties"), "shell", "getprop"),
    Display(message("diagnostics.display"), "shell", "dumpsys", "display"),
    Battery(message("diagnostics.battery"), "shell", "dumpsys", "battery"),
    Memory(message("diagnostics.memory"), "shell", "dumpsys", "meminfo"),
    Storage(message("diagnostics.storage"), "shell", "df", "-h"),
    Processes(message("diagnostics.processes"), "shell", "ps", "-A"),
    Network(message("diagnostics.network"), "shell", "ip", "addr"),
    Connectivity(message("diagnostics.connectivity"), "shell", "dumpsys", "connectivity"),
    Users(message("diagnostics.users"), "shell", "pm", "list", "users"),
    Features(message("diagnostics.features"), "shell", "pm", "list", "features"),
    Services(message("diagnostics.services"), "shell", "dumpsys", "-l"),
    Kernel(message("diagnostics.kernel"), "shell", "uname", "-a");

    val args = command.toList()
}
