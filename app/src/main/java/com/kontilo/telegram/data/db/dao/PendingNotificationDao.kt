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
    suspend fun insert(notification: PendingNotification): Long

    @Delete
    suspend fun delete(notification: PendingNotification)

    @Query("DELETE FROM pending_notifications")
    suspend fun deleteAll()

    @Query("DELETE FROM pending_notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM pending_notifications WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PendingNotification?

    @Query("UPDATE pending_notifications SET description = :description WHERE id = :id")
    suspend fun updateDescription(id: Long, description: String?)

    @Query("UPDATE pending_notifications SET lastError = :error WHERE id = :id")
    suspend fun setLastError(id: Long, error: String?)

    @Query("SELECT * FROM pending_notifications WHERE telegramSentAt IS NULL AND telegramSending = 0 ORDER BY receivedAt ASC")
    suspend fun getUnsent(): List<PendingNotification>

    @Query("UPDATE pending_notifications SET telegramSending = 1 WHERE id = :id AND telegramSentAt IS NULL AND telegramSending = 0")
    suspend fun claimForSend(id: Long): Int

    @Query("UPDATE pending_notifications SET telegramSending = 0 WHERE id = :id AND telegramSentAt IS NULL")
    suspend fun releaseClaim(id: Long): Int

    @Query("UPDATE pending_notifications SET telegramSending = 0 WHERE telegramSentAt IS NULL")
    suspend fun releaseAllClaims(): Int

    @Query("UPDATE pending_notifications SET telegramSentAt = :sentAt, telegramSending = 0, lastError = NULL WHERE id = :id AND telegramSentAt IS NULL")
    suspend fun markSent(id: Long, sentAt: Long): Int

    /** Item pendente mais antigo (null se a fila está vazia). Base do alerta de 1 hora. */
    @Query("SELECT * FROM pending_notifications WHERE telegramSentAt IS NULL ORDER BY receivedAt ASC LIMIT 1")
    suspend fun oldestPending(): PendingNotification?

    @Query("SELECT COUNT(*) FROM pending_notifications WHERE telegramSentAt IS NULL")
    suspend fun countUnsent(): Int

    @Query("SELECT MAX(telegramSentAt) FROM pending_notifications WHERE telegramSentAt IS NOT NULL")
    suspend fun lastSentAt(): Long?
}
