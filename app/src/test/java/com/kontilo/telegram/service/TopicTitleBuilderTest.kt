package com.kontilo.telegram.service

import org.junit.Assert.assertEquals
import org.junit.Test

class TopicTitleBuilderTest {

    @Test
    fun `joins appName and title with dash`() {
        val result = TopicTitleBuilder.build("Nubank", "Compra aprovada")
        assertEquals("Nubank — Compra aprovada", result)
    }

    @Test
    fun `collapses newlines and multiple spaces`() {
        val result = TopicTitleBuilder.build("Nubank", "Compra\naprovada\nde\tR$ 50")
        assertEquals("Nubank — Compra aprovada de R$ 50", result)
    }

    @Test
    fun `truncates to 128 chars with ellipsis`() {
        val longTitle = "x".repeat(300)
        val result = TopicTitleBuilder.build("App", longTitle)
        assertEquals(TopicTitleBuilder.MAX_LENGTH, result.length)
        assertEquals("…", result.last().toString())
    }

    @Test
    fun `falls back to appName when title is blank`() {
        val result = TopicTitleBuilder.build("Nubank", "   ")
        assertEquals("Nubank", result)
    }

    @Test
    fun `falls back to default when both are blank`() {
        val result = TopicTitleBuilder.build("", "")
        assertEquals("📬 Notificação", result)
    }

    @Test
    fun `uses title alone when same as appName`() {
        val result = TopicTitleBuilder.build("Itaú (WhatsApp)", "Itaú (WhatsApp)")
        assertEquals("Itaú (WhatsApp)", result)
    }
}
