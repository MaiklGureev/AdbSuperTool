package ru.gureev.feature.files

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import ru.gureev.adb.RemoteFiles
import ru.gureev.adb.RemotePaths
import ru.gureev.model.DeviceFile
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.WorkbenchRuntime
import java.nio.file.Files
import java.nio.file.Path

internal class FilesViewModel(private val runtime: WorkbenchRuntime) {
    fun reset() {
        runtime.mutable.update { it.copy(files = FileBrowserState()) }
    }

    fun openDirectory(path: String) = openDirectory(path, FileNavigation.New)

    private fun openDirectory(path: String, navigation: FileNavigation) = runtime.run(message("files.listTask")) {
        loadFiles(runtime.readySerial(), RemotePaths.normalize(path), navigation)
    }

    fun refreshFiles() = openDirectory(runtime.state.files.path, FileNavigation.Refresh)

    fun backDirectory() {
        runtime.state.files.backStack.lastOrNull()?.let { openDirectory(it, FileNavigation.Back) }
    }

    fun forwardDirectory() {
        runtime.state.files.forwardStack.lastOrNull()?.let { openDirectory(it, FileNavigation.Forward) }
    }

    fun parentDirectory() {
        RemotePaths.parent(runtime.state.files.path)?.let(::openDirectory)
    }

    fun openFile(file: DeviceFile) {
        if (file.isDirectory) {
            openDirectory(RemotePaths.join(runtime.state.files.path, file.name))
        } else {
            selectFile(file)
        }
    }

    fun selectFile(file: DeviceFile) {
        runtime.mutable.update { it.copy(files = it.files.copy(selectedNames = setOf(file.name))) }
    }

    fun selectFileForContext(file: DeviceFile) {
        if (file.name !in runtime.state.files.selectedNames) selectFile(file)
    }

    fun toggleFileSelection(file: DeviceFile) {
        runtime.mutable.update {
            val selected = it.files.selectedNames
            val updated = if (file.name in selected) selected - file.name else selected + file.name
            it.copy(files = it.files.copy(selectedNames = updated))
        }
    }

    fun selectFiles(names: Collection<String>) {
        runtime.mutable.update { it.copy(files = it.files.copy(selectedNames = names.toSet())) }
    }

    fun copyFile(file: DeviceFile) {
        val path = RemotePaths.join(runtime.state.files.path, file.name)
        runtime.mutable.update {
            it.copy(
                files = it.files.copy(
                    selectedNames = setOf(file.name),
                    clipboard = FileClipboard(path, file.name, file.isDirectory),
                ),
            )
        }
    }

    fun createDirectory(name: String) = editFiles(message("files.createTask")) { serial, directory ->
        val target = RemotePaths.join(directory, name)
        runtime.adb.lines(serial, RemoteFiles.createDirectoryArgs(target)).collect(runtime::append)
    }

    fun renameFile(file: DeviceFile, newName: String) = editFiles(message("files.renameTask")) { serial, directory ->
        val source = RemotePaths.join(directory, file.name)
        val target = RemotePaths.join(directory, newName)
        require(source != target) { message("files.sameName") }
        runtime.adb.lines(serial, RemoteFiles.moveArgs(source, target)).collect(runtime::append)
        if (runtime.state.files.clipboard?.path == source) {
            runtime.mutable.update { it.copy(files = it.files.copy(clipboard = null)) }
        }
    }

    fun pasteFile() = editFiles(message("files.copyTask")) { serial, directory ->
        val clipboard = checkNotNull(runtime.state.files.clipboard) { message("files.emptyClipboard") }
        require(!clipboard.isDirectory || directory != clipboard.path && !directory.startsWith("${clipboard.path}/")) {
            message("files.copyIntoItself")
        }
        val target = uniqueCopyPath(directory, clipboard)
        runtime.adb.lines(serial, RemoteFiles.copyArgs(clipboard.path, target)).collect(runtime::append)
    }

    fun deleteFile(file: DeviceFile) = deleteFiles(listOf(file))

    fun deleteFiles(files: List<DeviceFile>) = editFiles(message("files.deleteTask")) { serial, directory ->
        val sources = files.map { RemotePaths.join(directory, it.name) }
        for (source in sources) {
            runtime.adb.lines(serial, RemoteFiles.deleteArgs(source)).collect(runtime::append)
        }
        if (runtime.state.files.clipboard?.path in sources) {
            runtime.mutable.update { it.copy(files = it.files.copy(clipboard = null)) }
        }
    }

    fun pushFile(local: Path) = editFiles(message("files.pushTask")) { serial, directory ->
        runtime.adb.lines(serial, listOf("push", local.toString(), directory)).collect(runtime::append)
    }

    fun pullFile(file: DeviceFile, target: Path) = pull(RemotePaths.join(runtime.state.files.path, file.name), target)

    fun pullFiles(files: List<DeviceFile>, targetDirectory: Path) = runtime.run(message("files.pullTask")) {
        val serial = runtime.readySerial()
        val directory = runtime.state.files.path
        for (file in files) {
            check(runtime.readySerial() == serial) { message("device.changed") }
            pullOne(serial, RemotePaths.join(directory, file.name), targetDirectory.resolve(file.name))
        }
    }

    fun pull(remote: String, target: Path) = runtime.run(message("files.pullTask")) {
        pullOne(runtime.readySerial(), remote, target)
    }

    private fun editFiles(
        title: String,
        operation: suspend (serial: String, directory: String) -> Unit,
    ) = runtime.run(title) {
        val serial = runtime.readySerial()
        val directory = runtime.state.files.path
        operation(serial, directory)
        if (runtime.state.device?.serial == serial && runtime.state.device?.ready == true) {
            loadFiles(serial, directory, FileNavigation.Refresh)
        }
    }

    private suspend fun loadFiles(serial: String, path: String, navigation: FileNavigation) {
        val entries = RemoteFiles.parseDirectory(runtime.adb.text(serial, RemoteFiles.listArgs(path)))
        val availableSpace = try {
            RemoteFiles.parseAvailableSpace(runtime.adb.text(serial, RemoteFiles.availableSpaceArgs(path)))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (runtime.state.device?.serial != serial || runtime.state.device?.ready != true) return
        runtime.mutable.update {
            it.copy(
                files = it.files.navigate(path, navigation).copy(
                    entries = entries,
                    loaded = true,
                    selectedNames = emptySet(),
                    availableSpace = availableSpace,
                ),
            )
        }
    }

    private fun uniqueCopyPath(directory: String, clipboard: FileClipboard): String {
        val used = runtime.state.files.entries.mapTo(HashSet()) { it.name }
        val dot = if (clipboard.isDirectory) {
            -1
        } else {
            clipboard.name.lastIndexOf('.').takeIf { it > 0 } ?: clipboard.name.length
        }
        val base = if (dot < 0) clipboard.name else clipboard.name.substring(0, dot)
        val extension = if (dot < 0) "" else clipboard.name.substring(dot)
        var index = 1
        while (true) {
            val name = if (index == 1) {
                message("files.copyName", base, extension)
            } else {
                message("files.copyNameIndexed", base, index, extension)
            }
            if (name !in used) return RemotePaths.join(directory, name)
            index++
        }
    }

    private suspend fun pullOne(serial: String, remote: String, target: Path) {
        withContext(Dispatchers.IO) {
            val staging = Files.createTempDirectory(target.toAbsolutePath().parent, ".adb-pull-")
            try {
                val file = staging.resolve("download")
                val adbOutput = StringBuilder()
                try {
                    runtime.adb.lines(serial, listOf("pull", remote, file.toString())).collect { line ->
                        adbOutput.appendLine(line)
                        runtime.append(line)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: IllegalStateException) {
                    val detail = RemoteFiles.pullError(remote, adbOutput.toString())
                    if (detail != null) throw IllegalStateException(detail, failure)
                    throw failure
                }
                check(Files.exists(file)) { message("files.pullFailed") }
                Files.move(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally {
                staging.toFile().deleteRecursively()
            }
        }
    }
}
