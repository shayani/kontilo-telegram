package com.kontilo.telegram.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.AppConfig
import com.kontilo.telegram.service.NotificationForwarder
import com.kontilo.telegram.network.TelegramClient
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ConfigState(
    val botToken: String = "",
    val chatId: String = "",
    val isSaving: Boolean = false,
    val isSendingTest: Boolean = false,
    val testResult: String? = null
)

data class ServiceState(
    val isRunning: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val configDao = db.appConfigDao()

    private val _configState = MutableStateFlow(ConfigState())
    val configState: StateFlow<ConfigState> = _configState.asStateFlow()

    private val _serviceState = MutableStateFlow(ServiceState())
    val serviceState: StateFlow<ServiceState> = _serviceState.asStateFlow()

    init {
        loadConfig()
        viewModelScope.launch {
            NotificationForwarder.events.collect { event ->
                val config = _configState.value
                if (config.botToken.isBlank() || config.chatId.isBlank()) return@collect

                val text = buildString {
                    append("@shay_hermes_bot ")
                    appendLine("📬 *${event.appName}*")
                    appendLine("**${event.title}**")
                    appendLine()
                    append(event.text)
                }

                TelegramClient.sendMessage(config.botToken, config.chatId, text)
            }
        }
    }

    private fun loadConfig() {
        viewModelScope.launch {
            val token = configDao.getValue("bot_token") ?: ""
            val chatId = configDao.getValue("chat_id") ?: ""
            _configState.value = ConfigState(botToken = token, chatId = chatId)
        }
    }

    fun updateBotToken(token: String) {
        _configState.value = _configState.value.copy(botToken = token)
    }

    fun updateChatId(chatId: String) {
        _configState.value = _configState.value.copy(chatId = chatId)
    }

    fun saveConfig() {
        viewModelScope.launch {
            _configState.value = _configState.value.copy(isSaving = true)
            val state = _configState.value
            configDao.setValue(AppConfig("bot_token", state.botToken))
            configDao.setValue(AppConfig("chat_id", state.chatId))
            _configState.value = _configState.value.copy(isSaving = false)
        }
    }

    fun sendTestMessage() {
        viewModelScope.launch {
            val config = _configState.value
            _configState.value = config.copy(isSendingTest = true, testResult = null)

            val error = TelegramClient.sendMessage(
                config.botToken, config.chatId,
                "🔔 *kontilo-telegram*\nTeste de conexão OK ✅"
            )

            _configState.value = _configState.value.copy(
                isSendingTest = false,
                testResult = if (error == null) "✅ Mensagem enviada para o grupo!"
                    else "❌ $error"
            )
        }
    }
}
