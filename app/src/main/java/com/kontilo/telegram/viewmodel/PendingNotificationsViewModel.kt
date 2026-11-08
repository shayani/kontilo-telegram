package com.kontilo.telegram.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.PendingNotification
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class PendingItem(
    val id: Long,
    val appName: String,
    val title: String,
    val text: String,
    val receivedAt: Long,
    val formattedTime: String,
    val description: String? = null,
    val telegramSentAt: Long? = null
)

class PendingNotificationsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val dao = db.pendingNotificationDao()
    private val configDao = db.appConfigDao()

    private val _items = MutableStateFlow<List<PendingItem>>(emptyList())
    val items: StateFlow<List<PendingItem>> = _items.asStateFlow()

    private val _isEmpty = MutableStateFlow(true)
    val isEmpty: StateFlow<Boolean> = _isEmpty.asStateFlow()

    private var instruction: String = DEFAULT_INSTRUCTION

    private val dateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))

    init {
        viewModelScope.launch {
            // Load instruction from DB
            val stored = configDao.getValue("share_instruction")
            if (stored != null) instruction = stored

            dao.getAll().collect { notifications ->
                _items.value = notifications.map { n ->
                    PendingItem(
                        id = n.id,
                        appName = n.appName,
                        title = n.title,
                        text = n.text,
                        receivedAt = n.receivedAt,
                        formattedTime = dateFormat.format(Date(n.receivedAt)),
                        description = n.description,
                        telegramSentAt = n.telegramSentAt
                    )
                }
                _isEmpty.value = notifications.isEmpty()
            }
        }
    }

    fun remove(id: Long) {
        viewModelScope.launch {
            dao.deleteById(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            dao.deleteAll()
        }
    }

    fun updateDescription(id: Long, description: String?) {
        viewModelScope.launch {
            dao.updateDescription(id, description)
        }
    }

    fun buildShareText(): String {
        val list = _items.value
        if (list.isEmpty()) return ""

        val now = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
            .format(Date(System.currentTimeMillis()))

        return buildString {
            // Instruction prefix
            appendLine(instruction)
            appendLine("─".repeat(24))
            appendLine()
            // List header
            appendLine("📋 Notificações pendentes — $now")
            appendLine("Total: ${list.size}")
            appendLine()
            // Individual notifications
            list.forEachIndexed { i, item ->
                appendLine("📬 *${item.appName}*")
                appendLine("**${item.title}**")
                appendLine(item.text)
                if (!item.description.isNullOrBlank()) {
                    appendLine("📝 ${item.description}")
                }
                if (i < list.size - 1) {
                    appendLine("──")
                }
                appendLine()
            }
        }
    }

    fun createShareIntent(): Intent {
        val text = buildShareText()
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, "kontilo-telegram: ${_items.value.size} notificações")
        }
    }
}
