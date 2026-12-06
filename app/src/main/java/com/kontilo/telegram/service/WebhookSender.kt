package com.kontilo.telegram.service

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
        val body = buildJson(
            "event_type" to "kontilo-notification",
            "event_id" to eventId,
            "source" to appName,
            "received_at" to receivedAt,
            "telegram_thread_id" to 0,
            "title" to title,
            "text" to text
        )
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
        /**
         * Serializa o corpo JSON manualmente: `org.json` é stub nos testes unitários do Android,
         * então usar JSONObject quebraria a verificação da assinatura.
         */
        internal fun buildJson(vararg pairs: Pair<String, Any>): String =
            pairs.joinToString(prefix = "{", postfix = "}") { (key, value) ->
                "\"" + escape(key) + "\":" + when (value) {
                    is Number, is Boolean -> value.toString()
                    else -> "\"" + escape(value.toString()) + "\""
                }
            }

        private fun escape(raw: String): String {
            val sb = StringBuilder(raw.length + 8)
            for (ch in raw) {
                when (ch) {
                    '\\' -> sb.append("\\\\")
                    '"' -> sb.append("\\\"")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> if (ch < ' ') sb.append(String.format("\\u%04x", ch.code)) else sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun sign(secret: String, timestamp: String, body: String): String {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
            mac.update("$timestamp.".toByteArray(StandardCharsets.UTF_8))
            return mac.doFinal(body.toByteArray(StandardCharsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }
    }
}
