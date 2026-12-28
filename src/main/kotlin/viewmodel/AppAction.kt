package ru.gureev.viewmodel

import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message

internal enum class AppAction(val title: String) {
    Launch(message("apps.launchTask")),
    Stop(message("apps.stopTask")),
    Details(message("apps.detailsTask")),
    ApkPaths(message("apps.apkPathsTask")),
    ClearData(message("apps.clearData")),
    Uninstall(message("apps.uninstallTask"));

    fun arguments(packageName: String): List<String> {
        val name = AdbShell.quote(packageName)
        return when (this) {
            Launch -> listOf("shell", "monkey", "-p", name, "-c", "android.intent.category.LAUNCHER", "1")
            Stop -> listOf("shell", "am", "force-stop", name)
            Details -> listOf("shell", "dumpsys", "package", name)
            ApkPaths -> listOf("shell", "pm", "path", name)
            ClearData -> listOf("shell", "pm", "clear", name)
            Uninstall -> listOf("uninstall", packageName)
        }
    }
}
