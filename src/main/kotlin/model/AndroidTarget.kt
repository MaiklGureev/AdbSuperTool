package ru.gureev.model

import ru.gureev.shared.Messages.message
import ru.gureev.shared.PackageNames

internal data class Device(val serial: String, val state: String, val model: String) {
    val ready: Boolean get() = state == "device"
}

internal data class AndroidApp(
    val packageName: String,
    val uid: String?,
    val system: Boolean = false,
    val name: String? = null,
    val disabled: Boolean = false,
) {
    val displayName: String get() = "${name ?: message("apps.unknownName")} ($packageName | ${uid ?: "—"})"
}

internal data class AndroidAppDetails(
    val versionName: String? = null,
    val versionCode: String? = null,
    val minSdk: Int? = null,
    val targetSdk: Int? = null,
    val firstInstalled: String? = null,
    val lastUpdated: String? = null,
    val apkPaths: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
)

internal data class AndroidProcess(
    val user: String,
    val pid: Int,
    val parentPid: Int?,
    val virtualSizeKb: Long?,
    val residentSizeKb: Long?,
    val terminal: String?,
    val state: String?,
    val cpuTime: String?,
    val name: String,
) {
    val packageName: String?
        get() = name.substringBefore(':').takeIf { '.' in it && PackageNames.isValid(it) }

    val isApp: Boolean
        get() = APP_USER.matches(user) || packageName != null
}

private val APP_USER = Regex("u\\d+_a\\d+")

internal enum class Tool(val title: String) { Adb("adb"), Scrcpy("scrcpy") }
