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
    version = 8,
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

        private val MIGRATION_3_4 = Migration(3, 4) { db ->
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `telegramSentAt` INTEGER DEFAULT NULL")
        }

        private val MIGRATION_4_5 = Migration(4, 5) { db ->
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `telegramSending` INTEGER NOT NULL DEFAULT 0")
        }

        private val MIGRATION_3_5 = Migration(3, 5) { db ->
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `telegramSentAt` INTEGER DEFAULT NULL")
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `telegramSending` INTEGER NOT NULL DEFAULT 0")
        }

        private val MIGRATION_5_6 = Migration(5, 6) { db ->
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_pending_notifications_appName_text_receivedAt` " +
                    "ON `pending_notifications` (`appName`, `text`, `receivedAt`)"
            )
        }

        private val MIGRATION_6_7 = Migration(6, 7) { db ->
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `threadId` INTEGER DEFAULT NULL")
        }

        private val MIGRATION_7_8 = Migration(7, 8) { db ->
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `eventId` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `pending_notifications` ADD COLUMN `lastError` TEXT DEFAULT NULL")
            db.execSQL("UPDATE `pending_notifications` SET `eventId` = lower(hex(randomblob(16))) WHERE `eventId` = ''")
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kontilo_telegram.db"
                ).addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_3_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8
                )
                 .build().also { INSTANCE = it }
            }
    }
}
