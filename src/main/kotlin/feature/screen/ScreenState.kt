package ru.gureev.feature.screen

import ru.gureev.workbench.Activity

internal data class ScreenState(
    val activity: Activity = Activity.Idle,
    val output: String = "",
    val processId: Long? = null,
    val ready: Boolean = false,
    val detached: Boolean = false,
    val embeddingSupported: Boolean = System.getProperty("os.name").startsWith("Windows"),
) {
    val active: Boolean get() = activity is Activity.Running && ready && processId != null
    val embedded: Boolean get() = active && embeddingSupported && !detached
}

internal fun isScreenFrameLine(line: String): Boolean = SCREEN_FRAME_PATTERN.containsMatchIn(line)

private val SCREEN_FRAME_PATTERN = Regex("""\btexture(?:\s*\([^)]*\))?:\s*\d+x\d+""", RegexOption.IGNORE_CASE)
