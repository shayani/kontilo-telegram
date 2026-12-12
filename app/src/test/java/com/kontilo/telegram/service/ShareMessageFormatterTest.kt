package com.kontilo.telegram.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareMessageFormatterTest {

    @Test
    fun `empty list returns empty string`() {
        val result = ShareMessageFormatter.format(
            items = emptyList(),
            instruction = ShareMessageFormatter.DEFAULT_INSTRUCTION,
            generatedAt = "12/12/2026 15:00"
        )
        assertEquals("", result)
    }

    @Test
    fun `formats multiple items with instruction, timestamps, descriptions and separator`() {
        val items = listOf(
            ShareableNotification(
                appName = "Nubank",
                title = "Compra aprovada",
                text = "Compra de R$ 42,90 em Padaria Central",
                formattedTime = "12/12 14:30",
                description = "café da tarde"
            ),
            ShareableNotification(
                appName = "Itaú",
                title = "Pix enviado",
                text = "Pix de R$ 100,00 para João",
                formattedTime = "12/12 10:15",
                description = null
            )
        )

        val result = ShareMessageFormatter.format(
            items = items,
            instruction = "  Instrução customizada  ",
            generatedAt = "12/12/2026 15:00"
        )

        assertTrue(result.startsWith("Instrução customizada\n${"─".repeat(24)}\n\n"))
        assertTrue(result.contains("📋 Notificações coletadas — 12/12/2026 15:00\nTotal: 2\n"))
        assertTrue(result.contains("📬 *Nubank* — 12/12 14:30\n**Compra aprovada**\nCompra de R$ 42,90 em Padaria Central\n📝 café da tarde\n──\n"))
        assertTrue(result.contains("📬 *Itaú* — 12/12 10:15\n**Pix enviado**\nPix de R$ 100,00 para João\n"))
        assertFalse(result.trimEnd().endsWith("──"))
    }

    @Test
    fun `blank instruction omits prefix and divider`() {
        val items = listOf(
            ShareableNotification(
                appName = "Nubank",
                title = "Compra aprovada",
                text = "R$ 10,00",
                formattedTime = "12/12 14:30"
            )
        )

        val result = ShareMessageFormatter.format(
            items = items,
            instruction = "   ",
            generatedAt = "12/12/2026 15:00"
        )

        assertTrue(result.startsWith("📋 Notificações coletadas — 12/12/2026 15:00"))
        assertFalse(result.contains("─".repeat(24)))
    }
}
