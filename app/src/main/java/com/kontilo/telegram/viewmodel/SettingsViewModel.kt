package com.kontilo.telegram.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.AppConfig
import com.kontilo.telegram.security.KeystoreTokenStorage
import com.kontilo.telegram.security.TokenStorage
import com.kontilo.telegram.service.TelegramSendResult
import com.kontilo.telegram.service.TelegramSender
import com.kontilo.telegram.service.TelegramTopicResult
import com.kontilo.telegram.worker.TelegramNotificationWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

const val DEFAULT_INSTRUCTION = "Jarbas, estas são notificações de gasto. Processe cada uma no Kontilo usando as skills do kontilo-telegram. Obrigado!"
const val DEFAULT_CHAT_ID = TelegramNotificationWorker.DEFAULT_CHAT_ID
const val DEFAULT_FORUM_CHAT_ID = TelegramNotificationWorker.DEFAULT_FORUM_CHAT_ID

class SettingsViewModel(
    application: Application,
    private val tokenStorage: TokenStorage = KeystoreTokenStorage(application)
) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val configDao = db.appConfigDao()

    private val _instruction = MutableStateFlow(DEFAULT_INSTRUCTION)
    val instruction: StateFlow<String> = _instruction.asStateFlow()

    private val _tokenInput = MutableStateFlow("")
    val tokenInput: StateFlow<String> = _tokenInput.asStateFlow()

    private val _isTokenConfigured = MutableStateFlow(false)
    val isTokenConfigured: StateFlow<Boolean> = _isTokenConfigured.asStateFlow()

    private val _telegramChatId = MutableStateFlow(DEFAULT_CHAT_ID)
    val telegramChatId: StateFlow<String> = _telegramChatId.asStateFlow()

    private val _forumModeEnabled = MutableStateFlow(false)
    val forumModeEnabled: StateFlow<Boolean> = _forumModeEnabled.asStateFlow()

    private val _forumChatId = MutableStateFlow(DEFAULT_FORUM_CHAT_ID)
    val forumChatId: StateFlow<String> = _forumChatId.asStateFlow()

    private val _testResult = MutableStateFlow<String?>(null)
    val testResult: StateFlow<String?> = _testResult.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val stored = configDao.getValue("share_instruction")
            if (stored != null) {
                _instruction.value = stored
            } else {
                configDao.setValue(AppConfig("share_instruction", DEFAULT_INSTRUCTION))
            }

            // Chat ID configuration
            val storedChatId = configDao.getValue("telegram_chat_id")
            _telegramChatId.value = if (!storedChatId.isNullOrBlank()) storedChatId else DEFAULT_CHAT_ID

            // Forum (topic) mode configuration
            _forumModeEnabled.value = configDao.getValue("forum_mode_enabled") == "true"
            val storedForumChatId = configDao.getValue("forum_chat_id")
            _forumChatId.value = if (!storedForumChatId.isNullOrBlank()) storedForumChatId else DEFAULT_FORUM_CHAT_ID

            // Token migration & status check
            val legacyRoomToken = configDao.getValue("telegram_bot_token")
            if (!legacyRoomToken.isNullOrBlank()) {
                if (!tokenStorage.isTokenConfigured()) {
                    tokenStorage.saveToken(legacyRoomToken)
                }
                // Purge plaintext token from Room SQLite
                configDao.deleteValue("telegram_bot_token")
            }

            _isTokenConfigured.value = tokenStorage.isTokenConfigured()
        }
    }

    fun updateInstruction(text: String) {
        _instruction.value = text
        _saved.value = false
    }

    fun updateTokenInput(text: String) {
        _tokenInput.value = text
        _saved.value = false
    }

    fun updateTelegramChatId(text: String) {
        _telegramChatId.value = text
        _saved.value = false
    }

    fun updateForumModeEnabled(enabled: Boolean) {
        _forumModeEnabled.value = enabled
        _saved.value = false
    }

    fun updateForumChatId(text: String) {
        _forumChatId.value = text
        _saved.value = false
    }

    /**
     * Runs the full delivery cycle against the API: createForumTopic + sendMessage.
     * Uses the current unsaved inputs (forum mode must be enabled) or falls back to
     * the current normal chat. Result feedback is non-sensitive (token redacted).
     */
    fun testDelivery(forumMode: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val token = tokenStorage.getToken()
            if (token.isNullOrBlank()) {
                _testResult.value = "⚠️ Configure e salve o token do bot primeiro."
                return@launch
            }

            val chatId = if (forumMode) _forumChatId.value.trim() else _telegramChatId.value.trim()
            val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date())
            val sender = TelegramSender()

            if (forumMode) {
                val topicTitle = "✅ Kontilo — teste $time"
                when (val topic = sender.createTopic(token, chatId, topicTitle)) {
                    is TelegramTopicResult.Success -> {
                        when (val send = sender.sendNotification(
                            token = token,
                            chatId = chatId,
                            text = "🧪 Teste do kontilo-telegram ($time). Ciclo tópico + mensagem OK.",
                            messageThreadId = topic.threadId,
                            disableNotification = true
                        )) {
                            is TelegramSendResult.Success ->
                                _testResult.value = "✅ Tópico criado e mensagem enviada (thread ${topic.threadId})."
                            is TelegramSendResult.TransientError ->
                                _testResult.value = "⚠️ Tópico criado, falha na mensagem: ${send.statusCode}"
                            is TelegramSendResult.PermanentError ->
                                _testResult.value = "❌ Tópico criado, mensagem recusada: ${send.statusCode}"
                        }
                    }
                    is TelegramTopicResult.TransientError ->
                        _testResult.value = "⚠️ Falha transitória ao criar tópico: ${topic.statusCode}"
                    is TelegramTopicResult.PermanentError ->
                        _testResult.value = "❌ Falha ao criar tópico: ${topic.statusCode} (chat correto? bot é dono da DM?)"
                }
            } else {
                when (val send = sender.sendNotification(
                    token = token,
                    chatId = chatId,
                    text = "🧪 Teste do kontilo-telegram ($time).",
                )) {
                    is TelegramSendResult.Success ->
                        _testResult.value = "✅ Mensagem de teste enviada."
                    is TelegramSendResult.TransientError ->
                        _testResult.value = "⚠️ Falha transitória: ${send.statusCode}"
                    is TelegramSendResult.PermanentError ->
                        _testResult.value = "❌ Falha permanente: ${send.statusCode}"
                }
            }
        }
    }

    fun clearToken() {
        tokenStorage.clearToken()
        _tokenInput.value = ""
        _isTokenConfigured.value = false
        _saved.value = false
        viewModelScope.launch {
            configDao.deleteValue("telegram_bot_token")
        }
    }

    fun save() {
        viewModelScope.launch {
            configDao.setValue(AppConfig("share_instruction", _instruction.value))

            val chatIdToSave = _telegramChatId.value.trim().ifEmpty { DEFAULT_CHAT_ID }
            configDao.setValue(AppConfig("telegram_chat_id", chatIdToSave))

            val forumChatToSave = _forumChatId.value.trim().ifEmpty { DEFAULT_FORUM_CHAT_ID }
            configDao.setValue(AppConfig("forum_chat_id", forumChatToSave))
            configDao.setValue(AppConfig("forum_mode_enabled", _forumModeEnabled.value.toString()))

            if (_tokenInput.value.isNotBlank()) {
                tokenStorage.saveToken(_tokenInput.value.trim())
                _tokenInput.value = ""
            }

            // Ensure Room never holds plaintext token
            configDao.deleteValue("telegram_bot_token")

            val configured = tokenStorage.isTokenConfigured()
            _isTokenConfigured.value = configured

            // Trigger worker to process any backlog if token is ready
            if (configured) {
                TelegramNotificationWorker.enqueue(getApplication())
            }

            _saved.value = true
        }
    }
}
