package com.jarvis.assistant.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis

enum class Tool(val label: String, val icon: ImageVector) {
    Chat("AI Chat", Icons.Filled.Chat),
    Calculator("Calculator", Icons.Filled.Calculate),
    Translator("Translator", Icons.Filled.Translate),
    Search("Web Search", Icons.Filled.Search),
    Weather("Weather", Icons.Filled.WbSunny),
    Notes("Notes", Icons.Filled.StickyNote2),
    Reminders("Reminders", Icons.Filled.Alarm),
    Timer("Timer", Icons.Filled.Timer),
    Stopwatch("Stopwatch", Icons.Filled.AvTimer),
    Units("Unit Converter", Icons.Filled.SwapHoriz),
    Tts("Text to Speech", Icons.Filled.VolumeUp),
    Stt("Speech to Text", Icons.Filled.Mic),
    Qr("QR Scanner", Icons.Filled.QrCodeScanner)
}

@Composable
fun ToolsScreen(onBack: () -> Unit, onOpenChat: () -> Unit, onOpenReminders: () -> Unit) {
    var tool by rememberSaveable { mutableStateOf<Tool?>(null) }
    BackHandler(tool != null) { tool = null }
    Column(Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().imePadding().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Jarvis.Cyan,
                modifier = Modifier.clickable { if (tool != null) tool = null else onBack() }.padding(8.dp).size(26.dp))
            Text(tool?.label ?: "Tools", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
        }
        Spacer(Modifier.height(8.dp))
        when (tool) {
            null -> LazyVerticalGrid(
                columns = GridCells.Fixed(3), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(Tool.values().toList()) { t ->
                    HudPanel(Modifier.aspectRatio(1f).clickable {
                        when (t) { Tool.Chat -> onOpenChat(); Tool.Reminders -> onOpenReminders(); else -> tool = t }
                    }) {
                        Column(Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(t.icon, t.label, tint = Jarvis.Cyan, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(t.label, fontSize = 12.sp, color = Jarvis.Text, textAlign = TextAlign.Center, maxLines = 2)
                        }
                    }
                }
            }
            Tool.Calculator -> CalculatorTool()
            Tool.Translator -> TranslatorTool()
            Tool.Search -> WebSearchTool()
            Tool.Weather -> WeatherTool()
            Tool.Notes -> NotesTool()
            Tool.Timer -> TimerTool()
            Tool.Stopwatch -> StopwatchTool()
            Tool.Units -> UnitConverterTool()
            Tool.Tts -> TtsTool()
            Tool.Stt -> SttTool()
            Tool.Qr -> QrTool()
            else -> {}
        }
    }
}
