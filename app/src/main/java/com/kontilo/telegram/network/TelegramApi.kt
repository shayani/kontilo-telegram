package com.kontilo.telegram.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

interface TelegramApi {
    @POST
    suspend fun sendMessage(
        @Url url: String,
        @Query("chat_id") chatId: String,
        @Query("text") text: String,
        @Query("disable_notification") silent: Boolean = false
    ): Response<ResponseBody>
}
