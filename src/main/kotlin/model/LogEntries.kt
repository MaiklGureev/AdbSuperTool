package ru.gureev.model

import ru.gureev.shared.Messages.message

internal enum class LogLevel(val code: Char, val title: String) {
    Verbose('V', message("logcat.level.verbose")), Debug('D', message("logcat.level.debug")), Info('I', message("logcat.level.info")),
    Warn('W', message("logcat.level.warn")), Error('E', message("logcat.level.error")), Fatal('F', message("logcat.level.fatal")),
}

internal data class LogLine(val text: String, val level: LogLevel?) {
    companion object {
        const val BUFFER_CAPACITY = 5_000
    }
}
