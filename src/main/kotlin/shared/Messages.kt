package ru.gureev.shared

import java.text.MessageFormat
import java.util.Locale
import java.util.ResourceBundle

internal object Messages {
    val locale: Locale get() = current.locale

    fun message(key: String, vararg arguments: Any?): String {
        val selected = current
        val pattern = selected.bundle.getString(key)
        if (arguments.isEmpty()) return pattern
        return MessageFormat(pattern, selected.locale).format(arguments.map { it?.toString() }.toTypedArray())
    }

    fun setLocale(locale: Locale?) {
        current = load(locale)
    }

    private fun load(locale: Locale?): LocalizedMessages {
        val selected = locale ?: Locale.getDefault(Locale.Category.DISPLAY)
        return LocalizedMessages(selected, ResourceBundle.getBundle("i18n/messages", selected, RootFallbackControl))
    }

    private data class LocalizedMessages(val locale: Locale, val bundle: ResourceBundle)

    private object RootFallbackControl : ResourceBundle.Control() {
        override fun getFallbackLocale(baseName: String, locale: Locale): Locale? = null
    }

    @Volatile
    private var current = load(null)
}
