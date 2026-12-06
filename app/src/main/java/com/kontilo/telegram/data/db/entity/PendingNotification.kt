package com.kontilo.telegram.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_notifications",
    indices = [Index(value = ["appName", "text", "receivedAt"])]
)
data class PendingNotification(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val appName: String,
    val title: String,
    val text: String,
    val receivedAt: Long = System.currentTimeMillis(),
    val description: String? = null,
    val telegramSentAt: Long? = null,
    val telegramSending: Boolean = false,
    val threadId: Long? = null,
    val eventId: String = java.util.UUID.randomUUID().toString(),
    val lastError: String? = null
)
