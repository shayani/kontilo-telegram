package com.kontilo.telegram.data.db.dao

import androidx.room.*
import com.kontilo.telegram.data.db.entity.MonitoredApp
import kotlinx.coroutines.flow.Flow

@Dao
interface MonitoredAppDao {
    @Query("SELECT * FROM monitored_apps WHERE enabled = 1")
    suspend fun getEnabledApps(): List<MonitoredApp>

    @Query("SELECT * FROM monitored_apps ORDER BY appName ASC")
    fun getAll(): Flow<List<MonitoredApp>>

    @Upsert
    suspend fun upsert(app: MonitoredApp)

    @Upsert
    suspend fun upsertAll(apps: List<MonitoredApp>)

    @Query("DELETE FROM monitored_apps")
    suspend fun deleteAll()
}
