package ru.gureev.adb

import ru.gureev.model.DeviceFile
import ru.gureev.model.DeviceFileKind
import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message

internal object RemotePaths {
    const val ROOT = "/"

    fun normalize(path: String): String {
        val value = path
        require(value.isNotBlank()) { message("files.pathRequired") }
        require(value.startsWith(ROOT) && '\u0000' !in value) { message("files.absolutePathRequired") }
        val segments = ArrayDeque<String>()
        for (segment in value.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeLast()
                else -> segments.addLast(segment)
            }
        }
        return segments.joinToString("/", prefix = ROOT)
    }

    fun parent(path: String): String? {
        val normalized = normalize(path)
        if (normalized == ROOT) return null
        return normalized.substringBeforeLast('/', "").ifEmpty { ROOT }
    }

    fun join(directory: String, name: String): String {
        val validName = requireName(name)
        val base = normalize(directory)
        return if (base == ROOT) "$ROOT$validName" else "$base/$validName"
    }

    fun requireName(name: String): String {
        require(name.isNotEmpty() && name != "." && name != ".." && '/' !in name && '\u0000' !in name) {
            message("files.invalidName")
        }
        return name
    }
}

internal object RemoteFiles {
    fun listArgs(path: String): List<String> {
        val normalized = RemotePaths.normalize(path)
        val directory = if (normalized == RemotePaths.ROOT) normalized else "$normalized/"
        return listOf("shell", "ls", "-la", "--", AdbShell.quote(directory))
    }

    fun createDirectoryArgs(path: String): List<String> =
        listOf("shell", "mkdir", "--", AdbShell.quote(RemotePaths.normalize(path)))

    fun copyArgs(source: String, target: String): List<String> =
        listOf("shell", "cp", "-R", "--", AdbShell.quote(RemotePaths.normalize(source)), AdbShell.quote(RemotePaths.normalize(target)))

    fun moveArgs(source: String, target: String): List<String> =
        listOf("shell", "mv", "--", AdbShell.quote(RemotePaths.normalize(source)), AdbShell.quote(RemotePaths.normalize(target)))

    fun deleteArgs(path: String): List<String> =
        listOf("shell", "rm", "-rf", "--", AdbShell.quote(RemotePaths.normalize(path)))

    fun availableSpaceArgs(path: String): List<String> =
        listOf("shell", "df", "-k", AdbShell.quote(RemotePaths.normalize(path)))

    fun parseAvailableSpace(output: String): Long? = output.lineSequence().mapNotNull { line ->
        val columns = line.trim().split(Regex("\\s+"))
        if (columns.size < 4) return@mapNotNull null
        columns[3].toLongOrNull()?.times(1024)
    }.lastOrNull()

    fun pullError(remote: String, output: String): String? = when {
        output.contains("Permission denied", ignoreCase = true) ->
            message("files.pullPermissionDenied", RemotePaths.normalize(remote))
        else -> null
    }

    fun parseDirectory(output: String): List<DeviceFile> = output.lineSequence().mapNotNull { line ->
        val match = listing.matchEntire(line) ?: return@mapNotNull null
        val (permissions, size, date, time, rawName) = match.destructured
        val link = permissions.first() == 'l'
        val name = if (link) rawName.substringBefore(" -> ") else rawName
        if (name.isEmpty() || name == "." || name == "..") return@mapNotNull null
        val kind = when (permissions.first()) {
            'd' -> DeviceFileKind.Directory
            '-' -> DeviceFileKind.File
            'l' -> DeviceFileKind.Link
            else -> DeviceFileKind.Other
        }
        DeviceFile(
            name = name,
            kind = kind,
            size = size.toLongOrNull(),
            modified = "$date $time",
            permissions = permissions,
            linkTarget = if (link) rawName.substringAfter(" -> ", "").takeIf(String::isNotEmpty) else null,
        )
    }.sortedWith(compareBy<DeviceFile> { !it.isDirectory }.thenBy { it.name.lowercase() }).toList()

    private val listing = Regex(
        """^([bcdlps-][rwxStTs-]{9})\s+\d+\s+\S+\s+\S+\s+(\d+)\s+(\d{4}-\d{2}-\d{2})\s+(\d{2}:\d{2}) (.*)$""",
    )
}
