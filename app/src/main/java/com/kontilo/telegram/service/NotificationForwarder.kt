package com.kontilo.telegram.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.PendingNotification
import kotlinx.coroutines.*

/**
 * NotificationListenerService: saves monitored notifications locally.
 * Messages are NOT sent automatically — the user reviews, removes what
 * they don't want, and shares them via Android's native Share intent.
 */
class NotificationForwarder : NotificationListenerService() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: AppDatabase

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        Log.d(TAG, "NotificationForwarder created")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val packageName = sbn.packageName

        scope.launch {
            // 1. Check if app is monitored
            val enabledApps = database.monitoredAppDao().getEnabledApps()
            if (enabledApps.none { it.packageName == packageName }) return@launch

            // 2. Extract notification data
            val appName = getAppName(packageName)
            val extras = sbn.notification.extras
            val title = extras.getString(Notification.EXTRA_TITLE) ?: "(sem título)"
            val text = extras.getString(Notification.EXTRA_TEXT)
                ?: extras.getString(Notification.EXTRA_BIG_TEXT)
                ?: extras.getString(Notification.EXTRA_SUMMARY_TEXT)
                ?: "(sem conteúdo)"

            val now = System.currentTimeMillis()

            // 3. Deduplication: skip if same appName + text already exists today
            val calendar = java.util.Calendar.getInstance()
            calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
            calendar.set(java.util.Calendar.MINUTE, 0)
            calendar.set(java.util.Calendar.SECOND, 0)
            calendar.set(java.util.Calendar.MILLISECOND, 0)
            val dayStart = calendar.timeInMillis
            val dayEnd = dayStart + 86_400_000L // 24h

            val existing = database.pendingNotificationDao()
                .countDuplicateInDay(appName, text, dayStart, dayEnd)

            if (existing > 0) {
                Log.d(TAG, "Skipped duplicate: [$appName] $title")
                return@launch
            }

            // 4. Save locally — user decides when/if to share
            database.pendingNotificationDao().insert(
                PendingNotification(
                    appName = appName,
                    title = title,
                    text = text,
                    receivedAt = now
                )
            )
            Log.d(TAG, "Saved: [$appName] $title")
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

    companion object {
        private const val TAG = "NotificationForwarder"
    }
}
