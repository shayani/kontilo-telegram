package com.kontilo.telegram.service

object TelegramMessageFormatter {

    const val MAX_TEXT_LENGTH = 3800

    fun format(
        appName: String,
        title: String,
        text: String,
        description: String? = null
    ): String = buildString {
        appendLine("📬 Kontilo")

        val cleanTitle = title.trim()
        val cleanAppName = appName.trim()
        val hasDistinctTitle = cleanTitle.isNotBlank() &&
            !cleanTitle.equals("(sem título)", ignoreCase = true) &&
            !cleanTitle.equals(cleanAppName, ignoreCase = true)

        if (hasDistinctTitle) {
            appendLine("$cleanAppName — $cleanTitle")
        } else {
            appendLine(cleanAppName)
        }

        appendLine()
        val trimmedText = text.trim()
        if (trimmedText.length > MAX_TEXT_LENGTH) {
            append(trimmedText.take(MAX_TEXT_LENGTH))
            append("… [truncado]")
        } else {
            append(trimmedText)
        }

        if (!description.isNullOrBlank()) {
            append("\n\n📝 ${description.trim()}")
        }
    }
}
