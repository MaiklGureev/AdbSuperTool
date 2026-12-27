package ru.gureev

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.coroutineContext

internal fun apkInstallArgs(selection: Path): List<String> {
    if (!Files.isDirectory(selection)) {
        require(Files.isRegularFile(selection) && selection.fileName.toString().endsWith(".apk", ignoreCase = true)) {
            "Выберите APK или папку с комплектом APK."
        }
        return listOf("install", "-r", selection.toAbsolutePath().toString())
    }
    val apks = Files.list(selection).use { paths ->
        paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".apk", ignoreCase = true) }.sorted().toList()
    }
    val base = apks.firstOrNull { it.fileName.toString().equals("base.apk", ignoreCase = true) }
    require(base != null) { "В папке ${selection.fileName} отсутствует base.apk." }
    if (apks.size == 1) return apkInstallArgs(base)
    return listOf("install-multiple", "-r") + (listOf(base) + apks.filterNot { it == base }).map { it.toAbsolutePath().toString() }
}

internal fun apkPaths(output: String): List<String> {
    val paths = output.lineSequence()
        .filter { it.startsWith("package:/") }
        .map { it.removePrefix("package:").trimEnd() }
        .distinct().toList()
    check(paths.isNotEmpty()) { "ADB не вернул пути к APK." }
    val names = paths.map { it.substringAfterLast('/') }
    check(names.all { it.matches(Regex("[A-Za-z0-9._-]+\\.apk", RegexOption.IGNORE_CASE)) } &&
        names.map(String::lowercase).distinct().size == names.size &&
        (names.size == 1 || "base.apk" in names)) { "Некорректный комплект APK на устройстве." }
    return paths
}

internal suspend fun Adb.exportApk(serial: String, name: String, destination: Path): Path = withContext(Dispatchers.IO) {
    require(isPackageName(name)) { "Некорректное имя пакета." }
    val paths = apkPaths(text(serial, listOf("shell", "pm", "path", shellArgument(name))))
    val target = destination.resolve(if (paths.size == 1) "$name.apk" else name)
    check(Files.notExists(target)) { "Уже существует: ${target.fileName}" }
    val staging = Files.createTempDirectory(destination, ".apk-export-")
    try {
        for (remote in paths) {
            val local = staging.resolve(remote.substringAfterLast('/'))
            lines(serial, listOf("pull", remote, local.toString())).collect()
            check(Files.isRegularFile(local) && Files.size(local) > 0) { "ADB вернул пустой APK." }
        }
        coroutineContext.ensureActive()
        Files.move(if (paths.size == 1) staging.resolve(paths.single().substringAfterLast('/')) else staging, target)
    } finally {
        staging.toFile().deleteRecursively()
    }
}
