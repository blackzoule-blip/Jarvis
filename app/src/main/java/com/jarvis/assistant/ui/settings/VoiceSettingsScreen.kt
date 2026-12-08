package com.jarvis.assistant.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis
import com.jarvis.assistant.voice.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun VoiceSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    val fish = remember { FishAudioService(settings) }
    val player = remember { SpeechPlayer(ctx, fish, settings) }
    val scope = rememberCoroutineScope()

    var key by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(settings.fishApiKey.isNotBlank()) }
    var voiceId by remember { mutableStateOf(settings.fishVoiceId) }
    var model by remember { mutableStateOf(settings.fishModel) }
    var baseUrl by remember { mutableStateOf(settings.fishBaseUrl.takeIf { it != FishAudioService.BASE }.orEmpty()) }
    var speed by remember { mutableFloatStateOf(settings.speechSpeed) }
    var volume by remember { mutableFloatStateOf(settings.speechVolume) }
    var autoPlay by remember { mutableStateOf(settings.autoPlay) }
    var language by remember { mutableStateOf(settings.language) }
    var query by remember { mutableStateOf("") }
    var langFilter by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<VoiceInfo>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var speakJob by remember { mutableStateOf<Job?>(null) }

    fun save() {
        if (key.isNotBlank()) { settings.fishApiKey = key; key = ""; hasKey = true }
        settings.fishVoiceId = voiceId
        settings.fishModel = model
        settings.fishBaseUrl = baseUrl
        settings.speechSpeed = speed
        settings.speechVolume = volume
        settings.autoPlay = autoPlay
        settings.language = language
    }

    fun guarded(block: suspend () -> Unit): Job = scope.launch {
        try { block() }
        catch (e: CancellationException) { status = "Stopped."; throw e }
        catch (e: VoiceException) { status = e.friendly(settings.userName) }
        catch (e: Exception) { status = "${settings.userName}, an unexpected error occurred: ${e.message}" }
    }

    fun speakTest(text: String, id: String? = null) {
        save(); speakJob?.cancel()
        speakJob = guarded { status = "Generating voice..."; player.speak(text, id) { status = "Speaking..." }; status = "Done." }
    }

    Column(Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().imePadding().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onBack).padding(8.dp).size(26.dp))
            Text("Voice settings", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("The voice ID must be a Fish Audio voice model ID. An ElevenLabs ID or URL won't work. Leave it blank to use Fish's default voice.",
                fontSize = 12.sp, fontStyle = FontStyle.Italic, color = Jarvis.Cyan)

            Field("Fish Audio API key", key, { key = it }, if (hasKey) "Key saved (hidden). Type to replace." else "Paste key here", password = true)
            Field("Voice ID (optional)", voiceId, { voiceId = it }, "Pick one from the search below")
            Field("Model", model, { model = it }, "s3-pro")
            Field("Proxy base URL (optional, HTTPS)", baseUrl, { baseUrl = it }, "Leave blank to call Fish Audio directly")

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Speed ${"%.2f".format(speed)}x", Modifier.width(110.dp), fontSize = 13.sp, color = Jarvis.Text)
                Slider(speed, { speed = it }, valueRange = 0.5f..2f, colors = SliderDefaults.colors(thumbColor = Jarvis.Cyan, activeTrackColor = Jarvis.Cyan))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Volume ${(volume * 100).toInt()}%", Modifier.width(110.dp), fontSize = 13.sp, color = Jarvis.Text)
                Slider(volume, { volume = it }, valueRange = 0f..1f, colors = SliderDefaults.colors(thumbColor = Jarvis.Cyan, activeTrackColor = Jarvis.Cyan))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Speak replies automatically", Modifier.weight(1f), fontSize = 14.sp, color = Jarvis.Text)
                Switch(autoPlay, { autoPlay = it }, colors = SwitchDefaults.colors(checkedThumbColor = Jarvis.Cyan, checkedTrackColor = Jarvis.Blue))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Language", fontSize = 14.sp, color = Jarvis.Text)
                listOf("English", "தமிழ்").forEach { l -> Chip(l, language == l) { language = l } }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Save", Modifier.weight(1f), !working) { save(); status = "Saved, ${settings.userName}." }
                Btn("Stop", Modifier.weight(1f), speakJob?.isActive == true, Jarvis.Red) { speakJob?.cancel() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Test English", Modifier.weight(1f), !working) { speakTest("Hello ${settings.userName}. J.A.R.V.I.S. is online and at your service.") }
                Btn("Test தமிழ்", Modifier.weight(1f), !working) { speakTest("வணக்கம் ${settings.userName}. நான் ஜார்விஸ், உங்கள் சேவையில் தயாராக இருக்கிறேன்.") }
            }

            Text("Find a voice in the Fish Audio library", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
            Field("Search by name (optional)", query, { query = it }, "e.g. calm, narrator, british")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to "Any", "en" to "English", "ta" to "Tamil").forEach { (code, label) -> Chip(label, langFilter == code) { langFilter = code } }
            }
            Btn("Search voices", Modifier.fillMaxWidth(), !working) {
                save()
                guarded {
                    working = true
                    try {
                        results = fish.searchVoices(query, langFilter.ifBlank { null })
                        status = if (results.isEmpty()) "No voices found. Try another name or language." else "${results.size} voices found. Tap a name to select, or the play icon to preview."
                    } finally { working = false }
                }
            }
            results.forEach { v ->
                HudPanel(Modifier.fillMaxWidth(), accent = if (v.id == voiceId) Jarvis.Red else Jarvis.Cyan) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { voiceId = v.id; status = "Selected ${v.title}. Tap Save to keep it." }) {
                            Text(v.title, fontSize = 14.sp, color = Jarvis.Text, maxLines = 1)
                            Text(v.id, fontSize = 10.sp, color = Jarvis.Text.copy(alpha = 0.5f), maxLines = 1)
                        }
                        Icon(Icons.Filled.PlayArrow, "Preview", tint = Jarvis.Cyan,
                            modifier = Modifier.clickable { speakTest("Hello ${settings.userName}. This is how I would sound.", v.id) }.padding(6.dp).size(28.dp))
                    }
                }
            }
            if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    HudPanel(Modifier.clickable(onClick = onClick), accent = if (selected) Jarvis.Red else Jarvis.Cyan, cut = 8.dp) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 7.dp), fontSize = 13.sp, color = Jarvis.Text)
    }
}
