package com.kontilo.telegram.service

import org.junit.Assert.assertEquals
import org.junit.Test

class TelegramMessageFormatterTest {

    @Test
    fun `format standard notification with app title and text`() {
        val result = TelegramMessageFormatter.format(
            appName = "Nubank",
            title = "Compra aprovada",
            text = "Compra de R$ 50,00 no Supermercado ABC"
        )

        val expected = """
            📬 Kontilo
            Nubank — Compra aprovada

            Compra de R$ 50,00 no Supermercado ABC
        """.trimIndent()

        assertEquals(expected, result)
    }

    @Test
    fun `format notification when title equals app name`() {
        val result = TelegramMessageFormatter.format(
            appName = "Itaú",
            title = "Itaú",
            text = "PIX enviado com sucesso: R$ 120,00"
        )

        val expected = """
            📬 Kontilo
            Itaú

            PIX enviado com sucesso: R$ 120,00
        """.trimIndent()

        assertEquals(expected, result)
    }

    @Test
    fun `format notification when title is sem titulo or blank`() {
        val result1 = TelegramMessageFormatter.format(
            appName = "C6 Bank",
            title = "(sem título)",
            text = "Transferência recebida"
        )
        val expected1 = """
            📬 Kontilo
            C6 Bank

            Transferência recebida
        """.trimIndent()
        assertEquals(expected1, result1)

        val result2 = TelegramMessageFormatter.format(
            appName = "C6 Bank",
            title = "   ",
            text = "Transferência recebida"
        )
        assertEquals(expected1, result2)
    }

    @Test
    fun `format notification with user description`() {
        val result = TelegramMessageFormatter.format(
            appName = "Itaú (WhatsApp)",
            title = "Compra aprovada",
            text = "R$ 89,90 no Posto Ipiranga",
            description = "Abastecimento Dolphin"
        )

        val expected = """
            📬 Kontilo
            Itaú (WhatsApp) — Compra aprovada

            R$ 89,90 no Posto Ipiranga

            📝 Abastecimento Dolphin
        """.trimIndent()

        assertEquals(expected, result)
    }

    @Test
    fun `format notification ignores empty or whitespace description`() {
        val result = TelegramMessageFormatter.format(
            appName = "Nubank",
            title = "Boleto pago",
            text = "Boleto de R$ 200 pago",
            description = "   "
        )

        val expected = """
            📬 Kontilo
            Nubank — Boleto pago

            Boleto de R$ 200 pago
        """.trimIndent()

        assertEquals(expected, result)
    }

    @Test
    fun `format notification with multiline text and emojis`() {
        val text = "Linha 1: Cartão final 1234\nLinha 2: Valor R$ 15,00 🍔"
        val result = TelegramMessageFormatter.format(
            appName = "Inter",
            title = "Débito",
            text = text
        )

        val expected = """
            📬 Kontilo
            Inter — Débito

            Linha 1: Cartão final 1234
            Linha 2: Valor R$ 15,00 🍔
        """.trimIndent()

        assertEquals(expected, result)
    }
}
