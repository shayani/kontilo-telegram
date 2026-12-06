package com.kontilo.telegram.service

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

sealed class WebhookResult {
    data object Accepted : WebhookResult()
    data class Transient(val detail: String) : WebhookResult()
    data class Permanent(val detail: String) : WebhookResult()
}

class WebhookSender(private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()) {
    fun send(url: String, secret: String, eventId: String, appName: String, receivedAt: Long, title: String, text: String): WebhookResult {
        val body = JSONObject().apply {
            put("event_type", "kontilo-notification"); put("event_id", eventId); put("source", appName)
            put("received_at", receivedAt); put("telegram_thread_id", 0); put("title", title); put("text", text)
        }.toString()
        val timestamp = (System.currentTimeMillis() / 1000).toString()
        val request = Request.Builder().url(url).header("X-GitHub-Event", "kontilo-notification")
            .header("X-Webhook-Timestamp", timestamp).header("X-Webhook-Signature-V2", sign(secret, timestamp, body))
            .header("X-Request-ID", eventId)
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
        return try {
            client.newCall(request).execute().use { response -> when {
                response.code == 202 -> WebhookResult.Accepted
                response.code == 408 || response.code == 429 || response.code >= 500 -> WebhookResult.Transient("HTTP ${response.code}")
                else -> WebhookResult.Permanent("HTTP ${response.code}")
            } }
        } catch (e: IOException) { WebhookResult.Transient(e.message ?: e.javaClass.simpleName) }
    }

    companion object {
        fun sign(secret: String, timestamp: String, body: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
            mac.update("$timestamp.".toByteArray(StandardCharsets.UTF_8))
            return mac.doFinal(body.toByteArray(StandardCharsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }
    }
}
