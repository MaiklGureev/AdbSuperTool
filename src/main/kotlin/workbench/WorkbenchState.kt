package ru.gureev.workbench

import ru.gureev.feature.apps.AppsState
import ru.gureev.feature.devices.DeviceState
import ru.gureev.feature.files.FileBrowserState
import ru.gureev.feature.logcat.LogcatState
import ru.gureev.feature.processes.ProcessBrowserState
import ru.gureev.feature.screen.ScreenState
import ru.gureev.model.Device
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import java.nio.file.Path
import java.util.Locale

internal enum class Theme(private val titleKey: String) {
    System("theme.system"), Light("theme.light"), Dark("theme.dark");

    val title: String get() = message(titleKey)
}

internal enum class Language(val locale: Locale?, private val titleKey: String) {
    System(null, "language.system"), Russian(Locale.forLanguageTag("ru"), "language.russian"), English(Locale.ENGLISH, "language.english");

    val title: String get() = message(titleKey)
}

internal sealed interface Activity {
    data object Idle : Activity
    data class Running(val title: String) : Activity
    data class Done(val title: String) : Activity
    data class Failed(val message: String) : Activity
}

internal data class WorkbenchState(
    val devices: DeviceState = DeviceState.Loading,
    val paths: Map<Tool, Path> = emptyMap(),
    val apps: AppsState = AppsState(),
    val activity: Activity = Activity.Idle,
    val screen: ScreenState = ScreenState(),
    val logcat: LogcatState = LogcatState(),
    val files: FileBrowserState = FileBrowserState(),
    val processes: ProcessBrowserState = ProcessBrowserState(),
    val output: String = "",
    val theme: Theme = Theme.System,
    val language: Language = Language.System,
) {
    val device: Device? get() = (devices as? DeviceState.Available)?.selected
    val screenActive: Boolean get() = screen.active
    val screenEmbedded: Boolean get() = screen.embedded
}
