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

class TelegramSenderTest {

    private lateinit var mockServer: MockWebServer
    private lateinit var sender: TelegramSender

    @Before
    fun setUp() {
        mockServer = MockWebServer()
        mockServer.start()

        val baseUrl = mockServer.url("").toString().removeSuffix("/")
        val testClient = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .writeTimeout(2, TimeUnit.SECONDS)
            .build()

        sender = TelegramSender(client = testClient, apiBaseUrl = baseUrl)
    }

    @After
    fun tearDown() {
        mockServer.shutdown()
    }

    @Test
    fun `sendNotification delivers message successfully on HTTP 200`() {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"ok":true,"result":{"message_id":12345}}""")
        )

        val result = sender.sendNotification(
            token = "123456:ABC-DEF1234ghIkl-zyx57W2v1u123ew11",
            chatId = "-5300160495",
            text = "📬 Kontilo\nNubank — Compra aprovada\n\nR$ 50,00"
        )

        assertTrue("Expected Success, got $result", result is TelegramSendResult.Success)

        val recordedRequest = mockServer.takeRequest(2, TimeUnit.SECONDS)
        assertEquals("/bot123456:ABC-DEF1234ghIkl-zyx57W2v1u123ew11/sendMessage", recordedRequest?.path)
        assertEquals("POST", recordedRequest?.method)

        val body = recordedRequest?.body?.readUtf8() ?: ""
        assertTrue(body.contains("chat_id=-5300160495"))
    }

    @Test
    fun `sendNotification returns TransientError on rate limit HTTP 429`() {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setBody("""{"ok":false,"error_code":429,"description":"Too Many Requests"}""")
        )

        val result = sender.sendNotification(
            token = "test_token",
            chatId = "-5300160495",
            text = "Test message"
        )

        assertTrue(result is TelegramSendResult.TransientError)
        assertEquals(429, (result as TelegramSendResult.TransientError).statusCode)
    }

    @Test
    fun `sendNotification returns TransientError on 5xx server errors`() {
        for (code in listOf(500, 502, 503, 504)) {
            mockServer.enqueue(
                MockResponse()
                    .setResponseCode(code)
                    .setBody("""{"ok":false,"error_code":$code,"description":"Server Error"}""")
            )

            val result = sender.sendNotification(
                token = "test_token",
                chatId = "-5300160495",
                text = "Test message"
            )

            assertTrue("Expected TransientError for $code, got $result", result is TelegramSendResult.TransientError)
            assertEquals(code, (result as TelegramSendResult.TransientError).statusCode)
        }
    }

    @Test
    fun `sendNotification returns PermanentError on 401 Unauthorized`() {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"ok":false,"error_code":401,"description":"Unauthorized"}""")
        )

        val result = sender.sendNotification(
            token = "invalid_token",
            chatId = "-5300160495",
            text = "Test message"
        )

        assertTrue(result is TelegramSendResult.PermanentError)
        assertEquals(401, (result as TelegramSendResult.PermanentError).statusCode)
    }

    @Test
    fun `sendNotification returns PermanentError on 400 Bad Request`() {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"ok":false,"error_code":400,"description":"Bad Request: chat not found"}""")
        )

        val result = sender.sendNotification(
            token = "valid_token",
            chatId = "invalid_chat_id",
            text = "Test message"
        )

        assertTrue(result is TelegramSendResult.PermanentError)
        assertEquals(400, (result as TelegramSendResult.PermanentError).statusCode)
    }

    @Test
    fun `sendNotification returns PermanentError on 403 Forbidden`() {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setBody("""{"ok":false,"error_code":403,"description":"Forbidden: bot was blocked by the user"}""")
        )

        val result = sender.sendNotification(
            token = "valid_token",
            chatId = "-5300160495",
            text = "Test message"
        )

        assertTrue(result is TelegramSendResult.PermanentError)
        assertEquals(403, (result as TelegramSendResult.PermanentError).statusCode)
    }

    @Test
    fun `sendNotification rejects blank token immediately without hitting network`() {
        val result = sender.sendNotification(
            token = "   ",
            chatId = "-5300160495",
            text = "Test message"
        )

        assertTrue(result is TelegramSendResult.PermanentError)
        assertEquals(401, (result as TelegramSendResult.PermanentError).statusCode)
        assertEquals(0, mockServer.requestCount)
    }
}
