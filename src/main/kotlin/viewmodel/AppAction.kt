package ru.gureev.viewmodel

import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message

internal enum class AppAction(val title: String) {
    Launch(message("apps.launchTask")),
    Stop(message("apps.stopTask")),
    Disable(message("apps.disableTask")),
    Enable(message("apps.enableTask")),
    Details(message("apps.detailsTask")),
    Settings(message("apps.settingsTask")),
    ApkPaths(message("apps.apkPathsTask")),
    ClearData(message("apps.clearData")),
    Uninstall(message("apps.uninstallTask"));

    fun arguments(packageName: String): List<String> {
        val name = AdbShell.quote(packageName)
        return when (this) {
            Launch -> listOf("shell", "monkey", "-p", name, "-c", "android.intent.category.LAUNCHER", "1")
            Stop -> listOf("shell", "am", "force-stop", name)
            Disable -> listOf("shell", "pm", "disable-user", "--user", "0", name)
            Enable -> listOf("shell", "pm", "enable", name)
            Details -> listOf("shell", "dumpsys", "package", name)
            Settings -> listOf("shell", "am", "start", "-a", "android.settings.APPLICATION_DETAILS_SETTINGS", "-d", "package:$packageName")
            ApkPaths -> listOf("shell", "pm", "path", name)
            ClearData -> listOf("shell", "pm", "clear", name)
            Uninstall -> listOf("uninstall", packageName)
        }
    }
}
