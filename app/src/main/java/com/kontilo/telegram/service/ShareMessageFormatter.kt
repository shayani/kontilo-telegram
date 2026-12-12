package com.kontilo.telegram.service

data class ShareableNotification(
    val appName: String,
    val title: String,
    val text: String,
    val formattedTime: String,
    val description: String? = null
)

object ShareMessageFormatter {

    const val SHARE_INSTRUCTION_KEY = "share_instruction"
    const val DEFAULT_INSTRUCTION =
        "Jarbas, estas são notificações de gasto. Processe cada uma no Kontilo usando as skills do kontilo-telegram. Obrigado!"

    fun format(
        items: List<ShareableNotification>,
        instruction: String?,
        generatedAt: String
    ): String {
        if (items.isEmpty()) return ""

        return buildString {
            val trimmedInstruction = instruction?.trim().orEmpty()
            if (trimmedInstruction.isNotEmpty()) {
                appendLine(trimmedInstruction)
                appendLine("─".repeat(24))
                appendLine()
            }

            appendLine("📋 Notificações coletadas — $generatedAt")
            appendLine("Total: ${items.size}")
            appendLine()

            items.forEachIndexed { index, item ->
                val header = if (item.formattedTime.isNotBlank()) {
                    "📬 *${item.appName}* — ${item.formattedTime}"
                } else {
                    "📬 *${item.appName}*"
                }
                appendLine(header)
                appendLine("**${item.title}**")
                appendLine(item.text)
                if (!item.description.isNullOrBlank()) {
                    appendLine("📝 ${item.description.trim()}")
                }
                if (index < items.size - 1) {
                    appendLine("──")
                }
                appendLine()
            }
        }
    }
}
