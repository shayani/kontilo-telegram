package com.kontilo.telegram.data.db.dao

import androidx.room.*
import com.kontilo.telegram.data.db.entity.PendingNotification
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingNotificationDao {
    @Query("SELECT * FROM pending_notifications ORDER BY receivedAt DESC, title ASC")
    fun getAll(): Flow<List<PendingNotification>>

    @Query("SELECT COUNT(*) FROM pending_notifications")
    suspend fun count(): Int

    /** Check if a notification with same appName + text exists within the same day */
    @Query("""
        SELECT COUNT(*) FROM pending_notifications
        WHERE appName = :appName AND text = :text
        AND receivedAt >= :dayStart AND receivedAt < :dayEnd
    """)
    suspend fun countDuplicateInDay(appName: String, text: String, dayStart: Long, dayEnd: Long): Int

    @Insert
    suspend fun insert(notification: PendingNotification)

    @Delete
    suspend fun delete(notification: PendingNotification)

    @Query("DELETE FROM pending_notifications")
    suspend fun deleteAll()

    @Query("DELETE FROM pending_notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE pending_notifications SET description = :description WHERE id = :id")
    suspend fun updateDescription(id: Long, description: String?)
}
