package com.jarvis.assistant.ui.apps

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.jarvis.assistant.automation.AndroidAutomationService
import com.jarvis.assistant.automation.AppInfo
import com.jarvis.assistant.automation.AppRepository
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis

@Composable
fun AppsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { AppRepository(ctx) }
    val auto = remember { AndroidAutomationService(ctx) }
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { apps = repo.list(); loading = false }
    val shown = remember(apps, q) { if (q.isBlank()) apps else apps.filter { it.label.contains(q.trim(), ignoreCase = true) } }

    fun open(ok: Boolean, what: String) { if (!ok) Toast.makeText(ctx, "Boss, I couldn't open $what.", Toast.LENGTH_SHORT).show() }

    Column(Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().imePadding().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onBack).padding(8.dp).size(26.dp))
            Text("Applications", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Wi-Fi" to "wifi", "Bluetooth" to "bluetooth", "Display" to "display", "Sound" to "sound").forEach { (label, page) ->
                HudPanel(Modifier.weight(1f).clickable { open(auto.openSettingsPage(page), "$label settings") }, cut = 8.dp) {
                    Text(label, Modifier.fillMaxWidth().padding(vertical = 9.dp), textAlign = TextAlign.Center, fontSize = 12.sp, color = Jarvis.Text, maxLines = 1)
                }
            }
        }
        HudPanel(Modifier.fillMaxWidth()) {
            BasicTextField(
                q, { q = it }, singleLine = true,
                textStyle = TextStyle(color = Jarvis.Text, fontSize = 15.sp), cursorBrush = SolidColor(Jarvis.Cyan),
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                decorationBox = { inner ->
                    if (q.isEmpty()) Text("Search installed apps", fontSize = 15.sp, color = Jarvis.Text.copy(alpha = 0.45f))
                    inner()
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        when {
            loading -> Text("Scanning installed apps...", color = Jarvis.Cyan, fontSize = 14.sp)
            shown.isEmpty() -> Text(if (apps.isEmpty()) "No launchable apps were found." else "No app matches \"$q\".", color = Jarvis.Text, fontSize = 14.sp)
            else -> LazyVerticalGrid(GridCells.Adaptive(76.dp), Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.pkg }) { app ->
                    val icon = remember(app.pkg) { runCatching { ctx.packageManager.getApplicationIcon(app.pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
                    Column(
                        Modifier.clickable { open(auto.launchPackage(app.pkg), app.label) }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (icon != null) Image(icon, app.label, Modifier.size(48.dp))
                        Text(app.label, fontSize = 11.sp, color = Jarvis.Text, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
