package com.kontilo.telegram.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kontilo.telegram.viewmodel.DEFAULT_CHAT_ID
import com.kontilo.telegram.viewmodel.DEFAULT_FORUM_CHAT_ID
import com.kontilo.telegram.viewmodel.DEFAULT_INSTRUCTION
import com.kontilo.telegram.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val instruction by viewModel.instruction.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val tokenInput by viewModel.tokenInput.collectAsStateWithLifecycle()
    val isTokenConfigured by viewModel.isTokenConfigured.collectAsStateWithLifecycle()
    val telegramChatId by viewModel.telegramChatId.collectAsStateWithLifecycle()
    val forumModeEnabled by viewModel.forumModeEnabled.collectAsStateWithLifecycle()
    val forumChatId by viewModel.forumChatId.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurações") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Voltar") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: Instrução para o Jarbas (Compartilhamento manual)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "📝 Instrução para o Jarbas",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Este texto será inserido no início de toda mensagem compartilhada manualmente com o Jarbas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = instruction,
                        onValueChange = viewModel::updateInstruction,
                        label = { Text("Instrução") },
                        placeholder = { Text("Digite a instrução para o Jarbas...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        maxLines = 8
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { viewModel.updateInstruction(DEFAULT_INSTRUCTION) }
                        ) {
                            Text("Restaurar padrão")
                        }
                    }
                }
            }

            // Card 2: Envio automático ao Telegram
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🤖 Telegram automático", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "As notificações novas salvas localmente serão enviadas automaticamente ao grupo Telegram via WorkManager em segundo plano. O token fica criptografado com uma chave no Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    // Status do Token
                    Surface(
                        color = if (isTokenConfigured) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isTokenConfigured) "🔒 Token configurado (Keystore)" else "⚠️ Token não configurado",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isTokenConfigured) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (isTokenConfigured) {
                                TextButton(onClick = viewModel::clearToken) {
                                    Text("Limpar")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = viewModel::updateTokenInput,
                        label = { Text(if (isTokenConfigured) "Alterar token do bot" else "Token do bot Telegram") },
                        placeholder = {
                            Text(if (isTokenConfigured) "•••••••• (deixe em branco para manter)" else "123456789:ABCdef...")
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = telegramChatId,
                        onValueChange = viewModel::updateTelegramChatId,
                        label = { Text("Chat ID do grupo Telegram") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (telegramChatId != DEFAULT_CHAT_ID) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = { viewModel.updateTelegramChatId(DEFAULT_CHAT_ID) }
                        ) {
                            Text("Restaurar Chat ID padrão ($DEFAULT_CHAT_ID)")
                        }
                    }
                }
            }

            // Card: Modo tópico Jarbas
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🧵 Modo tópico Jarbas", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Cada notificação cria um tópico novo na conversa privada com o agente Jarbas e a mensagem é entregue dentro dele. Neste modo use o token do bot que é dono da DM (shay_hermes_bot).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enviar por tópicos")
                        Switch(
                            checked = forumModeEnabled,
                            onCheckedChange = viewModel::updateForumModeEnabled
                        )
                    }

                    if (forumModeEnabled) {
                        OutlinedTextField(
                            value = forumChatId,
                            onValueChange = viewModel::updateForumChatId,
                            label = { Text("Chat ID da DM do Jarbas") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (forumChatId != DEFAULT_FORUM_CHAT_ID) {
                            Spacer(Modifier.height(4.dp))
                            TextButton(
                                onClick = { viewModel.updateForumChatId(DEFAULT_FORUM_CHAT_ID) }
                            ) {
                                Text("Restaurar Chat ID padrão ($DEFAULT_FORUM_CHAT_ID)")
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(onClick = { viewModel.testDelivery(forumMode = true) }) {
                                Text("Testar ciclo do tópico")
                            }
                        }

                        testResult?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Save Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (saved) {
                    Text(
                        "✅ Configurações salvas!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Button(
                    onClick = viewModel::save,
                    enabled = instruction.isNotBlank()
                ) {
                    Text("Salvar alterações")
                }
            }

            // Card 3: Prévia da instrução
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "🔍 Prévia do compartilhamento manual",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                instruction.take(200) + if (instruction.length > 200) "..." else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Text(
                                "📋 Notificações pendentes — 17/06 14:30\nTotal: 2\n\n📬 *App*\n**Título**\nTexto da notificação",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
