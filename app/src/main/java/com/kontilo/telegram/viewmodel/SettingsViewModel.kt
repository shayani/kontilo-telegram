package com.kontilo.telegram.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.AppConfig
import com.kontilo.telegram.security.KeystoreTokenStorage
import com.kontilo.telegram.security.TokenStorage
import com.kontilo.telegram.worker.TelegramNotificationWorker
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

const val DEFAULT_INSTRUCTION = "Jarbas, estas são notificações de gasto. Processe cada uma no Kontilo usando as skills do kontilo-telegram. Obrigado!"
const val DEFAULT_CHAT_ID = TelegramNotificationWorker.DEFAULT_CHAT_ID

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
