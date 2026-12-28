package ru.gureev.adb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import ru.gureev.model.Tool
import ru.gureev.shared.ArchiveEntries
import ru.gureev.shared.Messages.message
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

internal class Tools(private val directory: Path, private val processes: Processes) {
    private val os = System.getProperty("os.name").lowercase()
    private val windows = os.startsWith("windows")
    private val linux = os.startsWith("linux")
    private val architecture = System.getProperty("os.arch")

    private fun executable(tool: Tool) = tool.title + if (windows) ".exe" else ""
    private fun managed(tool: Tool) = directory.resolve(if (tool == Tool.Adb) PLATFORM_TOOLS else "scrcpy-$SCRCPY_RELEASE")

    fun find(tool: Tool): Path? {
        val name = executable(tool)
        val sdk = if (tool == Tool.Adb) {
            listOfNotNull(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"))
                .filter(String::isNotBlank).map { Path.of(it, PLATFORM_TOOLS) }
        } else emptyList()
        val path = System.getenv("PATH").orEmpty().split(java.io.File.pathSeparatorChar)
            .filter(String::isNotBlank).map { Path.of(it) }
        return (listOf(managed(tool)) + sdk + path).asSequence()
            .map { it.resolve(name).toAbsolutePath().normalize() }
            .firstOrNull { Files.isRegularFile(it) && (windows || Files.isExecutable(it)) }
    }

    suspend fun install(tool: Tool, progress: (String) -> Unit): Path = withContext(Dispatchers.IO) {
        check((windows || linux) && architecture in setOf("amd64", "x86_64")) {
            message("tools.downloadUnsupported")
        }
        find(tool)?.let { return@withContext it }
        Files.createDirectories(directory)
        val staging = Files.createTempDirectory(directory, ".download-")
        try {
            val osSuffix = if (windows) "windows" else "linux"
            val scrcpyName = if (windows) "scrcpy-win64-$SCRCPY_RELEASE" else "scrcpy-linux-x86_64-$SCRCPY_RELEASE"
            val tar = tool == Tool.Scrcpy && linux
            val url = when (tool) {
                Tool.Adb -> "https://dl.google.com/android/repository/platform-tools-latest-$osSuffix.zip"
                Tool.Scrcpy -> "https://github.com/Genymobile/scrcpy/releases/download/$SCRCPY_RELEASE/$scrcpyName." +
                    if (tar) "tar.gz" else "zip"
            }
            val archive = staging.resolve("download")
            progress(message("tools.fetching", tool.title))
            download(url, archive, progress)
            if (tool == Tool.Scrcpy) {
                val expected = if (windows) {
                    "f5f70ed1f7fa09577f1b6d79743623bfd52f325c5e4d3c37eec6771d8234e0fa"
                } else {
                    "b5a13b73dd82d39dd2816b68e28c2f1ef8944d116b29b21b7f0ffd4cda174a9d"
                }
                val digest = MessageDigest.getInstance("SHA-256")
                DigestInputStream(Files.newInputStream(archive), digest).use { it.transferTo(java.io.OutputStream.nullOutputStream()) }
                check(HexFormat.of().formatHex(digest.digest()) == expected) { message("tools.checksumMismatch") }
            }
            progress(message("tools.extracting", tool.title))
            if (tar) {
                processes.lines(listOf("tar", "-xzf", archive.toString(), "-C", staging.toString())).collect()
            } else {
                unzip(archive, staging)
            }
            val extracted = staging.resolve(if (tool == Tool.Adb) PLATFORM_TOOLS else scrcpyName)
            val binary = extracted.resolve(executable(tool))
            check(Files.isRegularFile(binary)) { message("tools.missingExecutable", executable(tool)) }
            if (linux) check(binary.toFile().setExecutable(true)) { message("tools.executableFailed") }
            coroutineContext.ensureActive()
            try {
                Files.move(extracted, managed(tool))
            } catch (failure: java.io.IOException) {
                if (find(tool) == null) throw failure
            }
            requireNotNull(find(tool))
        } finally {
            staging.toFile().deleteRecursively()
        }
    }

    private suspend fun download(url: String, archive: Path, progress: (String) -> Unit) {
        val connection = (URI.create(url).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
        }
        try {
            check(connection.responseCode == 200) { message("tools.httpError", connection.responseCode) }
            val length = connection.contentLengthLong
            connection.inputStream.use { input ->
                Files.newOutputStream(archive).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    var previous = -1L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        check(total <= 300L * 1024 * 1024) { message("tools.archiveTooLarge") }
                        output.write(buffer, 0, read)
                        val percent = if (length > 0) total * 100 / length else total / (1024 * 1024)
                        if (percent != previous) {
                            progress(if (length > 0) message("tools.percent", percent) else message("tools.mebibytes", percent))
                            previous = percent
                        }
                    }
                    check(length < 0 || total == length) { message("tools.downloadInterrupted") }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun unzip(archive: Path, staging: Path) {
        ZipInputStream(Files.newInputStream(archive)).use { zip ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                coroutineContext.ensureActive()
                val entry = zip.nextEntry ?: break
                val target = ArchiveEntries.resolve(staging, entry.name)
                if (entry.isDirectory) Files.createDirectories(target) else {
                    Files.createDirectories(target.parent)
                    Files.newOutputStream(target, java.nio.file.StandardOpenOption.CREATE_NEW).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = zip.read(buffer)
                            if (read < 0) break
                            total += read
                            check(total <= 600L * 1024 * 1024) { message("tools.unpackedTooLarge") }
                            output.write(buffer, 0, read)
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val PLATFORM_TOOLS = "platform-tools"
        const val SCRCPY_RELEASE = "v5.2"
    }
}
