package com.kontilo.telegram.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.AppConfig
import com.kontilo.telegram.security.KeystoreTokenStorage
import com.kontilo.telegram.security.TokenStorage
import com.kontilo.telegram.service.ShareMessageFormatter
import com.kontilo.telegram.service.WebhookResult
import com.kontilo.telegram.service.WebhookSender
import com.kontilo.telegram.worker.WebhookNotificationWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

const val DEFAULT_WEBHOOK_URL = WebhookNotificationWorker.DEFAULT_WEBHOOK_URL
const val DEFAULT_INSTRUCTION = ShareMessageFormatter.DEFAULT_INSTRUCTION

class SettingsViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val tokenStorage: TokenStorage = KeystoreTokenStorage(application)
    private val db = AppDatabase.getInstance(application)
    private val configDao = db.appConfigDao()

    private val _instruction = MutableStateFlow(DEFAULT_INSTRUCTION)
    val instruction: StateFlow<String> = _instruction.asStateFlow()

    private val _webhookUrl = MutableStateFlow(DEFAULT_WEBHOOK_URL)
    val webhookUrl: StateFlow<String> = _webhookUrl.asStateFlow()

    private val _secretInput = MutableStateFlow("")
    val secretInput: StateFlow<String> = _secretInput.asStateFlow()

    private val _isSecretConfigured = MutableStateFlow(false)
    val isSecretConfigured: StateFlow<Boolean> = _isSecretConfigured.asStateFlow()

    private val _testResult = MutableStateFlow<String?>(null)
    val testResult: StateFlow<String?> = _testResult.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val storedInstruction = configDao.getValue(ShareMessageFormatter.SHARE_INSTRUCTION_KEY)
            _instruction.value = storedInstruction ?: DEFAULT_INSTRUCTION
            val storedUrl = configDao.getValue(WebhookNotificationWorker.WEBHOOK_URL_KEY)
            _webhookUrl.value = if (!storedUrl.isNullOrBlank()) storedUrl else DEFAULT_WEBHOOK_URL
            _isSecretConfigured.value = tokenStorage.isWebhookSecretConfigured()
        }
    }

    fun updateInstruction(text: String) {
        _instruction.value = text
        _saved.value = false
    }

    fun updateWebhookUrl(text: String) {
        _webhookUrl.value = text
        _saved.value = false
    }

    fun updateSecretInput(text: String) {
        _secretInput.value = text
        _saved.value = false
    }

    /**
     * Envia um evento de teste ao webhook configurado, sem gravar nada na fila.
     * O retorno é não sensível: o segredo nunca aparece na mensagem.
     */
    fun testDelivery() {
        viewModelScope.launch(Dispatchers.IO) {
            val secret = _secretInput.value.trim()
                .ifBlank { tokenStorage.getWebhookSecret().orEmpty() }
            if (secret.isBlank()) {
                _testResult.value = "Configure e salve o segredo do webhook primeiro."
                return@launch
            }

            val url = _webhookUrl.value.trim().ifEmpty { DEFAULT_WEBHOOK_URL }
            val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date())

            when (val result = WebhookSender().send(
                url = url,
                secret = secret,
                eventId = java.util.UUID.randomUUID().toString(),
                appName = "Teste",
                receivedAt = System.currentTimeMillis(),
                title = "Teste do app ($time)",
                text = "Evento de teste do kontilo-telegram. Não há valor, conta ou estabelecimento."
            )) {
                WebhookResult.Accepted -> _testResult.value = "Aceito pelo Hermes (202)."
                is WebhookResult.Transient -> _testResult.value = "Falha transitória: ${result.detail}"
                is WebhookResult.Permanent -> _testResult.value = "Recusado: ${result.detail}"
            }
        }
    }

    fun clearSecret() {
        tokenStorage.saveWebhookSecret(null)
        _secretInput.value = ""
        _isSecretConfigured.value = false
        _saved.value = false
    }

    fun save() {
        viewModelScope.launch {
            configDao.setValue(
                AppConfig(ShareMessageFormatter.SHARE_INSTRUCTION_KEY, _instruction.value.trim())
            )

            val urlToSave = _webhookUrl.value.trim().ifEmpty { DEFAULT_WEBHOOK_URL }
            configDao.setValue(AppConfig(WebhookNotificationWorker.WEBHOOK_URL_KEY, urlToSave))

            if (_secretInput.value.isNotBlank()) {
                tokenStorage.saveWebhookSecret(_secretInput.value.trim())
                _secretInput.value = ""
            }

            _isSecretConfigured.value = tokenStorage.isWebhookSecretConfigured()

            if (_isSecretConfigured.value) {
                WebhookNotificationWorker.enqueue(getApplication())
            }

            _saved.value = true
        }
    }
}
