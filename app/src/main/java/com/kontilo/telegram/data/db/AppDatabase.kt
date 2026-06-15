package com.kontilo.telegram.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.kontilo.telegram.data.db.dao.AppConfigDao
import com.kontilo.telegram.data.db.dao.MonitoredAppDao
import com.kontilo.telegram.data.db.entity.AppConfig
import com.kontilo.telegram.data.db.entity.MonitoredApp

@Database(entities = [AppConfig::class, MonitoredApp::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appConfigDao(): AppConfigDao
    abstract fun monitoredAppDao(): MonitoredAppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kontilo_telegram.db"
                ).build().also { INSTANCE = it }
            }
    }
}
