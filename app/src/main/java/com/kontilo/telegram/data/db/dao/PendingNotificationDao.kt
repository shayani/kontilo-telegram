package com.kontilo.telegram.data.db.dao

import androidx.room.*
import com.kontilo.telegram.data.db.entity.PendingNotification
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingNotificationDao {
    @Query("SELECT * FROM pending_notifications ORDER BY receivedAt DESC")
    fun getAll(): Flow<List<PendingNotification>>

    @Query("SELECT COUNT(*) FROM pending_notifications")
    suspend fun count(): Int

    @Insert
    suspend fun insert(notification: PendingNotification)

    @Delete
    suspend fun delete(notification: PendingNotification)

    @Query("DELETE FROM pending_notifications")
    suspend fun deleteAll()

    @Query("DELETE FROM pending_notifications WHERE id = :id")
    suspend fun deleteById(id: Long)
}
