package ru.gureev.adb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect

import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

internal class Adb(private val tools: Tools, private val processes: Processes) {
    private fun command(serial: String?, args: List<String>): List<String> {
        val adb = checkNotNull(tools.find(Tool.Adb)) { message("tools.adbRequired") }
        return listOf(adb.toString()) + (serial?.let { listOf("-s", it) } ?: emptyList()) + args
    }

    fun lines(serial: String?, args: List<String>) = processes.lines(command(serial, args))

    fun pair(endpoint: String, code: String) =
        processes.lines(command(null, listOf("pair", endpoint)), input = "$code\n")

    suspend fun text(serial: String?, args: List<String>): String = buildString {
        lines(serial, args).collect { if (length < 2_000_000) appendLine(it) }
    }

    suspend fun packageLabels(serial: String): Map<String, String> = androidHelper(serial, "AppLabels") { output ->
        val text = buildString { output.collect { appendLine(it) } }
        AdbOutput.parsePackageLabels(text)
    }

    suspend fun packageIcons(serial: String): Map<String, ByteArray> = androidHelper(serial, "AppIcons") { output ->
        val icons = mutableMapOf<String, ByteArray>()
        output.collect { line ->
            AdbOutput.parsePackageIcon(line)?.let { (name, icon) -> icons[name] = icon }
        }
        icons
    }

    private suspend fun <T> androidHelper(
        serial: String,
        mainClass: String,
        reader: suspend (Flow<String>) -> T,
    ): T = withContext(Dispatchers.IO) {
        val local = Files.createTempFile("adbsupertool-android-", ".jar")
        val remote = "/data/local/tmp/adbsupertool-${UUID.randomUUID()}.jar"
        try {
            checkNotNull(Adb::class.java.getResourceAsStream("/android/app-labels.jar")).use { resource ->
                Files.copy(resource, local, StandardCopyOption.REPLACE_EXISTING)
            }
            try {
                lines(serial, listOf("push", local.toString(), remote)).collect()
                reader(lines(serial, listOf(
                    "shell", "chmod 400 '$remote' && CLASSPATH='$remote' app_process /system/bin ru.gureev.android.$mainClass",
                )))
            } finally {
                withContext(NonCancellable) {
                    runCatching { withTimeoutOrNull(2_000) { lines(serial, listOf("shell", "rm", "-f", remote)).collect() } }
                }
            }
        } finally {
            Files.deleteIfExists(local)
        }
    }

    suspend fun export(serial: String, args: List<String>, target: Path) =
        processes.export(command(serial, args), target)

    fun mirror(serial: String, args: List<String>, onStart: (Process) -> Unit = {}): Flow<String> {
        val adb = checkNotNull(tools.find(Tool.Adb)) { message("tools.adbFirst") }
        val scrcpy = checkNotNull(tools.find(Tool.Scrcpy)) { message("tools.scrcpyRequired") }
        return processes.lines(
            listOf(scrcpy.toString(), "--serial", serial) + args,
            mapOf("ADB" to adb.toString()),
            onStart = onStart,
        )
    }
}
