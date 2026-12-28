package ru.gureev.shared

internal object PackageNames {
    fun isValid(name: String): Boolean = packagePattern.matches(name)

    private val packagePattern = Regex("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)*")
}
