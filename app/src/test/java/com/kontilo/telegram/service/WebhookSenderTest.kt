package com.kontilo.telegram.service

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class WebhookSenderTest {

    private lateinit var server: MockWebServer
    private lateinit var sender: WebhookSender

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sender = WebhookSender(
            client = OkHttpClient.Builder()
                .readTimeout(2, TimeUnit.SECONDS)
                .connectTimeout(2, TimeUnit.SECONDS)
                .build()
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `202 is accepted`() {
        server.enqueue(MockResponse().setResponseCode(202).setBody("{\"status\":\"accepted\"}"))

        val result = sender.send(
            url = server.url("/webhooks/kontilo-notification").toString(),
            secret = "segredo",
            eventId = "evt-1",
            appName = "Nubank",
            receivedAt = 1_766_000_000_000,
            title = "Compra aprovada",
            text = "R$ 25,00 em PADARIA"
        )

        assertTrue(result is WebhookResult.Accepted)
    }

    @Test
    fun `5xx and throttling are transient`() {
        server.enqueue(MockResponse().setResponseCode(503))
        val r503 = sender.send(server.url("/h").toString(), "s", "e1", "App", 1L, "t", "x")
        assertTrue(r503 is WebhookResult.Transient)

        server.enqueue(MockResponse().setResponseCode(429))
        val r429 = sender.send(server.url("/h").toString(), "s", "e2", "App", 1L, "t", "x")
        assertTrue(r429 is WebhookResult.Transient)
    }

    @Test
    fun `4xx other than 408 and 429 is permanent`() {
        server.enqueue(MockResponse().setResponseCode(404))
        val result = sender.send(server.url("/h").toString(), "s", "e3", "App", 1L, "t", "x")
        assertTrue(result is WebhookResult.Permanent)
    }

    @Test
    fun `request carries the signing headers and matching signature`() {
        server.enqueue(MockResponse().setResponseCode(202))

        sender.send(
            url = server.url("/webhooks/kontilo-notification").toString(),
            secret = "segredo-compartilhado",
            eventId = "evt-42",
            appName = "Itaú (WhatsApp)",
            receivedAt = 1_766_000_000_123,
            title = "Itaú",
            text = "Compra de R$ 10,00"
        )

        val recorded = server.takeRequest()
        val body = recorded.body.readUtf8()
        val timestamp = recorded.getHeader("X-Webhook-Timestamp")
        val signature = recorded.getHeader("X-Webhook-Signature-V2")

        assertEquals("kontilo-notification", recorded.getHeader("X-GitHub-Event"))
        assertEquals("evt-42", recorded.getHeader("X-Request-ID"))
        assertTrue("timestamp deve ser epoch em segundos", timestamp!!.toLong() > 1_700_000_000L)
        assertTrue("assinatura deve ser hex sem prefixo", Regex("^[0-9a-f]{64}$").matches(signature!!))

        // Precisa bater exatamente com o esquema que o Hermes valida:
        // HMAC-SHA256(secret, "<timestamp>." + corpoBruto)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec("segredo-compartilhado".toByteArray(), "HmacSHA256"))
        mac.update("$timestamp.".toByteArray())
        val expected = mac.doFinal(body.toByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals(expected, signature)
    }

    @Test
    fun `body keeps the notification fields the agent reads`() {
        server.enqueue(MockResponse().setResponseCode(202))

        sender.send(
            url = server.url("/h").toString(),
            secret = "s",
            eventId = "evt-7",
            appName = "Carteira",
            receivedAt = 1_766_000_000_000,
            title = "Pagamento",
            text = "R$ 5,00"
        )

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"event_id\":\"evt-7\""))
        assertTrue(body.contains("\"event_type\":\"kontilo-notification\""))
        assertTrue(body.contains("\"source\":\"Carteira\""))
        assertTrue(body.contains("\"title\":\"Pagamento\""))
        assertTrue(body.contains("\"text\":\"R$ 5,00\""))
    }
}
