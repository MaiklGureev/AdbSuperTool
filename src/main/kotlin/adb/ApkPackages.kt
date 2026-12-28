package ru.gureev.adb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import ru.gureev.shared.AdbShell
import ru.gureev.shared.Messages.message
import ru.gureev.shared.PackageNames
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.coroutineContext

internal object ApkPackages {
    fun installArgs(selection: Path): List<String> {
        if (!Files.isDirectory(selection)) {
            require(Files.isRegularFile(selection) && selection.fileName.toString().endsWith(".apk", ignoreCase = true)) {
                message("apk.invalidSelection")
            }
            return listOf("install", "-r", selection.toAbsolutePath().toString())
        }
        val apks = Files.list(selection).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".apk", ignoreCase = true) }.sorted().toList()
        }
        val base = apks.firstOrNull { it.fileName.toString().equals(BASE_APK, ignoreCase = true) }
        require(base != null) { message("apk.baseMissing", selection.fileName) }
        if (apks.size == 1) return installArgs(base)
        return listOf("install-multiple", "-r") + (listOf(base) + apks.filterNot { it == base }).map { it.toAbsolutePath().toString() }
    }

    fun paths(output: String): List<String> {
        val paths = output.lineSequence()
            .filter { it.startsWith("package:/") }
            .map { it.removePrefix("package:").trimEnd() }
            .distinct().toList()
        check(paths.isNotEmpty()) { message("apk.noPaths") }
        val names = paths.map { it.substringAfterLast('/') }
        check(names.all(APK_NAME::matches) &&
            names.map(String::lowercase).distinct().size == names.size &&
            (names.size == 1 || BASE_APK in names)) { message("apk.invalidBundle") }
        return paths
    }

    suspend fun export(adb: Adb, serial: String, name: String, destination: Path): Path = withContext(Dispatchers.IO) {
        require(PackageNames.isValid(name)) { message("apps.invalidPackage") }
        val paths = paths(adb.text(serial, listOf("shell", "pm", "path", AdbShell.quote(name))))
        val target = destination.resolve(if (paths.size == 1) "$name.apk" else name)
        check(Files.notExists(target)) { message("apk.destinationExists", target.fileName) }
        val staging = Files.createTempDirectory(destination, ".apk-export-")
        try {
            for (remote in paths) {
                val local = staging.resolve(remote.substringAfterLast('/'))
                adb.lines(serial, listOf("pull", remote, local.toString())).collect()
                check(Files.isRegularFile(local) && Files.size(local) > 0) { message("apk.empty") }
            }
            coroutineContext.ensureActive()
            Files.move(if (paths.size == 1) staging.resolve(paths.single().substringAfterLast('/')) else staging, target)
        } finally {
            staging.toFile().deleteRecursively()
        }
    }

    private const val BASE_APK = "base.apk"
    private val APK_NAME = Regex("[A-Za-z0-9._-]+\\.apk", RegexOption.IGNORE_CASE)
}
