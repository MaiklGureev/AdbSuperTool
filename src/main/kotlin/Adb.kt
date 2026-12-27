package ru.gureev

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import java.nio.file.Path

internal data class Device(val serial: String, val state: String, val model: String) {
    val ready: Boolean get() = state == "device"
}

internal data class AndroidApp(
    val packageName: String, val uid: String?, val system: Boolean = false, val name: String? = null,
) {
    val displayName: String get() = "${name ?: "Без названия"} ($packageName | ${uid ?: "—"})"
}

private val transport = Regex(
    """^(\(no serial number\)|\S+)\s+(no permissions|unauthorized|authorizing|offline|device|bootloader|recovery|sideload|rescue|connecting|disconnecting|host|unknown)(?=\s|$)(.*)$""",
)

internal fun parseDevices(text: String): List<Device> = text.lineSequence().mapNotNull { line ->
    val match = transport.matchEntire(line) ?: return@mapNotNull null
    val (serial, state, details) = match.destructured
    val model = details.split(' ', '\t').firstOrNull { it.startsWith("model:") }
        ?.substringAfter(':')?.replace('_', ' ').orEmpty()
    Device(serial, state, model)
}.toList()

internal fun parseApps(lines: String, systemPackages: Set<String> = emptySet()): List<AndroidApp> = lines.lineSequence()
    .filter { it.startsWith("package:") }
    .mapNotNull { line ->
        val name = line.substringAfter("package:").substringBefore(' ')
        if (!isPackageName(name)) return@mapNotNull null
        val uid = line.substringAfter(" uid:", "").substringBefore(' ').takeIf { it.toIntOrNull()?.let { uid -> uid >= 0 } == true }
        AndroidApp(name, uid, name in systemPackages)
    }
    .sortedBy(AndroidApp::packageName).toList()

private val packagePattern = Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)*")

internal fun isPackageName(name: String): Boolean = packagePattern.matches(name)

internal fun parseAppNames(lines: List<String>): Map<String, String> = buildMap {
    var pending: String? = null
    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("* ") || trimmed.startsWith("- ")) {
            val row = trimmed.drop(2).trim()
            val candidate = row.substringAfterLast(' ')
            if (candidate != row && '.' in candidate && isPackageName(candidate)) {
                put(candidate, row.substringBeforeLast(' ').trimEnd())
                pending = null
            } else {
                pending = row
            }
        } else {
            val label = pending
            if (label != null && isPackageName(trimmed)) put(trimmed, label)
            pending = null
        }
    }
}

internal class Adb(private val tools: Tools, private val processes: Processes) {
    private fun command(serial: String?, args: List<String>): List<String> {
        val adb = checkNotNull(tools.find(Tool.Adb)) { "Установите ADB в разделе «Инструменты»." }
        return listOf(adb.toString()) + (serial?.let { listOf("-s", it) } ?: emptyList()) + args
    }

    fun lines(serial: String?, args: List<String>) = processes.lines(command(serial, args))

    fun pair(endpoint: String, code: String) =
        processes.lines(command(null, listOf("pair", endpoint)), input = "$code\n")

    suspend fun text(serial: String?, args: List<String>): String = buildString {
        lines(serial, args).collect { if (length < 2_000_000) appendLine(it) }
    }

    suspend fun export(serial: String, args: List<String>, target: Path) =
        processes.export(command(serial, args), target)

    fun mirror(serial: String, args: List<String>): Flow<String> {
        val adb = checkNotNull(tools.find(Tool.Adb)) { "Сначала установите ADB." }
        val scrcpy = checkNotNull(tools.find(Tool.Scrcpy)) { "Установите scrcpy в разделе «Инструменты»." }
        return processes.lines(listOf(scrcpy.toString(), "--serial", serial) + args, mapOf("ADB" to adb.toString()))
    }
}

internal fun commandArguments(input: String): List<String> = buildList {
    val word = StringBuilder()
    var quote: Char? = null
    var started = false
    for (char in input) {
        when {
            quote == char -> quote = null
            quote != null -> word.append(char)
            char == '\'' || char == '"' -> {
                quote = char
                started = true
            }
            char.isWhitespace() -> if (started) {
                add(word.toString())
                word.clear()
                started = false
            }
            else -> {
                word.append(char)
                started = true
            }
        }
    }
    require(quote == null) { "Закройте кавычки в команде." }
    if (started) add(word.toString())
}

internal fun shellArgument(value: String): String = "'" + value.replace("'", "'\"'\"'") + "'"
