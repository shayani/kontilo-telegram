package com.kontilo.telegram.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kontilo.telegram.viewmodel.PendingNotificationsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingNotificationsScreen(
    onBack: () -> Unit,
    viewModel: PendingNotificationsViewModel = viewModel()
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val isEmpty by viewModel.isEmpty.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notificações Pendentes") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Voltar") }
                }
            )
        }
    ) { padding ->
        if (isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Nenhuma notificação",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "As notificações dos apps monitorados\naparecerão aqui.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                // Action buttons row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Share button
                    Button(
                        onClick = {
                            val intent = viewModel.createShareIntent()
                            context.startActivity(
                                Intent.createChooser(intent, "Enviar notificações")
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("📤 Enviar (${items.size})")
                    }

                    // Clear button
                    OutlinedButton(
                        onClick = { viewModel.clearAll() },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("🗑️ Limpar")
                    }
                }

                // Separator
                HorizontalDivider()

                // Notification list
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        NotificationCard(
                            appName = item.appName,
                            title = item.title,
                            text = item.text,
                            time = item.formattedTime,
                            description = item.description,
                            onRemove = { viewModel.remove(item.id) },
                            onSaveDescription = { desc -> viewModel.updateDescription(item.id, desc) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    appName: String,
    title: String,
    text: String,
    time: String,
    description: String? = null,
    onRemove: () -> Unit,
    onSaveDescription: (String?) -> Unit
) {
    var editingDesc by remember { mutableStateOf(false) }
    var descText by remember(description) { mutableStateOf(description ?: "") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(editingDesc) {
        if (editingDesc) focusRequester.requestFocus()
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "📬 $appName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // ── Description section ──
            if (editingDesc) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = descText,
                    onValueChange = { descText = it },
                    label = { Text("Descrição do gasto") },
                    placeholder = { Text("Ex: almoço no shopping") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .focusRequester(focusRequester),
                    maxLines = 3,
                    textStyle = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        descText = description ?: ""
                        editingDesc = false
                    }) {
                        Text("Cancelar")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val finalText = descText.trim().ifBlank { null }
                        onSaveDescription(finalText)
                        editingDesc = false
                    }) {
                        Text("Salvar")
                    }
                }
            } else {
                if (description.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = { editingDesc = true },
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("📝 Adicionar descrição", style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "📝 ${description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    descText = description ?: ""
                                    editingDesc = true
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Text("✏️", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // ── Remove button ──
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Remover", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
