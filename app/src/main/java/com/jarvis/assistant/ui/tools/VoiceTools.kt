package com.jarvis.assistant.ui.tools

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.settings.Field
import com.jarvis.assistant.ui.theme.Jarvis
import com.jarvis.assistant.voice.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun TtsTool() {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    val player = remember { SpeechPlayer(ctx, FishAudioService(settings), settings) }
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    ToolColumn {
        Field("Text to speak", text, { text = it }, "Type something in English or தமிழ்", singleLine = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Speak", Modifier.weight(1f), text.isNotBlank()) {
                job?.cancel()
                job = scope.launch {
                    try { status = "Generating voice..."; player.speak(text) { status = "Speaking..." }; status = "Done." }
                    catch (e: CancellationException) { status = "Stopped."; throw e }
                    catch (e: VoiceException) { status = e.friendly(settings.userName) }
                    catch (e: Exception) { status = "${settings.userName}, I couldn't speak that." }
                }
            }
            Btn("Stop", Modifier.weight(1f), true, Jarvis.Red) { job?.cancel() }
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
        Text("Uses your Fish Audio voice from Voice settings.", fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.6f))
    }
}

@Composable
fun SttTool() {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    val stt = remember { SpeechRecognitionService(ctx) }
    val scope = rememberCoroutineScope()
    var lang by remember { mutableStateOf(settings.language) }
    var text by remember { mutableStateOf("") }
    var partial by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }

    fun start() {
        if (!stt.isAvailable()) { status = SttException(SttError.Unavailable).friendly(settings.userName); return }
        listening = true; partial = ""; status = "Listening..."
        job = scope.launch {
            try {
                stt.listen(settings.recognitionTagFor(lang)).collect { ev ->
                    when (ev) {
                        is SttEvent.Partial -> partial = ev.text
                        is SttEvent.Final -> { text = (text + " " + ev.text).trim(); partial = "" }
                    }
                }
                status = ""
            } catch (e: CancellationException) { throw e }
            catch (e: SttException) { status = e.friendly(settings.userName) }
            catch (e: Exception) { status = SttException(SttError.Unknown).friendly(settings.userName) }
            finally { listening = false; partial = ""; if (status == "Listening...") status = "" }
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) start() else status = SttException(SttError.Permission).friendly(settings.userName)
    }

    ToolColumn {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("English", "தமிழ்").forEach { l -> ToolChip(l, lang == l) { if (!listening) lang = l } }
        }
        Btn(if (listening) "Stop listening" else "Start listening", Modifier.fillMaxWidth(), true, if (listening) Jarvis.Red else Jarvis.Cyan) {
            if (listening) job?.cancel()
            else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
            else launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (partial.isNotBlank()) Text(partial, fontSize = 15.sp, color = Jarvis.Cyan)
        Field("Transcript (editable)", text, { text = it }, "Your speech appears here", singleLine = false)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Copy", Modifier.weight(1f), text.isNotBlank()) { copyText(ctx, text) }
            Btn("Clear", Modifier.weight(1f), text.isNotBlank(), Jarvis.Red) { text = "" }
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
    }
}
