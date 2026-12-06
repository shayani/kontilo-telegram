package com.kontilo.telegram.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.security.KeystoreTokenStorage
import com.kontilo.telegram.service.WebhookResult
import com.kontilo.telegram.service.WebhookSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class WebhookNotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val db = AppDatabase.getInstance(applicationContext)
        val dao = db.pendingNotificationDao()
        dao.releaseAllTelegramClaims()
        val url = db.appConfigDao().getValue(WEBHOOK_URL_KEY)?.takeIf { it.isNotBlank() } ?: DEFAULT_WEBHOOK_URL
        val secret = KeystoreTokenStorage(applicationContext).getToken().orEmpty()
        if (secret.isBlank()) return@withContext Result.failure()
        try {
            for (item in dao.getUnsent()) {
                if (isStopped) return@withContext Result.retry()
                if (dao.claimForTelegram(item.id) != 1) continue
                when (val result = WebhookSender().send(url, secret, item.eventId, item.appName, item.receivedAt, item.title, item.text)) {
                    WebhookResult.Accepted -> dao.markTelegramSent(item.id, System.currentTimeMillis())
                    is WebhookResult.Transient -> { dao.setLastError(item.id, result.detail); dao.releaseTelegramClaim(item.id); return@withContext Result.retry() }
                    is WebhookResult.Permanent -> { dao.setLastError(item.id, result.detail); dao.releaseTelegramClaim(item.id) }
                }
            }
            Result.success()
        } catch (e: Exception) {
            Log.e("WebhookWorker", "Webhook delivery failed", e); Result.retry()
        } finally { dao.releaseAllTelegramClaims() }
    }
    companion object {
        const val UNIQUE_WORK_NAME = "webhook-notification-forwarder"
        const val WEBHOOK_URL_KEY = "webhook_url"
        const val DEFAULT_WEBHOOK_URL = "https://home2.eland-neon.ts.net:8644/webhooks/kontilo-notification"
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<WebhookNotificationWorker>().setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
