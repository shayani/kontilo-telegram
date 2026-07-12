package com.kontilo.telegram.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kontilo.telegram.data.db.dao.AppConfigDao
import com.kontilo.telegram.data.db.dao.MonitoredAppDao
import com.kontilo.telegram.data.db.dao.PendingNotificationDao
import com.kontilo.telegram.data.db.entity.AppConfig
import com.kontilo.telegram.data.db.entity.MonitoredApp
import com.kontilo.telegram.data.db.entity.PendingNotification

@Database(
    entities = [AppConfig::class, MonitoredApp::class, PendingNotification::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appConfigDao(): AppConfigDao
    abstract fun monitoredAppDao(): MonitoredAppDao
    abstract fun pendingNotificationDao(): PendingNotificationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = Migration(1, 2) { db ->
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `pending_notifications` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `appName` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `text` TEXT NOT NULL,
                    `receivedAt` INTEGER NOT NULL DEFAULT 0
                )"""
            )
        }

        private val MIGRATION_2_3 = Migration(2, 3) { db ->
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `description` TEXT DEFAULT NULL")
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kontilo_telegram.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                 .build().also { INSTANCE = it }
            }
    }
}
