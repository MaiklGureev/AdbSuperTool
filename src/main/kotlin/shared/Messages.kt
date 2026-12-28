package ru.gureev.shared

import java.text.MessageFormat
import java.util.Locale
import java.util.ResourceBundle

internal object Messages {
    fun message(key: String, vararg arguments: Any?): String {
        val pattern = bundle.getString(key)
        if (arguments.isEmpty()) return pattern
        return MessageFormat(pattern, locale).format(arguments.map { it?.toString() }.toTypedArray())
    }

    private val locale = Locale.getDefault(Locale.Category.DISPLAY)
    private val bundle = ResourceBundle.getBundle("i18n/messages", locale)
}
