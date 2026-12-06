package com.kontilo.telegram.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.kontilo.telegram.R
import androidx.core.content.ContextCompat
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
import com.kontilo.telegram.service.WebhookResult
import com.kontilo.telegram.service.WebhookSender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Envia as notificações pendentes ao webhook do Hermes.
 *
 * A fila vive no Room: um item só sai da lista quando o webhook responde 202.
 * Falha transitória (rede, 5xx, 408, 429) mantém o item pendente e agenda nova
 * tentativa com backoff exponencial — isso cobre o Tailscale desconectado sem
 * precisar detectá-lo.
 */
class WebhookNotificationWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val db = AppDatabase.getInstance(applicationContext)
        val dao = db.pendingNotificationDao()
        val storage = KeystoreTokenStorage(applicationContext)

        val secret = storage.getWebhookSecret()
        if (secret.isNullOrBlank()) {
            Log.w(TAG, "Segredo do webhook não configurado; mantendo itens pendentes.")
            dao.releaseAllClaims()
            return@withContext Result.failure()
        }

        val url = db.appConfigDao().getValue(WEBHOOK_URL_KEY)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: DEFAULT_WEBHOOK_URL

        val sender = WebhookSender()

        try {
            // Recupera claims órfãos de execuções interrompidas.
            dao.releaseAllClaims()

            var retryNeeded = false

            outer@ while (!isStopped) {
                val pending = dao.getUnsent()
                if (pending.isEmpty()) break

                for (item in pending) {
                    if (isStopped) return@withContext Result.retry()
                    if (dao.claimForSend(item.id) != 1) continue

                    when (val result = sender.send(
                        url = url,
                        secret = secret,
                        eventId = item.eventId,
                        appName = item.appName,
                        receivedAt = item.receivedAt,
                        title = item.title,
                        text = item.text
                    )) {
                        WebhookResult.Accepted -> {
                            dao.markSent(item.id, System.currentTimeMillis())
                            Log.d(TAG, "Notificação ${item.id} aceita pelo Hermes.")
                        }

                        is WebhookResult.Transient -> {
                            dao.setLastError(item.id, result.detail)
                            dao.releaseClaim(item.id)
                            Log.w(TAG, "Falha transitória em ${item.id}: ${result.detail}")
                            retryNeeded = true
                            break@outer
                        }

                        is WebhookResult.Permanent -> {
                            // Mantém visível na lista, sem repetir em loop.
                            dao.setLastError(item.id, result.detail)
                            dao.releaseClaim(item.id)
                            Log.e(TAG, "Falha permanente em ${item.id}: ${result.detail}")
                        }
                    }
                }
            }

            PendingAlert.evaluate(applicationContext, db)

            if (retryNeeded) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Erro inesperado ao enviar ao webhook", e)
            Result.retry()
        } finally {
            dao.releaseAllClaims()
        }
    }

    companion object {
        private const val TAG = "WebhookWorker"
        const val UNIQUE_WORK_NAME = "webhook-notification-forwarder"
        const val WEBHOOK_URL_KEY = "webhook_url"
        const val DEFAULT_WEBHOOK_URL =
            "https://home2.eland-neon.ts.net:8644/webhooks/kontilo-notification"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<WebhookNotificationWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }
    }
}

/**
 * Alerta discreto quando a pendência mais antiga passa de uma hora na fila.
 * Usa uma notificação de prioridade baixa e só reavisa quando o item mais
 * antigo muda, evitando repetir a cada tentativa.
 */
object PendingAlert {
    private const val CHANNEL_ID = "kontilo_pendentes"
    private const val NOTIFICATION_ID = 4711
    private const val TAG = "PendingAlert"
    private const val THRESHOLD_MS = 60L * 60L * 1000L
    private const val PREFS = "kontilo_pending_alert"
    private const val KEY_ALERTED_EVENT = "alerted_event_id"

    suspend fun evaluate(context: Context, db: AppDatabase) {
        val oldest = db.pendingNotificationDao().oldestPending()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val manager = ContextCompat.getSystemService(context, NotificationManager::class.java)
            ?: return

        if (oldest == null) {
            manager.cancel(NOTIFICATION_ID)
            prefs.edit().remove(KEY_ALERTED_EVENT).apply()
            return
        }

        val age = System.currentTimeMillis() - oldest.receivedAt
        if (age < THRESHOLD_MS) return

        // Só alerta uma vez por item mais antigo.
        if (prefs.getString(KEY_ALERTED_EVENT, null) == oldest.eventId) return

        if (ContextCompat.checkSelfPermission(context, "android.permission.POST_NOTIFICATIONS") !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.d(TAG, "Sem permissão para notificar; alerta ignorado.")
            return
        }

        ensureChannel(context, manager)
        val count = db.pendingNotificationDao().countUnsent()

        val builder: NotificationCompat.Builder =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_pending)
                .setContentTitle("$count notificações ainda não enviadas")
                .setContentText("A mais antiga está pendente há mais de uma hora.")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)

        manager.notify(NOTIFICATION_ID, builder.build())
        prefs.edit().putString(KEY_ALERTED_EVENT, oldest.eventId).apply()
    }

    private fun ensureChannel(context: Context, manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Notificações pendentes",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Avisos de notificações que ainda não chegaram ao Hermes." }
        manager.createNotificationChannel(channel)
    }
}
