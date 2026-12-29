package ru.gureev.adb

import ru.gureev.model.AndroidApp
import ru.gureev.model.AndroidAppDetails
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
    fun parsePackageIcon(line: String): Pair<String, ByteArray>? {
        val name = line.substringBefore('\t')
        val encoded = line.substringAfter('\t', "")
        if (!PackageNames.isValid(name) || encoded.isEmpty()) return null
        val data = try {
            Base64.getDecoder().decode(encoded)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (data.isEmpty() || data.size > MAX_ICON_BYTES) return null
        return name to data
    }

    fun parseAppDetails(output: String): AndroidAppDetails {
        val permissions = linkedSetOf<String>()
        var requestedPermissions = false
        var requestedIndentation = 0
        for (line in output.lines()) {
            val trimmed = line.trim()
            val indentation = line.takeWhile { it == ' ' }.length
            if (trimmed == "requested permissions:") {
                requestedPermissions = true
                requestedIndentation = indentation
                continue
            }
            if (requestedPermissions) {
                if (trimmed.isEmpty()) continue
                if (indentation <= requestedIndentation) {
                    requestedPermissions = false
                } else {
                    permissions += trimmed.substringBefore(':')
                    continue
                }
            }
        }
        return AndroidAppDetails(
            versionName = output.detailValue("versionName"),
            versionCode = output.detailValue("versionCode"),
            minSdk = output.detailValue("minSdk")?.toIntOrNull(),
            targetSdk = output.detailValue("targetSdk")?.toIntOrNull(),
            firstInstalled = output.detailValue("firstInstallTime"),
            lastUpdated = output.detailValue("lastUpdateTime"),
            apkPaths = output.lineSequence().mapNotNull { line ->
                line.trim().substringAfter("codePath=", "").takeIf { it.isNotEmpty() && it != "null" }
            }.distinct().toList(),
            permissions = permissions.sorted(),
        )
    }

    private fun String.detailValue(key: String): String? = lineSequence().mapNotNull { line ->
        val trimmed = line.trim()
        val index = trimmed.indexOf("$key=")
        if (index < 0 || index > 0 && !trimmed[index - 1].isWhitespace()) return@mapNotNull null
        val value = trimmed.substring(index + key.length + 1).trim()
        val result = if (key == "firstInstallTime" || key == "lastUpdateTime") value else value.substringBefore(' ')
        result.takeIf { it.isNotEmpty() && it != "null" }
    }.firstOrNull()

    private const val MAX_ICON_BYTES = 512 * 1024
    private val transport = Regex(
        """^(\(no serial number\)|\S+)\s+(no permissions|unauthorized|authorizing|offline|device|bootloader|recovery|sideload|rescue|connecting|disconnecting|host|unknown)(?=\s|$)(.*)$""",
    )
}
