package com.kontilo.telegram.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.room.withTransaction
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.PendingNotification
import com.kontilo.telegram.worker.WebhookNotificationWorker
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar
import java.util.Locale

/**
 * NotificationListenerService: coleta notificações dos apps monitorados e do WhatsApp verificado do Itaú.
 * Salva localmente no Room e dispara o envio ao webhook do Hermes via WorkManager.
 */
class NotificationForwarder : NotificationListenerService() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val insertMutex = Mutex()
    private lateinit var database: AppDatabase

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        Log.d(TAG, "NotificationForwarder created")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val packageName = sbn.packageName

        scope.launch {
            try {
                // 1. Extract notification data safely as CharSequence (prioritizing EXTRA_BIG_TEXT to prevent truncated captures)
                val extras = sbn.notification?.extras ?: return@launch
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "(sem título)"
                val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                    ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                    ?: extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()
                    ?: "(sem conteúdo)"

                // WhatsApp filter: only accept verified Itaú business sender
                val isItauWhatsAppNotification =
                    packageName == WHATSAPP_PACKAGE && isItauSender(title)

                // WhatsApp is never collected through generic app list
                if (packageName == WHATSAPP_PACKAGE && !isItauWhatsAppNotification) {
                    Log.d(TAG, "Skipped non-Itaú WhatsApp notification: [$title]")
                    return@launch
                }

                // Check regular apps against monitored list
                val enabledApps = database.monitoredAppDao().getEnabledApps()
                if (!isItauWhatsAppNotification &&
                    enabledApps.none { it.packageName == packageName }) {
                    return@launch
                }

                val appName = if (isItauWhatsAppNotification) "Itaú (WhatsApp)" else getAppName(packageName)
                val now = System.currentTimeMillis()

                insertMutex.withLock {
                    // Deduplication: skip if same appName + text already exists today
                    val calendar = Calendar.getInstance()
                    calendar.timeInMillis = now
                    calendar.set(Calendar.HOUR_OF_DAY, 0)
                    calendar.set(Calendar.MINUTE, 0)
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    val dayStart = calendar.timeInMillis
                    calendar.add(Calendar.DAY_OF_MONTH, 1)
                    val dayEnd = calendar.timeInMillis

                    val notificationId = database.withTransaction {
                        val dao = database.pendingNotificationDao()
                        val existing = dao.countDuplicateInDay(appName, text, dayStart, dayEnd)

                        if (existing > 0) {
                            null
                        } else {
                            dao.insert(
                                PendingNotification(
                                    appName = appName,
                                    title = title,
                                    text = text,
                                    receivedAt = now
                                )
                            )
                        }
                    }

                    if (notificationId == null) {
                        Log.d(TAG, "Skipped duplicate: [$appName] $title")
                        return@withLock
                    }

                    // Enfileira a entrega ao webhook somente depois do commit da transação.
                    WebhookNotificationWorker.enqueue(applicationContext)
                    Log.d(TAG, "Saved and queued notification $notificationId: [$appName] $title")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling notification from $packageName", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun getAppName(packageName: String): String {
        return try {
            val pm = packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "NotificationListener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d(TAG, "NotificationListener disconnected")
    }

    companion object {
        private const val TAG = "NotificationForwarder"
        const val WHATSAPP_PACKAGE = "com.whatsapp"

        private val ITAU_MESSAGE_COUNT_REGEX = Regex("""^ita[uú]\s*\([0-9]+\s*(mensagens?|novas? mensagens?)\)$""")

        fun isItauSender(title: String): Boolean {
            val trimmed = title.trim()
            val clean = (if (trimmed.startsWith("~")) trimmed.substring(1) else trimmed).trim()
            val normalized = clean.lowercase(Locale.ROOT)
            return normalized == "itaú" || normalized == "itau" ||
                ITAU_MESSAGE_COUNT_REGEX.matches(normalized)
        }
    }
}
