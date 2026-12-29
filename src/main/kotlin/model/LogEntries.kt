package ru.gureev.model

import ru.gureev.shared.Messages.message

internal enum class LogLevel(val code: Char, private val titleKey: String) {
    Verbose('V', "logcat.level.verbose"), Debug('D', "logcat.level.debug"), Info('I', "logcat.level.info"),
    Warn('W', "logcat.level.warn"), Error('E', "logcat.level.error"), Fatal('F', "logcat.level.fatal");

    val title: String get() = message(titleKey)
}

internal data class LogLine(val text: String, val level: LogLevel?) {
    companion object {
        const val BUFFER_CAPACITY = 5_000
    }
}
