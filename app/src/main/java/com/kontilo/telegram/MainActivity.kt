package com.kontilo.telegram

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.kontilo.telegram.ui.AppListScreen
import com.kontilo.telegram.ui.MainScreen
import com.kontilo.telegram.ui.PendingNotificationsScreen
import com.kontilo.telegram.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private var currentScreen by mutableStateOf("main")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    when (currentScreen) {
                        "main" -> MainScreen(
                            onNavigateToAppList = { currentScreen = "applist" },
                            onNavigateToPending = { currentScreen = "pending" },
                            onNavigateToSettings = { currentScreen = "settings" }
                        )
                        "applist" -> AppListScreen(
                            onBack = { currentScreen = "main" }
                        )
                        "pending" -> PendingNotificationsScreen(
                            onBack = { currentScreen = "main" }
                        )
                        "settings" -> SettingsScreen(
                            onBack = { currentScreen = "main" }
                        )
                    }
                }
            }
        }
    }
}
