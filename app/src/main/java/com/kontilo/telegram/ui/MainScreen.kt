package com.kontilo.telegram.ui

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kontilo.telegram.BuildConfig
import com.kontilo.telegram.service.NotificationForwarder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigateToAppList: () -> Unit = {},
    onNavigateToPending: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {}
) {
    val context = LocalContext.current

    val isListenerEnabled = remember {
        val cn = ComponentName(context, NotificationForwarder::class.java)
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: ""
        flat.contains(cn.flattenToString())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("kontilo-telegram v${BuildConfig.VERSION_NAME}") },
                actions = {
                    TextButton(onClick = onNavigateToSettings) {
                        Text("⚙️")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Seção: Permissão de notificações
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📡 Acesso a Notificações", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    if (isListenerEnabled) {
                        Text("✅ Concedido", color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "As notificações dos apps monitorados serão coletadas automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("❌ Negado", color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            )
                        }) { Text("Abrir Configurações") }
                    }
                }
            }

            // Seção: Selecionar apps
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📱 Apps Monitorados", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Escolha quais aplicativos terão notificações coletadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onNavigateToAppList) {
                        Text("Selecionar Apps →")
                    }
                }
            }

            // Seção: Notificações pendentes
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📋 Notificações Coletadas", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Revise, remova o que não interessa e compartilhe com o Jarbas " +
                        "via Telegram usando o botão \"📤 Enviar\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onNavigateToPending) {
                        Text(" Ver Coletadas →")
                    }
                }
            }

            // Seção: Como funciona
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("💡 Como usar", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "1. Mantenha o acesso a notificações ativado\n" +
                        "2. Selecione os apps que deseja monitorar\n" +
                        "3. Notificações são coletadas automaticamente\n" +
                        "4. Em \"Notificações Coletadas\", revise e remova o que não serve\n" +
                        "5. Toque em \"📤 Enviar\" e escolha Telegram\n" +
                        "6. Envie para o Jarbas (chat @shay_hermes_bot)\n" +
                        "7. Ele registra os gastos no Kontilo e confirma",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
