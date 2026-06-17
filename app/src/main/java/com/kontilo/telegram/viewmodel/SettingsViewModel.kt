package com.kontilo.telegram.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.AppConfig
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

const val DEFAULT_INSTRUCTION = "Jarbas, estas são notificações de gasto. Processe cada uma no Kontilo usando as skills do kontilo-telegram. Obrigado!"

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val configDao = db.appConfigDao()

    private val _instruction = MutableStateFlow(DEFAULT_INSTRUCTION)
    val instruction: StateFlow<String> = _instruction.asStateFlow()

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
                // Save default on first access
                configDao.setValue(AppConfig("share_instruction", DEFAULT_INSTRUCTION))
            }
        }
    }

    fun updateInstruction(text: String) {
        _instruction.value = text
        _saved.value = false
    }

    fun save() {
        viewModelScope.launch {
            configDao.setValue(AppConfig("share_instruction", _instruction.value))
            _saved.value = true
        }
    }
}
