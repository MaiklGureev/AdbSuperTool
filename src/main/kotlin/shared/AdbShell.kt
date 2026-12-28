package ru.gureev.shared

import ru.gureev.shared.Messages.message

internal object AdbShell {
    fun arguments(input: String): List<String> = buildList {
        val word = StringBuilder()
        var quote: Char? = null
        var started = false
        for (char in input) {
            when {
                quote == char -> quote = null
                quote != null -> word.append(char)
                char == '\'' || char == '"' -> {
                    quote = char
                    started = true
                }
                char.isWhitespace() -> if (started) {
                    add(word.toString())
                    word.clear()
                    started = false
                }
                else -> {
                    word.append(char)
                    started = true
                }
            }
        }
        require(quote == null) { message("console.unclosedQuote") }
        if (started) add(word.toString())
    }

    fun quote(value: String): String = "'" + value.replace("'", "'\"'\"'") + "'"
}
