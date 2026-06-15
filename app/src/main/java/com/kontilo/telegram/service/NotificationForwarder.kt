package com.kontilo.telegram.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.kontilo.telegram.MainActivity
import com.kontilo.telegram.R
import com.kontilo.telegram.data.NotificationEvent
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.network.TelegramClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * NotificationListenerService: receives all Android notifications and emits
 * filtered events via [events] SharedFlow.
 */
class NotificationForwarder : android.service.notification.NotificationListenerService() {

    companion object {
        private val _events = MutableSharedFlow<NotificationEvent>(extraBufferCapacity = 100)
        val events: SharedFlow<NotificationEvent> = _events
        private const val TAG = "NotificationForwarder"
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: AppDatabase

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        // Start the foreground service to keep the process alive
        startForegroundServiceCompat()
        Log.d(TAG, "NotificationForwarder created")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val packageName = sbn.packageName
        val notification = sbn.notification

        scope.launch {
            val enabledApps = database.monitoredAppDao().getEnabledApps()
            val isMonitored = enabledApps.any { it.packageName == packageName }

            if (!isMonitored) return@launch

            val appName = getAppName(packageName)
            val extras = notification.extras
            val title = extras.getString(Notification.EXTRA_TITLE) ?: "(sem título)"
            val text = extras.getString(Notification.EXTRA_TEXT)
                ?: extras.getString(Notification.EXTRA_BIG_TEXT)
                ?: extras.getString(Notification.EXTRA_SUMMARY_TEXT)
                ?: "(sem conteúdo)"

            val event = NotificationEvent(
                packageName = packageName,
                appName = appName,
                title = title,
                text = text
            )

            _events.tryEmit(event)
            Log.d(TAG, "Emitted: [$appName] $title — $text")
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
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "NotificationListener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d(TAG, "NotificationListener disconnected — rebinding...")
    }

    private fun startForegroundServiceCompat() {
        val intent = Intent(this, KeepAliveService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}

/**
 * Foreground service that keeps the process alive and processes events.
 * Android can't kill foreground services easily, so this guarantees
 * notifications are forwarded even when the user closes the app.
 */
class KeepAliveService : Service() {

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "kontilo_keepalive"
        private const val TAG = "KeepAliveService"
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: AppDatabase

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        startEventProcessing()
        Log.d(TAG, "KeepAliveService started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // If the service is killed, restart it
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Serviço ativo",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantém o kontilo-telegram ativo em segundo plano"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("kontilo-telegram")
            .setContentText("Encaminhando notificações ativas")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun startEventProcessing() {
        scope.launch {
            NotificationForwarder.events.collect { event ->
                val token = database.appConfigDao().getValue("bot_token")
                val chatId = database.appConfigDao().getValue("chat_id")
                if (token.isNullOrBlank() || chatId.isNullOrBlank()) {
                    Log.w(TAG, "Token or chatId not configured, skipping")
                    return@collect
                }

                val text = buildString {
                    append("@shay_hermes_bot ")
                    appendLine("📬 *${event.appName}*")
                    appendLine("**${event.title}**")
                    appendLine()
                    append(event.text)
                }

                TelegramClient.sendMessage(token, chatId, text)
            }
        }
    }
}
