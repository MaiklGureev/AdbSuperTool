package ru.gureev.shared

import java.util.Properties

internal object AppInfo {
    const val REPOSITORY = "https://github.com/MaiklGureev/AdbSuperTool"

    val version: String = runCatching {
        checkNotNull(AppInfo::class.java.getResourceAsStream("/app.properties")).use { input ->
            Properties().apply { load(input) }.getProperty("version", "dev")
        }
    }.getOrDefault("dev")
}
