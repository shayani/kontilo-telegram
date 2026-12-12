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
import com.kontilo.telegram.service.ShareMessageFormatter
import com.kontilo.telegram.service.ShareableNotification
import com.kontilo.telegram.viewmodel.DEFAULT_INSTRUCTION
import com.kontilo.telegram.viewmodel.DEFAULT_WEBHOOK_URL
import com.kontilo.telegram.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val instruction by viewModel.instruction.collectAsStateWithLifecycle()
    val webhookUrl by viewModel.webhookUrl.collectAsStateWithLifecycle()
    val secretInput by viewModel.secretInput.collectAsStateWithLifecycle()
    val isSecretConfigured by viewModel.isSecretConfigured.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()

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
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("🔗 Webhook do Hermes", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Cada notificação é enviada assinada ao webhook do Jarbas. O envio ao Telegram foi removido: o agente responde no grupo Kontilo. O segredo fica criptografado no Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    Surface(
                        color = if (isSecretConfigured) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.errorContainer,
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
                                text = if (isSecretConfigured) "🔒 Segredo configurado (Keystore)"
                                else "⚠️ Segredo não configurado",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSecretConfigured)
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (isSecretConfigured) {
                                TextButton(onClick = viewModel::clearSecret) { Text("Limpar") }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = viewModel::updateSecretInput,
                        label = {
                            Text(if (isSecretConfigured) "Alterar segredo" else "Segredo do webhook")
                        },
                        placeholder = {
                            Text(
                                if (isSecretConfigured) "•••••••• (deixe em branco para manter)"
                                else "segredo HMAC combinado com o Hermes"
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = webhookUrl,
                        onValueChange = viewModel::updateWebhookUrl,
                        label = { Text("URL do webhook") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    if (webhookUrl != DEFAULT_WEBHOOK_URL) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { viewModel.updateWebhookUrl(DEFAULT_WEBHOOK_URL) }) {
                            Text("Restaurar URL padrão")
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(onClick = viewModel::testDelivery) {
                            Text("Enviar teste")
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

            // Card: Instrução para compartilhamento manual
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "📝 Instrução para o Jarbas",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Este texto é inserido no início da mensagem ao compartilhar ou copiar. Deixe em branco se quiser enviar apenas a lista de notificações.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = instruction,
                        onValueChange = viewModel::updateInstruction,
                        label = { Text("Instrução (opcional)") },
                        placeholder = { Text("Digite a instrução para o Jarbas...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        maxLines = 6
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (instruction != DEFAULT_INSTRUCTION) {
                            TextButton(
                                onClick = { viewModel.updateInstruction(DEFAULT_INSTRUCTION) }
                            ) {
                                Text("Restaurar padrão")
                            }
                        }
                    }
                }
            }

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
                Button(onClick = viewModel::save) {
                    Text("Salvar alterações")
                }
            }

            // Card: Prévia do compartilhamento manual
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "🔍 Prévia do compartilhamento",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))

                    val previewText = remember(instruction) {
                        ShareMessageFormatter.format(
                            items = listOf(
                                ShareableNotification(
                                    appName = "Nubank",
                                    title = "Compra aprovada",
                                    text = "Compra de R$ 42,90 em Padaria Central",
                                    formattedTime = "12/12 14:30",
                                    description = "café da tarde"
                                )
                            ),
                            instruction = instruction,
                            generatedAt = "12/12/2026 14:35"
                        ).trimEnd()
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}
