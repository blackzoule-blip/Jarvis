package com.jarvis.assistant.ui.tools

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.theme.Jarvis

/** Uses Google's Code Scanner (Play services), which provides its own camera UI and needs no camera permission here. */
@Composable
fun QrTool() {
    val ctx = LocalContext.current
    var result by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    val isUrl = result.startsWith("http://") || result.startsWith("https://")
    ToolColumn {
        Btn("Scan QR code or barcode", Modifier.fillMaxWidth(), true) {
            status = "Opening scanner..."
            GmsBarcodeScanning.getClient(ctx).startScan()
                .addOnSuccessListener { b -> result = b.rawValue.orEmpty(); status = if (result.isBlank()) "The code had no readable text." else "" }
                .addOnCanceledListener { status = "Scan cancelled." }
                .addOnFailureListener { status = "Boss, the scanner isn't available on this phone (it needs Google Play services). ${it.message.orEmpty()}" }
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
        if (result.isNotBlank()) {
            HudPanel(Modifier.fillMaxWidth(), accent = Jarvis.Red) { SelectionContainer { Text(result, Modifier.padding(14.dp), fontSize = 16.sp, color = Jarvis.Text) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Copy", Modifier.weight(1f), true) { copyText(ctx, result) }
                if (isUrl) Btn("Open link", Modifier.weight(1f), true) {
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { status = "No app can open that link." }
                }
            }
            if (isUrl) Text("Only open links you trust.", fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.6f))
        }
    }
}
