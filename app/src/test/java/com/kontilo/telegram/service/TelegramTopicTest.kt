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

class TelegramTopicTest {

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
    fun `createTopic parses message_thread_id on success`() {
        mockServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"ok":true,"result":{"message_thread_id":132937,"name":"T","icon_color":7322096}}""")
        )

        val result = sender.createTopic("123456:ABC", "-5300160495", "🔔 Nubank — Compra")

        assertTrue("Expected Success, got $result", result is TelegramTopicResult.Success)
        assertEquals(132937L, (result as TelegramTopicResult.Success).threadId)

        val request = mockServer.takeRequest(2, TimeUnit.SECONDS)
        assertEquals("/bot123456:ABC/createForumTopic", request?.path)
        val body = request?.body?.readUtf8() ?: ""
        assertTrue(body.contains("chat_id=-5300160495"))
        assertTrue(body.contains("name=%F0%9F%94%94") || body.contains("name="))
    }

    @Test
    fun `createTopic returns TransientError on 429`() {
        mockServer.enqueue(
            MockResponse().setResponseCode(429).setBody("""{"ok":false,"error_code":429,"description":"Too Many Requests"}""")
        )
        val result = sender.createTopic("123456:ABC", "-5300160495", "t")
        assertTrue(result is TelegramTopicResult.TransientError)
        assertEquals(429, (result as TelegramTopicResult.TransientError).statusCode)
    }

    @Test
    fun `createTopic returns PermanentError on 403`() {
        val result = withPermanent(403)
        assertTrue(result is TelegramTopicResult.PermanentError)
    }

    private fun withPermanent(code: Int): TelegramTopicResult {
        mockServer.enqueue(
            MockResponse().setResponseCode(code).setBody("""{"ok":false,"error_code":$code,"description":"denied"}""")
        )
        return sender.createTopic("123456:ABC", "-5300160495", "t")
    }

    @Test
    fun `sendNotification includes message_thread_id and disable_notification when provided`() {
        mockServer.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"ok":true,"result":{"message_id":1}}""")
        )

        val result = sender.sendNotification(
            token = "123456:ABC",
            chatId = "130782955",
            text = "hello",
            messageThreadId = 132937L,
            disableNotification = true
        )

        assertTrue(result is TelegramSendResult.Success)
        val body = mockServer.takeRequest(2, TimeUnit.SECONDS)?.body?.readUtf8() ?: ""
        assertTrue(body.contains("message_thread_id=132937"))
        assertTrue(body.contains("disable_notification=true"))
    }

    @Test
    fun `sendNotification omits optional fields by default`() {
        mockServer.enqueue(
            MockResponse().setResponseCode(200).setBody("""{"ok":true,"result":{"message_id":1}}""")
        )

        val result = sender.sendNotification("123456:ABC", "130782955", "hello")

        assertTrue(result is TelegramSendResult.Success)
        val body = mockServer.takeRequest(2, TimeUnit.SECONDS)?.body?.readUtf8() ?: ""
        assertTrue(!body.contains("message_thread_id="))
        assertTrue(!body.contains("disable_notification="))
    }
}
