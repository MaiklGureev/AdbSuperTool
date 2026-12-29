package ru.gureev.feature.apps

import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message

internal enum class AppAction(private val titleKey: String) {
    Launch("apps.launchTask"),
    Stop("apps.stopTask"),
    Disable("apps.disableTask"),
    Enable("apps.enableTask"),
    Details("apps.detailsTask"),
    Settings("apps.settingsTask"),
    ApkPaths("apps.apkPathsTask"),
    ClearData("apps.clearData"),
    Uninstall("apps.uninstallTask");

    val title: String get() = message(titleKey)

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
