package com.kontilo.telegram.ui.component

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PreviewNotification() {
    Text(
        "Estas notificações de gasto precisam ser processadas " +
        "usando as skills do Kontilo. Obrigado!"
    )
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
}
