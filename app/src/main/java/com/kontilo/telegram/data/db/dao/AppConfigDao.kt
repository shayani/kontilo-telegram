package com.kontilo.telegram.data.db.dao

import androidx.room.*
import com.kontilo.telegram.data.db.entity.AppConfig
import kotlinx.coroutines.flow.Flow

@Dao
interface AppConfigDao {
    @Query("SELECT value FROM app_config WHERE `key` = :key")
    suspend fun getValue(key: String): String?

    @Query("SELECT * FROM app_config")
    fun getAll(): Flow<List<AppConfig>>

    @Upsert
    suspend fun setValue(config: AppConfig)

    @Query("DELETE FROM app_config WHERE `key` = :key")
    suspend fun deleteValue(key: String)
}
