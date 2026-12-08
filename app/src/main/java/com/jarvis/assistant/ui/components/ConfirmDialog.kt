package com.jarvis.assistant.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.theme.Jarvis

@Composable
fun ConfirmDialog(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        HudPanel(Modifier.fillMaxWidth(), accent = Jarvis.Red) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                Text(message, fontSize = 14.sp, color = Jarvis.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Cancel", Modifier.weight(1f), true) { onDismiss() }
                    Btn(confirmLabel, Modifier.weight(1f), true, Jarvis.Red) { onConfirm() }
                }
            }
        }
    }
}
