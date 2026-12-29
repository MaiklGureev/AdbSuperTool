package ru.gureev.model

import ru.gureev.shared.Messages.message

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

internal enum class Tool(val title: String) { Adb("adb"), Scrcpy("scrcpy") }
