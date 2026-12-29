package ru.gureev.feature.files

import ru.gureev.model.DeviceFile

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
