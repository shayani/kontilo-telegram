package com.kontilo.telegram.viewmodel

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kontilo.telegram.data.db.AppDatabase
import com.kontilo.telegram.data.db.entity.MonitoredApp
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AppItem(
    val packageName: String,
    val appName: String,
    val enabled: Boolean
)

class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val pm = application.packageManager
    private val dao = db.monitoredAppDao()

    private val _apps = MutableStateFlow<List<AppItem>>(emptyList())
    val apps: StateFlow<List<AppItem>> = _apps.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        loadApps()
    }

    private fun loadApps() {
        viewModelScope.launch {
            val allApps = pm.getInstalledApplications(
                PackageManager.ApplicationInfoFlags.of(0)
            )

            // Mostra apps de usuário + apps de sistema com launcher (ex: Clima)
            val installed = allApps.filter { info ->
                val isUserApp = (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0
                val hasLauncher = pm.getLaunchIntentForPackage(info.packageName) != null
                isUserApp || hasLauncher
            }.sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

            dao.getAll().collect { monitored ->
                val monitoredPkgs = monitored.associate { it.packageName to it.enabled }
                _apps.value = installed.map { info ->
                    AppItem(
                        packageName = info.packageName,
                        appName = pm.getApplicationLabel(info).toString(),
                        enabled = monitoredPkgs[info.packageName] ?: false
                    )
                }
                _loading.value = false
            }
        }
    }

    fun toggleApp(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            val app = _apps.value.find { it.packageName == packageName } ?: return@launch
            dao.upsert(MonitoredApp(
                packageName = packageName,
                appName = app.appName,
                enabled = enabled
            ))
        }
    }
}
