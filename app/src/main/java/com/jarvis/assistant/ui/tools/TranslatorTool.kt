package com.jarvis.assistant.ui.tools

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ai.GroqAIService
import com.jarvis.assistant.ai.GroqException
import com.jarvis.assistant.ai.friendly
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.settings.Field
import com.jarvis.assistant.ui.theme.Jarvis
import com.jarvis.assistant.voice.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val languages = listOf("English", "Tamil", "Hindi", "Telugu", "Malayalam", "Kannada", "French", "Spanish", "German", "Japanese", "Arabic")

@Composable
fun TranslatorTool() {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    val ai = remember { GroqAIService(settings) }
    val player = remember { SpeechPlayer(ctx, FishAudioService(settings), settings) }
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(if (settings.language == "தமிழ்") "Tamil" else "English") }
    var output by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var speakJob by remember { mutableStateOf<Job?>(null) }

    ToolColumn {
        Field("Text to translate", input, { input = it }, "Type or paste text (any language)", singleLine = false)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            languages.forEach { l -> ToolChip(l, l == target) { target = l } }
        }
        Btn("Translate to $target", Modifier.fillMaxWidth(), !busy && input.isNotBlank()) {
            scope.launch {
                busy = true; status = "Translating..."; output = ""
                try {
                    output = ai.complete(
                        "You are a translation engine. Translate the user's text into $target. Preserve meaning, tone and formatting. Output only the translation, with no notes or quotes.",
                        input
                    )
                    status = ""
                } catch (e: CancellationException) { throw e }
                catch (e: GroqException) { status = e.friendly(settings.userName) }
                catch (e: Exception) { status = "${settings.userName}, the translation failed unexpectedly." }
                finally { busy = false }
            }
        }
        if (output.isNotBlank()) {
            HudPanel(Modifier.fillMaxWidth(), accent = Jarvis.Red) { SelectionContainer { Text(output, Modifier.padding(14.dp), fontSize = 17.sp, color = Jarvis.Text) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Copy", Modifier.weight(1f), true) { copyText(ctx, output) }
                Btn("Speak", Modifier.weight(1f), true) {
                    speakJob?.cancel()
                    speakJob = scope.launch {
                        try { player.speak(output) }
                        catch (e: CancellationException) { throw e }
                        catch (e: VoiceException) { status = e.friendly(settings.userName) }
                        catch (e: Exception) { status = "${settings.userName}, I couldn't speak that." }
                    }
                }
                Btn("Stop", Modifier.weight(1f), true, Jarvis.Red) { speakJob?.cancel() }
            }
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
    }
}
