package com.kontilo.telegram.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.worker.WebhookNotificationWorker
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
    val sent: Boolean = false,
    val lastError: String? = null
)

class PendingNotificationsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val dao = db.pendingNotificationDao()

    private val _items = MutableStateFlow<List<PendingItem>>(emptyList())
    val items: StateFlow<List<PendingItem>> = _items.asStateFlow()

    /** Só os itens que ainda não foram aceitos pelo Hermes. */
    private val _pending = MutableStateFlow<List<PendingItem>>(emptyList())
    val pending: StateFlow<List<PendingItem>> = _pending.asStateFlow()

    private val _isEmpty = MutableStateFlow(true)
    val isEmpty: StateFlow<Boolean> = _isEmpty.asStateFlow()

    private val dateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("pt-BR"))

    init {
        viewModelScope.launch {
            dao.getAll().collect { notifications ->
                val mapped = notifications.map { n ->
                    PendingItem(
                        id = n.id,
                        appName = n.appName,
                        title = n.title,
                        text = n.text,
                        receivedAt = n.receivedAt,
                        formattedTime = dateFormat.format(Date(n.receivedAt)),
                        description = n.description,
                        sent = n.telegramSentAt != null,
                        lastError = n.lastError
                    )
                }
                _items.value = mapped
                _pending.value = mapped.filter { !it.sent }
                _isEmpty.value = notifications.isEmpty()
            }
        }
    }

    /** Descarta o item: ação direta, sem confirmação. */
    fun remove(id: Long) {
        viewModelScope.launch { dao.deleteById(id) }
    }

    fun clearAll() {
        viewModelScope.launch { dao.deleteAll() }
    }

    fun updateDescription(id: Long, description: String?) {
        viewModelScope.launch { dao.updateDescription(id, description) }
    }

    /** Dispara a fila agora, sem esperar o próximo agendamento. */
    fun sendNow(id: Long? = null) {
        WebhookNotificationWorker.enqueue(getApplication())
    }
}
