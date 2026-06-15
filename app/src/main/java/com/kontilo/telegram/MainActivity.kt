package com.kontilo.telegram

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.kontilo.telegram.service.NotificationForwarder
import com.kontilo.telegram.ui.AppListScreen
import com.kontilo.telegram.ui.MainScreen

class MainActivity : ComponentActivity() {

    private var currentScreen by mutableStateOf("main")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val intent = Intent(this, NotificationForwarder::class.java)
        startService(intent)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    when (currentScreen) {
                        "main" -> MainScreen(
                            onNavigateToAppList = { currentScreen = "applist" }
                        )
                        "applist" -> AppListScreen(
                            onBack = { currentScreen = "main" }
                        )
                    }
                }
            }
        }
    }
}
