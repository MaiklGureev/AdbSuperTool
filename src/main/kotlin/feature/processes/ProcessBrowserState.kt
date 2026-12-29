package ru.gureev.feature.processes

import ru.gureev.model.AndroidProcess

internal data class ProcessBrowserState(
    val entries: List<AndroidProcess> = emptyList(),
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val autoRefresh: Boolean = true,
    val refreshIntervalSeconds: Int = 5,
    val updatedAt: Long? = null,
    val error: String? = null,
)
