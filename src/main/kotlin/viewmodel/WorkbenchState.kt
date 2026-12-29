package ru.gureev.viewmodel

import ru.gureev.model.AndroidApp
import ru.gureev.model.AndroidAppDetails
import ru.gureev.model.Device
import ru.gureev.model.DeviceFile
import ru.gureev.model.LogLevel
import ru.gureev.model.LogLine
import ru.gureev.model.Tool
import ru.gureev.shared.LogFiltering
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

internal sealed interface DeviceState {
    data object Loading : DeviceState
    data object MissingAdb : DeviceState
    data class Failed(val message: String) : DeviceState
    data class Available(val devices: List<Device>, val selected: Device?) : DeviceState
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
    val apps: List<AndroidApp> = emptyList(),
    val appsLoading: Boolean = false,
    val appIcons: Map<String, ByteArray> = emptyMap(),
    val appIconsLoading: Boolean = false,
    val appDetails: Map<String, AndroidAppDetails> = emptyMap(),
    val appDetailsLoading: Set<String> = emptySet(),
    val appDetailsErrors: Map<String, String> = emptyMap(),
    val activity: Activity = Activity.Idle,
    val screen: Activity = Activity.Idle,
    val logcat: Activity = Activity.Idle,
    val files: FileBrowserState = FileBrowserState(),
    val output: String = "",
    val screenOutput: String = "",
    val screenProcessId: Long? = null,
    val screenReady: Boolean = false,
    val screenDetached: Boolean = false,
    val screenEmbeddingSupported: Boolean = System.getProperty("os.name").startsWith("Windows"),
    val logs: List<LogLine> = emptyList(),
    val logFilters: LogcatFilters = LogcatFilters(),
    val theme: Theme = Theme.System,
    val language: Language = Language.System,
) {
    val device: Device? get() = (devices as? DeviceState.Available)?.selected
    val screenActive: Boolean get() = screen is Activity.Running && screenReady && screenProcessId != null
    val screenEmbedded: Boolean get() = screenActive && screenEmbeddingSupported && !screenDetached
}

internal fun isScreenFrameLine(line: String): Boolean = SCREEN_FRAME_PATTERN.containsMatchIn(line)

private val SCREEN_FRAME_PATTERN = Regex("""\btexture(?:\s*\([^)]*\))?:\s*\d+x\d+""", RegexOption.IGNORE_CASE)

internal data class FileClipboard(val path: String, val name: String, val isDirectory: Boolean)

internal data class FileBrowserState(
    val path: String = "/sdcard",
    val entries: List<DeviceFile> = emptyList(),
    val loaded: Boolean = false,
    val selectedNames: Set<String> = emptySet(),
    val availableSpace: Long? = null,
    val clipboard: FileClipboard? = null,
    val backStack: List<String> = emptyList(),
    val forwardStack: List<String> = emptyList(),
) {
    val canGoBack: Boolean get() = backStack.isNotEmpty()
    val canGoForward: Boolean get() = forwardStack.isNotEmpty()
    val selectedName: String? get() = selectedNames.singleOrNull()
}

internal enum class FileNavigation { New, Back, Forward, Refresh }

internal fun FileBrowserState.navigate(path: String, navigation: FileNavigation): FileBrowserState {
    val updated = when (navigation) {
        FileNavigation.New -> if (path == this.path) this else copy(
            backStack = (backStack + this.path).takeLast(FILE_HISTORY_CAPACITY),
            forwardStack = emptyList(),
        )
        FileNavigation.Back -> if (backStack.lastOrNull() != path) this else copy(
            backStack = backStack.dropLast(1),
            forwardStack = (forwardStack + this.path).takeLast(FILE_HISTORY_CAPACITY),
        )
        FileNavigation.Forward -> if (forwardStack.lastOrNull() != path) this else copy(
            backStack = (backStack + this.path).takeLast(FILE_HISTORY_CAPACITY),
            forwardStack = forwardStack.dropLast(1),
        )
        FileNavigation.Refresh -> this
    }
    return updated.copy(path = path)
}

private const val FILE_HISTORY_CAPACITY = 50

internal data class LogcatFilters(
    val buffer: String = "main",
    val levels: String = LogLevel.entries.joinToString("") { it.code.toString() },
    val packageName: String = "",
    val uid: String = "",
    val pid: String = "",
    val query: String = "",
    val follow: Boolean = true,
) {
    fun applyTo(logs: List<LogLine>): List<LogLine> = LogFiltering.apply(logs, levels, query)
}
