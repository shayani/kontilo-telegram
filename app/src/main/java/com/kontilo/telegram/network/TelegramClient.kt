package com.kontilo.telegram.network

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object TelegramClient {
    private const val BASE_URL = "https://api.telegram.org/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    private val api: TelegramApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(TelegramApi::class.java)

    private const val TAG = "TelegramClient"

    suspend fun sendMessage(
        botToken: String,
        chatId: String,
        text: String,
        maxRetries: Int = 3
    ): String? { // null = sucesso, String = mensagem de erro
        // Constrói URL manualmente codificando o ":" do token
        val url = "https://api.telegram.org/bot${botToken.replace(":", "%3A")}/sendMessage"
        var attempt = 0
        while (attempt < maxRetries) {
            try {
                val response = api.sendMessage(
                    url = url,
                    chatId = chatId,
                    text = text
                )
                if (response.isSuccessful) {
                    Log.d(TAG, "Message sent to $chatId")
                    return null // sucesso
                } else {
                    val errorBody = response.errorBody()?.string()
                    val code = response.code()
                    Log.w(TAG, "Telegram API error $code: $errorBody")
                    return "HTTP $code${if (errorBody != null) ": $errorBody" else ""}"
                }
            } catch (e: Exception) {
                Log.e(TAG, "Attempt ${attempt + 1} failed: ${e.message}")
                attempt++
                if (attempt < maxRetries) {
                    kotlinx.coroutines.delay(2000L)
                } else {
                    return "Exceção: ${e.message}"
                }
            }
        }
        return "Erro desconhecido após $maxRetries tentativas"
    }
}
