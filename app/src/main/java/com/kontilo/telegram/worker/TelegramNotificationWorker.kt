package com.kontilo.telegram.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.security.KeystoreTokenStorage
import com.kontilo.telegram.service.TelegramMessageFormatter
import com.kontilo.telegram.service.TelegramSendResult
import com.kontilo.telegram.service.TelegramSender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class TelegramNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val database = AppDatabase.getInstance(applicationContext)
        val dao = database.pendingNotificationDao()
        val tokenStorage = KeystoreTokenStorage(applicationContext)

        val token = tokenStorage.getToken()
        if (token.isNullOrBlank()) {
            Log.w(TAG, "Telegram bot token is not configured. Releasing claims and aborting.")
            dao.releaseAllTelegramClaims()
            return@withContext Result.failure()
        }

        val configDao = database.appConfigDao()
        val configuredChatId = configDao.getValue(TELEGRAM_CHAT_ID_KEY)
        val chatId = if (!configuredChatId.isNullOrBlank()) configuredChatId else DEFAULT_CHAT_ID

        val sender = TelegramSender()

        try {
            // Recover any orphaned claims from prior worker runs interrupted unexpectedly
            dao.releaseAllTelegramClaims()

            while (!isStopped) {
                val unsentList = dao.getUnsent()
                if (unsentList.isEmpty()) {
                    break
                }

                for (notification in unsentList) {
                    if (isStopped) {
                        return@withContext Result.retry()
                    }

                    if (dao.claimForTelegram(notification.id) != 1) {
                        continue
                    }

                    val message = TelegramMessageFormatter.format(
                        appName = notification.appName,
                        title = notification.title,
                        text = notification.text,
                        description = notification.description
                    )

                    when (val sendResult = sender.sendNotification(token, chatId, message)) {
                        is TelegramSendResult.Success -> {
                            dao.markTelegramSent(notification.id, System.currentTimeMillis())
                            Log.d(TAG, "Notification ${notification.id} marked as sent.")
                        }
                        is TelegramSendResult.TransientError -> {
                            dao.releaseTelegramClaim(notification.id)
                            Log.w(TAG, "Transient failure on notification ${notification.id} (code ${sendResult.statusCode}). Retrying later.")
                            return@withContext Result.retry()
                        }
                        is TelegramSendResult.PermanentError -> {
                            dao.releaseTelegramClaim(notification.id)
                            Log.e(TAG, "Permanent failure on notification ${notification.id} (code ${sendResult.statusCode}). Aborting run.")
                            return@withContext Result.failure()
                        }
                    }

                    // Polite pacing between multiple messages to stay within Telegram rate limits
                    if (unsentList.size > 1) {
                        kotlinx.coroutines.delay(500)
                    }
                }
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error in TelegramNotificationWorker", e)
            Result.retry()
        } finally {
            dao.releaseAllTelegramClaims()
        }
    }

    companion object {
        private const val TAG = "TelegramWorker"
        const val UNIQUE_WORK_NAME = "telegram-notification-forwarder"
        const val TELEGRAM_CHAT_ID_KEY = "telegram_chat_id"
        const val DEFAULT_CHAT_ID = "-5300160495"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<TelegramNotificationWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    15,
                    TimeUnit.SECONDS
                )
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }
    }
}
