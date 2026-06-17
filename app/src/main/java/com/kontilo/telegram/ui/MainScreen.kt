package com.kontilo.telegram.ui

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kontilo.telegram.BuildConfig
import com.kontilo.telegram.service.NotificationForwarder
import com.kontilo.telegram.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onNavigateToAppList: () -> Unit = {},
    onNavigateToPending: () -> Unit = {},
    viewModel: MainViewModel = viewModel()
) {
    val configState by viewModel.configState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showToken by remember { mutableStateOf(false) }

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
            TopAppBar(title = { Text("kontilo-telegram v${BuildConfig.VERSION_NAME}") })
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

            // Seção: Configuração do Telegram
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🤖 Telegram Bot", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = configState.botToken,
                        onValueChange = viewModel::updateBotToken,
                        label = { Text("Bot Token") },
                        placeholder = { Text("123456:ABC-DEF1234ghIkl") },
                        visualTransformation = if (showToken) VisualTransformation.None
                            else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            TextButton(onClick = { showToken = !showToken }) {
                                Text(if (showToken) "Ocultar" else "Mostrar")
                            }
                        }
                    )

                    OutlinedTextField(
                        value = configState.chatId,
                        onValueChange = viewModel::updateChatId,
                        label = { Text("Chat ID") },
                        placeholder = { Text("-1001234567890") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = viewModel::saveConfig,
                            enabled = configState.botToken.isNotBlank()
                                      && configState.chatId.isNotBlank()
                                      && !configState.isSaving
                        ) {
                            Text(if (configState.isSaving) "Salvando..." else "Salvar")
                        }

                        OutlinedButton(
                            onClick = viewModel::sendTestMessage,
                            enabled = configState.botToken.isNotBlank()
                                      && configState.chatId.isNotBlank()
                                      && !configState.isSendingTest
                        ) {
                            Text(if (configState.isSendingTest) "Enviando..." else "🔍 Testar")
                        }
                    }

                    configState.testResult?.let { result ->
                        Spacer(Modifier.height(4.dp))
                        Text(result, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Seção: Selecionar apps
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("📱 Apps Monitorados", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Toque em \"Selecionar Apps\" para escolher quais aplicativos " +
                        "terão notificações encaminhadas.",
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
                        "Revise as notificações coletadas, remova as " +
                        "que não interessam, e depois compartilhe com o Jarbas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onNavigateToPending) {
                        Text(" Ver Coletadas →")
                    }
                }
            }
        }
    }
}
