package com.kontilo.telegram.service

/**
 * Builds the title of the forum topic created in Telegram for each notification.
 *
 * Telegram enforces a 1-128 character limit on topic names, so this builder
 * sanitizes newlines (not allowed to look nice in a one-line title) and truncates
 * with an ellipsis, reserving room for it.
 */
object TopicTitleBuilder {

    /** Telegram enforces 1-128 characters for topic names. */
    const val MAX_LENGTH = 128
    private const val ELLIPSIS = "\u2026"

    fun build(appName: String, title: String): String {
        val cleanApp = sanitize(appName)
        val cleanTitle = sanitize(title)

        val raw = when {
            cleanApp.isEmpty() && cleanTitle.isEmpty() -> "📬 Notificação"
            cleanApp.isEmpty() -> cleanTitle
            cleanTitle.isEmpty() || cleanTitle == cleanApp -> cleanApp
            else -> "$cleanApp — $cleanTitle"
        }

        if (raw.length <= MAX_LENGTH) return raw
        return raw.take(MAX_LENGTH - 1) + ELLIPSIS
    }

    private fun sanitize(input: String): String {
        val noNewlines = input.replace(Regex("\\s+"), " ").trim()
        return noNewlines
    }
}
