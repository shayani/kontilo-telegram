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

sealed interface TelegramTopicResult {
    data class Success(val threadId: Long) : TelegramTopicResult
    data class TransientError(val statusCode: Int, val message: String) : TelegramTopicResult
    data class PermanentError(val statusCode: Int, val message: String) : TelegramTopicResult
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
        private val MESSAGE_THREAD_ID_REGEX = Regex("\"message_thread_id\"\\s*:\\s*(-?\\d+)")

        fun redact(text: String): String = text.replace(BOT_TOKEN_REGEX, "bot<REDACTED>")
    }

    fun sendNotification(
        token: String,
        chatId: String,
        text: String,
        messageThreadId: Long? = null,
        disableNotification: Boolean = false
    ): TelegramSendResult {
        if (token.isBlank()) {
            return TelegramSendResult.PermanentError(401, "Token is blank")
        }
        if (chatId.isBlank()) {
            return TelegramSendResult.PermanentError(400, "Chat ID is blank")
        }

        val url = "$apiBaseUrl/bot$token/sendMessage"
        val bodyBuilder = FormBody.Builder()
            .add("chat_id", chatId)
            .add("text", text)
        messageThreadId?.let { bodyBuilder.add("message_thread_id", it.toString()) }
        if (disableNotification) {
            bodyBuilder.add("disable_notification", "true")
        }
        val body = bodyBuilder.build()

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
                    classifyError(code, response)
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

    /**
     * Creates a forum topic in the target chat. For forum supergroups the bot must
     * be an administrator with can_manage_topics; in private chats with topic mode
     * it works with no admin rights. Returns the new message_thread_id on success.
     */
    fun createTopic(
        token: String,
        chatId: String,
        name: String
    ): TelegramTopicResult {
        if (token.isBlank()) {
            return TelegramTopicResult.PermanentError(401, "Token is blank")
        }
        if (chatId.isBlank()) {
            return TelegramTopicResult.PermanentError(400, "Chat ID is blank")
        }
        if (name.isBlank()) {
            return TelegramTopicResult.PermanentError(400, "Topic name is blank")
        }

        val url = "$apiBaseUrl/bot$token/createForumTopic"
        val body = FormBody.Builder()
            .add("chat_id", chatId)
            .add("name", name)
            .build()

        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val code = response.code
                if (response.isSuccessful) {
                    val rawBody = response.body?.string() ?: ""
                    val matcher = MESSAGE_THREAD_ID_REGEX.find(rawBody)
                    val threadId = matcher?.groupValues?.get(1)?.toLongOrNull()
                    if (threadId != null) {
                        Log.d(TAG, "Topic created in chat $chatId (thread $threadId)")
                        TelegramTopicResult.Success(threadId)
                    } else {
                        Log.w(TAG, "createForumTopic returned HTTP $code without message_thread_id (redacted)")
                        TelegramTopicResult.PermanentError(code, "Unexpected response without thread id")
                    }
                } else {
                    val error = classifyError(code, response)
                    when (error) {
                        is TelegramSendResult.TransientError ->
                            TelegramTopicResult.TransientError(error.statusCode, error.message)
                        is TelegramSendResult.PermanentError ->
                            TelegramTopicResult.PermanentError(error.statusCode, error.message)
                        else -> TelegramTopicResult.TransientError(code, "Unexpected response")
                    }
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Network I/O error creating forum topic: ${e.javaClass.simpleName}")
            TelegramTopicResult.TransientError(-1, "Network error: ${e.javaClass.simpleName}")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error creating forum topic: ${e.javaClass.simpleName}")
            TelegramTopicResult.TransientError(-1, "Unexpected error: ${e.javaClass.simpleName}")
        }
    }

    private fun classifyError(code: Int, response: okhttp3.Response): TelegramSendResult {
        val rawBody = response.body?.string()?.take(200) ?: ""
        val safeBody = redact(rawBody)
        Log.w(TAG, "Telegram API returned HTTP $code (redacted response)")
        return when (code) {
            429, in 500..599 -> TelegramSendResult.TransientError(code, "HTTP $code: $safeBody")
            in 400..499 -> TelegramSendResult.PermanentError(code, "HTTP $code: $safeBody")
            else -> TelegramSendResult.TransientError(code, "Unexpected HTTP $code: $safeBody")
        }
    }
}
