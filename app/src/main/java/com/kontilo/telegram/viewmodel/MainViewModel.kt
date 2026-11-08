package com.kontilo.telegram.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DeliveryHealth(
    val lastSentAt: Long? = null,
    val unsentCount: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = AppDatabase.getInstance(application).pendingNotificationDao()

    private val _health = MutableStateFlow(DeliveryHealth())
    val health: StateFlow<DeliveryHealth> = _health.asStateFlow()

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _health.value = DeliveryHealth(
                    lastSentAt = dao.lastSentAt(),
                    unsentCount = dao.countUnsent()
                )
            } catch (_: Exception) {
                // Keep last known values; diagnostics are best-effort.
            }
        }
    }
}
