package ru.gureev.feature.apps

import ru.gureev.model.AndroidApp
import ru.gureev.model.AndroidAppDetails

internal data class AppsState(
    val entries: List<AndroidApp> = emptyList(),
    val loading: Boolean = false,
    val icons: Map<String, ByteArray> = emptyMap(),
    val iconsLoading: Boolean = false,
    val details: Map<String, AndroidAppDetails> = emptyMap(),
    val detailsLoading: Set<String> = emptySet(),
    val detailsErrors: Map<String, String> = emptyMap(),
)
