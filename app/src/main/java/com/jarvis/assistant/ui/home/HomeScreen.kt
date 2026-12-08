package com.jarvis.assistant.ui.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.text.style.TextOverflow
import com.jarvis.assistant.domain.Role
import com.jarvis.assistant.ui.chat.ChatViewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.jarvis.assistant.automation.AndroidAutomationService
import com.jarvis.assistant.data.BatteryInfo
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.weather.WeatherService
import com.jarvis.assistant.weather.WeatherState
import kotlin.math.roundToInt
import com.jarvis.assistant.data.batteryFlow
import com.jarvis.assistant.ui.components.*
import com.jarvis.assistant.ui.theme.Jarvis
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(settings: SettingsStore, onOpenChat: () -> Unit, onOpenVoiceSettings: () -> Unit, onOpenApps: () -> Unit, onOpenTools: () -> Unit, onOpenReminders: () -> Unit, onOpenMemory: () -> Unit, onOpenSettings: () -> Unit, onExit: () -> Unit, vm: ChatViewModel = viewModel()) {
    val ctx = LocalContext.current
    val auto = remember { AndroidAutomationService(ctx) }
    val battery by remember { ctx.batteryFlow() }.collectAsState(BatteryInfo(null, false))
    val now by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000) } }
    val weather by produceState<WeatherState>(if (settings.weatherSet) WeatherState.Loading else WeatherState.NotSet, settings.weatherLat + settings.weatherLon) {
        if (!settings.weatherSet) { value = WeatherState.NotSet; return@produceState }
        val svc = WeatherService(settings)
        while (true) { value = svc.current(); delay(30 * 60_000L) }
    }
    var lang by remember { mutableStateOf(settings.language) }
    val voice by vm.voice.collectAsState()
    val partial by vm.partial.collectAsState()
    val note by vm.note.collectAsState()
    val messages by vm.messages.collectAsState()
    val memCount by remember { AppDatabase.get(ctx).memories().count() }.collectAsState(0)
    val memStatus = if (!settings.memoryEnabled) "Paused" else if (memCount == 0) "Ready" else "$memCount saved"
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.onMicTapped() else vm.permissionDenied()
    }
    val onMic: () -> Unit = {
        val idle = voice == VoiceState.Idle || voice == VoiceState.Error
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (idle && !granted) micLauncher.launch(Manifest.permission.RECORD_AUDIO) else vm.onMicTapped()
    }
    val lastReply = messages.lastOrNull { it.role == Role.ASSISTANT && !it.isError }?.text.orEmpty().replace('\n', ' ')
    val subtitle = when (voice) {
        VoiceState.Listening -> partial.ifBlank { "I'm listening, ${settings.userName}..." }
        VoiceState.Processing -> "Thinking..."
        VoiceState.Speaking -> lastReply.ifBlank { "..." }
        VoiceState.Error -> note ?: "Something went wrong."
        VoiceState.Idle -> "How can I help you today?"
    }

    fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()
    fun run(ok: Boolean, name: String) { if (!ok) toast("Boss, no app on this device can open $name.") }

    Column(
        Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Header(onOpenSettings)
        Spacer(Modifier.height(6.dp))

        // dashboard: globe centered, panels overlaid on the sides
        Box(Modifier.weight(1f).fillMaxWidth()) {
            HoloGlobe(Modifier.fillMaxSize())
            Column(Modifier.align(Alignment.TopStart).fillMaxWidth(0.31f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OverviewPanel(now, weather)
            }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(0.27f)) { MemoryPanel(memStatus, onOpenMemory) }
            Column(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.34f)) {
                QuickActions(
                    listOf(
                        Triple("YouTube", Icons.Filled.PlayArrow, Color(0xFFFF2B3A)) to { run(auto.openYouTube(), "YouTube") },
                        Triple("Play Store", Icons.Filled.Shop, Jarvis.Cyan) to { run(auto.openPlayStore(), "Play Store") },
                        Triple("Call", Icons.Filled.Call, Jarvis.Blue) to { run(auto.openDialer(), "the dialer") },
                        Triple("Messages", Icons.Filled.Message, Jarvis.Blue) to { run(auto.openMessages(), "Messages") },
                        Triple("Settings", Icons.Filled.Settings, Jarvis.Blue) to { run(auto.openSettings(), "Settings") },
                        Triple("Camera", Icons.Filled.CameraAlt, Jarvis.Blue) to { run(auto.openCamera(), "the camera") }
                    )
                )
            }
            Column(Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.27f)) { BatteryPanel(battery) }
        }

        Greeting(onOpenChat, "Hello ${settings.userName}!", subtitle)
        Waveform(voice, Modifier.fillMaxWidth().height(46.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LanguagePanel(lang, { lang = it; settings.language = it }, Modifier.weight(1f))
            MicButton(voice, onClick = onMic)
            VoiceModePanel(voice, onOpenVoiceSettings, Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        BottomNav(
            onTools = onOpenTools,
            onReminders = onOpenReminders,
            onApps = onOpenApps,
            onExit = onExit
        )
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HudPanel(Modifier.weight(0.8f)) {
            Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SYSTEM STATUS", fontSize = 9.sp, color = Jarvis.Text)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).background(Jarvis.Green, CircleShape))
                    Spacer(Modifier.width(5.dp))
                    Text("ONLINE", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jarvis.Green)
                }
            }
        }
        Column(Modifier.weight(1.6f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("J.A.R.V.I.S.", fontSize = 28.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = Jarvis.Text, letterSpacing = 2.sp)
            Text("Just A Rather Very Intelligent System", fontSize = 9.sp, fontStyle = FontStyle.Italic, color = Jarvis.Text, textAlign = TextAlign.Center)
        }
        HudPanel(Modifier.weight(0.8f).clickable(onClick = onSettings)) {
            Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("MODE", fontSize = 9.sp, color = Jarvis.Text)
                Text("AI ASSISTANT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Jarvis.Cyan)
            }
        }
    }
}

@Composable
private fun OverviewPanel(now: LocalDateTime, weather: WeatherState) {
    HudPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("TODAY'S OVERVIEW", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CalendarMonth, null, tint = Jarvis.Cyan, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(5.dp))
                Column {
                    Text(now.format(DateTimeFormatter.ofPattern("MMM d, yyyy")), fontSize = 11.sp, color = Jarvis.Text)
                    Text(now.format(DateTimeFormatter.ofPattern("h:mm a")), fontSize = 11.sp, color = Jarvis.Text)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WbCloudy, null, tint = Jarvis.Blue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(5.dp))
                val dim = Jarvis.Text.copy(alpha = 0.6f)
                when (weather) {
                    is WeatherState.Ready -> Column {
                        Text("${weather.tempC.roundToInt()}°C", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                        Text(weather.desc, fontSize = 10.sp, color = Jarvis.Text, maxLines = 1)
                    }
                    WeatherState.Loading -> Text("Loading weather...", fontSize = 10.sp, color = dim)
                    WeatherState.NotSet -> Text("Set city: Tools > Weather", fontSize = 10.sp, color = dim)
                    is WeatherState.Failed -> Text("Weather unavailable", fontSize = 10.sp, color = dim)
                }
            }
        }
    }
}

@Composable
private fun MemoryPanel(status: String, onClick: () -> Unit) {
    HudPanel(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("MEMORY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
            Icon(Icons.Filled.Psychology, null, tint = Jarvis.Cyan, modifier = Modifier.size(38.dp))
            Text(status, fontSize = 10.sp, color = Jarvis.Text.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun QuickActions(items: List<Pair<Triple<String, ImageVector, Color>, () -> Unit>>) {
    HudPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("QUICK ACTIONS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text, modifier = Modifier.padding(start = 2.dp))
            items.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { (meta, action) ->
                        val (label, icon, tint) = meta
                        Column(
                            Modifier.weight(1f).clickable(onClick = action).padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, label, tint = tint, modifier = Modifier.size(24.dp))
                            Text(label, fontSize = 9.sp, color = Jarvis.Text, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryPanel(b: BatteryInfo) {
    HudPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("BATTERY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
            Icon(if (b.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull, null, tint = Jarvis.Green, modifier = Modifier.size(34.dp))
            Text(b.percent?.let { "$it%" } ?: "--", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
            Text(if (b.charging) "Charging" else "On battery", fontSize = 10.sp, color = Jarvis.Text.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun Greeting(onClick: () -> Unit, title: String, subtitle: String) {
    HudPanel(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).clickable(onClick = onClick), cut = 18.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
            Text(subtitle, fontSize = 16.sp, fontStyle = FontStyle.Italic, color = Jarvis.Cyan, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
        }
    }
}

@Composable
private fun LanguagePanel(selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    HudPanel(modifier.padding(end = 6.dp)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Language, null, tint = Jarvis.Cyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Language", fontSize = 11.sp, color = Jarvis.Text)
            }
            listOf("English", "தமிழ்").forEach { l ->
                Row(Modifier.fillMaxWidth().clickable { onSelect(l) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(if (l == selected) Jarvis.Cyan else Color(0xFF1B3050), CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text(l, fontSize = 13.sp, color = Jarvis.Text)
                }
            }
        }
    }
}

@Composable
private fun VoiceModePanel(state: VoiceState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    HudPanel(modifier.padding(start = 6.dp).clickable(onClick = onClick)) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("VOICE MODE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
            Waveform(state, Modifier.fillMaxWidth().height(30.dp))
            Text(state.label, fontSize = 12.sp, fontStyle = FontStyle.Italic, color = state.color)
        }
    }
}

@Composable
private fun BottomNav(onTools: () -> Unit, onReminders: () -> Unit, onApps: () -> Unit, onExit: () -> Unit) {
    data class Tab(val label: String, val icon: ImageVector, val onClick: () -> Unit, val active: Boolean = false)
    val tabs = listOf(
        Tab("Home", Icons.Filled.Home, {}, true),
        Tab("Tools", Icons.Filled.Build, onTools),
        Tab("Reminders", Icons.Filled.Notifications, onReminders),
        Tab("Apps", Icons.Filled.Apps, onApps),
        Tab("Exit", Icons.Filled.PowerSettingsNew, onExit)
    )
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        tabs.forEach { t ->
            HudPanel(Modifier.weight(1f).clickable(onClick = t.onClick), accent = if (t.active) Jarvis.Red else Jarvis.Cyan, cut = 12.dp) {
                Column(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(t.icon, t.label, tint = if (t.active) Jarvis.Red else Jarvis.Cyan, modifier = Modifier.size(26.dp))
                    Text(t.label, fontSize = 10.sp, color = Jarvis.Text, maxLines = 1)
                }
            }
        }
    }
}
