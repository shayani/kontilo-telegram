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

            // 3. Save locally — user decides when/if to share
            database.pendingNotificationDao().insert(
                PendingNotification(
                    appName = appName,
                    title = title,
                    text = text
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
