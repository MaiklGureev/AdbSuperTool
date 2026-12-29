package ru.gureev.model

internal enum class DeviceFileKind { Directory, File, Link, Other }

internal data class DeviceFile(
    val name: String,
    val kind: DeviceFileKind,
    val size: Long?,
    val modified: String,
    val permissions: String,
    val linkTarget: String? = null,
) {
    val isDirectory: Boolean get() = kind == DeviceFileKind.Directory
}
