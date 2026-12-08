package com.jarvis.assistant.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis

@Composable
fun ToolColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
fun ToolChip(label: String, selected: Boolean, onClick: () -> Unit) {
    HudPanel(Modifier.clickable(onClick = onClick), accent = if (selected) Jarvis.Red else Jarvis.Cyan, cut = 8.dp) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 13.sp, color = Jarvis.Text, maxLines = 1)
    }
}

fun copyText(ctx: Context, text: String) {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("J.A.R.V.I.S.", text))
    Toast.makeText(ctx, "Copied.", Toast.LENGTH_SHORT).show()
}
