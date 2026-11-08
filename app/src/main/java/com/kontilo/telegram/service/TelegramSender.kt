package com.kontilo.telegram.service

import android.util.Log
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface TelegramSendResult {
    data object Success : TelegramSendResult
    data class TransientError(val statusCode: Int, val message: String) : TelegramSendResult
    data class PermanentError(val statusCode: Int, val message: String) : TelegramSendResult
}

class TelegramSender(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val apiBaseUrl: String = "https://api.telegram.org"
) {

    companion object {
        private const val TAG = "TelegramSender"
        private val BOT_TOKEN_REGEX = Regex("""bot[0-9]+:[a-zA-Z0-9_-]+""")

        fun redact(text: String): String = text.replace(BOT_TOKEN_REGEX, "bot<REDACTED>")
    }

    fun sendNotification(
        token: String,
        chatId: String,
        text: String
    ): TelegramSendResult {
        if (token.isBlank()) {
            return TelegramSendResult.PermanentError(401, "Token is blank")
        }
        if (chatId.isBlank()) {
            return TelegramSendResult.PermanentError(400, "Chat ID is blank")
        }

        val url = "$apiBaseUrl/bot$token/sendMessage"
        val body = FormBody.Builder()
            .add("chat_id", chatId)
            .add("text", text)
            .build()

        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val code = response.code
                if (response.isSuccessful) {
                    Log.d(TAG, "Notification delivered successfully to chat $chatId")
                    TelegramSendResult.Success
                } else {
                    val rawBody = response.body?.string()?.take(200) ?: ""
                    val safeBody = redact(rawBody)
                    Log.w(TAG, "Telegram API returned HTTP $code (redacted response)")
                    when (code) {
                        429, in 500..599 -> TelegramSendResult.TransientError(code, "HTTP $code: $safeBody")
                        in 400..499 -> TelegramSendResult.PermanentError(code, "HTTP $code: $safeBody")
                        else -> TelegramSendResult.TransientError(code, "Unexpected HTTP $code: $safeBody")
                    }
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Network I/O error sending notification to Telegram: ${e.javaClass.simpleName}")
            TelegramSendResult.TransientError(-1, "Network error: ${e.javaClass.simpleName}")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error sending notification to Telegram: ${e.javaClass.simpleName}")
            TelegramSendResult.TransientError(-1, "Unexpected error: ${e.javaClass.simpleName}")
        }
    }
}
