package ru.gureev.adb

import ru.gureev.model.AndroidApp
import ru.gureev.model.Device
import ru.gureev.shared.PackageNames
import java.util.Base64

internal object AdbOutput {
    fun parseDevices(text: String): List<Device> = text.lineSequence().mapNotNull { line ->
        val match = transport.matchEntire(line) ?: return@mapNotNull null
        val (serial, state, details) = match.destructured
        val model = details.split(' ', '\t').firstOrNull { it.startsWith("model:") }
            ?.substringAfter(':')?.replace('_', ' ').orEmpty()
        Device(serial, state, model)
    }.toList()

    fun parseApps(lines: String, systemPackages: Set<String> = emptySet()): List<AndroidApp> = lines.lineSequence()
        .filter { it.startsWith("package:") }
        .mapNotNull { line ->
            val name = line.substringAfter("package:").substringBefore(' ')
            if (!PackageNames.isValid(name)) return@mapNotNull null
            val uid = line.substringAfter(" uid:", "").substringBefore(' ').takeIf { it.toIntOrNull()?.let { uid -> uid >= 0 } == true }
            AndroidApp(name, uid, name in systemPackages)
        }
        .sortedBy(AndroidApp::packageName).toList()

    fun parseAppNames(lines: List<String>): Map<String, String> = buildMap {
        var pending: String? = null
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("* ") || trimmed.startsWith("- ")) {
                val row = trimmed.drop(2).trim()
                val candidate = row.substringAfterLast(' ')
                if (candidate != row && '.' in candidate && PackageNames.isValid(candidate)) {
                    put(candidate, row.substringBeforeLast(' ').trimEnd())
                    pending = null
                } else {
                    pending = row
                }
            } else {
                val label = pending
                if (label != null && PackageNames.isValid(trimmed)) put(trimmed, label)
                pending = null
            }
        }
    }

    fun parsePackageLabels(output: String): Map<String, String> = buildMap {
        for (line in output.lineSequence()) {
            val name = line.substringBefore('\t')
            val encoded = line.substringAfter('\t', "")
            if (!PackageNames.isValid(name) || encoded.isEmpty()) continue
            val label = try {
                String(Base64.getDecoder().decode(encoded), Charsets.UTF_8).trim()
            } catch (_: IllegalArgumentException) {
                continue
            }
            if (label.isNotEmpty()) put(name, label)
        }
    }
    private val transport = Regex(
        """^(\(no serial number\)|\S+)\s+(no permissions|unauthorized|authorizing|offline|device|bootloader|recovery|sideload|rescue|connecting|disconnecting|host|unknown)(?=\s|$)(.*)$""",
    )
}
