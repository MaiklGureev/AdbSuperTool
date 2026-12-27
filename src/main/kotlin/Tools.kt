package ru.gureev

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.HttpURLConnection
import java.nio.file.Files
import java.nio.file.Path
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

internal enum class Tool(val title: String) { Adb("adb"), Scrcpy("scrcpy") }

internal class Tools(private val directory: Path, private val processes: Processes) {
    private val os = System.getProperty("os.name").lowercase()
    private val windows = os.startsWith("windows")
    private val linux = os.startsWith("linux")
    private val architecture = System.getProperty("os.arch")

    private fun executable(tool: Tool) = tool.title + if (windows) ".exe" else ""
    private fun managed(tool: Tool) = directory.resolve(if (tool == Tool.Adb) "platform-tools" else "scrcpy-v5.2")

    fun find(tool: Tool): Path? {
        val name = executable(tool)
        val sdk = if (tool == Tool.Adb) {
            listOfNotNull(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"))
                .filter(String::isNotBlank).map { Path.of(it, "platform-tools") }
        } else emptyList()
        val path = System.getenv("PATH").orEmpty().split(java.io.File.pathSeparatorChar)
            .filter(String::isNotBlank).map { Path.of(it) }
        return (listOf(managed(tool)) + sdk + path).asSequence()
            .map { it.resolve(name).toAbsolutePath().normalize() }
            .firstOrNull { Files.isRegularFile(it) && (windows || Files.isExecutable(it)) }
    }

    suspend fun install(tool: Tool, progress: (String) -> Unit): Path = withContext(Dispatchers.IO) {
        check((windows || linux) && architecture in setOf("amd64", "x86_64")) {
            "Автозагрузка доступна на Windows и Linux x64. Добавьте инструмент в PATH."
        }
        find(tool)?.let { return@withContext it }
        Files.createDirectories(directory)
        val staging = Files.createTempDirectory(directory, ".download-")
        try {
            val osSuffix = if (windows) "windows" else "linux"
            val scrcpyName = if (windows) "scrcpy-win64-v5.2" else "scrcpy-linux-x86_64-v5.2"
            val tar = tool == Tool.Scrcpy && linux
            val url = when (tool) {
                Tool.Adb -> "https://dl.google.com/android/repository/platform-tools-latest-$osSuffix.zip"
                Tool.Scrcpy -> "https://github.com/Genymobile/scrcpy/releases/download/v5.2/$scrcpyName." +
                    if (tar) "tar.gz" else "zip"
            }
            val archive = staging.resolve("download")
            progress("Загрузка ${tool.title}…")
            download(url, archive, progress)
            if (tool == Tool.Scrcpy) {
                val expected = if (windows) {
                    "f5f70ed1f7fa09577f1b6d79743623bfd52f325c5e4d3c37eec6771d8234e0fa"
                } else {
                    "b5a13b73dd82d39dd2816b68e28c2f1ef8944d116b29b21b7f0ffd4cda174a9d"
                }
                val digest = MessageDigest.getInstance("SHA-256")
                DigestInputStream(Files.newInputStream(archive), digest).use { it.transferTo(java.io.OutputStream.nullOutputStream()) }
                check(HexFormat.of().formatHex(digest.digest()) == expected) { "Контрольная сумма scrcpy не совпала" }
            }
            progress("Распаковка ${tool.title}…")
            if (tar) {
                processes.lines(listOf("tar", "-xzf", archive.toString(), "-C", staging.toString())).collect()
            } else {
                unzip(archive, staging)
            }
            val extracted = staging.resolve(if (tool == Tool.Adb) "platform-tools" else scrcpyName)
            val binary = extracted.resolve(executable(tool))
            check(Files.isRegularFile(binary)) { "В архиве отсутствует ${executable(tool)}" }
            if (linux) check(binary.toFile().setExecutable(true)) { "Не удалось сделать файл исполняемым" }
            kotlin.coroutines.coroutineContext.ensureActive()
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
            check(connection.responseCode == 200) { "Сервер загрузки вернул HTTP ${connection.responseCode}" }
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
                        check(total <= 300L * 1024 * 1024) { "Архив превышает допустимый размер" }
                        output.write(buffer, 0, read)
                        val percent = if (length > 0) total * 100 / length else total / (1024 * 1024)
                        if (percent != previous) {
                            progress(if (length > 0) "Загрузка: $percent%" else "Загрузка: $percent МиБ")
                            previous = percent
                        }
                    }
                    check(length < 0 || total == length) { "Загрузка прервалась" }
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
                val target = archiveEntry(staging, entry.name)
                if (entry.isDirectory) Files.createDirectories(target) else {
                    Files.createDirectories(target.parent)
                    Files.newOutputStream(target, java.nio.file.StandardOpenOption.CREATE_NEW).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = zip.read(buffer)
                            if (read < 0) break
                            total += read
                            check(total <= 600L * 1024 * 1024) { "Распакованный архив превышает допустимый размер" }
                            output.write(buffer, 0, read)
                        }
                    }
                }
            }
        }
    }
}

internal fun archiveEntry(directory: Path, name: String): Path {
    val target = directory.resolve(name).normalize()
    require(target.startsWith(directory) && target != directory) { "Некорректный путь в архиве" }
    return target
}
