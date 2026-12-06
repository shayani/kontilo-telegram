package com.kontilo.telegram

import android.app.Application
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.security.KeystoreTokenStorage
import com.kontilo.telegram.worker.WebhookNotificationWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class KontiloTelegramApp : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            val tokenStorage = KeystoreTokenStorage(this@KontiloTelegramApp)
            val configDao = AppDatabase.getInstance(this@KontiloTelegramApp).appConfigDao()
            val legacyRoomToken = configDao.getValue(LEGACY_TOKEN_KEY)

            if (!legacyRoomToken.isNullOrBlank()) {
                if (!tokenStorage.isTokenConfigured()) {
                    tokenStorage.saveToken(legacyRoomToken)
                }
                configDao.deleteValue(LEGACY_TOKEN_KEY)
            }

            if (tokenStorage.isWebhookSecretConfigured()) {
                WebhookNotificationWorker.enqueue(this@KontiloTelegramApp)
            }
        }
    }

    private companion object {
        const val LEGACY_TOKEN_KEY = "telegram_bot_token"
    }
}
