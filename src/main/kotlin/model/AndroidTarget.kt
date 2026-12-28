package ru.gureev.model

import ru.gureev.shared.Messages.message

internal data class Device(val serial: String, val state: String, val model: String) {
    val ready: Boolean get() = state == "device"
}

internal data class AndroidApp(
    val packageName: String, val uid: String?, val system: Boolean = false, val name: String? = null,
) {
    val displayName: String get() = "${name ?: message("apps.unknownName")} ($packageName | ${uid ?: "—"})"
}

internal enum class Tool(val title: String) { Adb("adb"), Scrcpy("scrcpy") }
