package com.kontilo.telegram.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppFilterTest {

    @Test
    fun `accepts verified Itau business senders with accents and variants`() {
        assertTrue(NotificationForwarder.isItauSender("Itaú"))
        assertTrue(NotificationForwarder.isItauSender("~Itaú"))
        assertTrue(NotificationForwarder.isItauSender("itau"))
        assertTrue(NotificationForwarder.isItauSender("~itau"))
        assertTrue(NotificationForwarder.isItauSender("  ITAÚ  "))
        assertTrue(NotificationForwarder.isItauSender(" ~ITAU "))
        assertTrue(NotificationForwarder.isItauSender("Itaú (2 mensagens)"))
        assertTrue(NotificationForwarder.isItauSender("~Itaú (3 novas mensagens)"))
    }

    @Test
    fun `rejects non-Itau WhatsApp senders`() {
        assertFalse(NotificationForwarder.isItauSender("Nubank"))
        assertFalse(NotificationForwarder.isItauSender("Bradesco"))
        assertFalse(NotificationForwarder.isItauSender("Banco do Brasil"))
        assertFalse(NotificationForwarder.isItauSender("Mãe"))
        assertFalse(NotificationForwarder.isItauSender("Grupo Família"))
        assertFalse(NotificationForwarder.isItauSender("Itaú Cartões Grupo"))
        assertFalse(NotificationForwarder.isItauSender(""))
        assertFalse(NotificationForwarder.isItauSender("   "))
    }
}
