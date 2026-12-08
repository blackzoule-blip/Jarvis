package com.jarvis.assistant.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.domain.ChatMessage
import com.jarvis.assistant.domain.Role
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.components.VoiceState
import com.jarvis.assistant.ui.theme.Jarvis

@Composable
fun ChatScreen(onBack: () -> Unit, onOpenConfig: () -> Unit, onOpenVoice: () -> Unit, vm: ChatViewModel = viewModel()) {
    val messages by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()
    val voice by vm.voice.collectAsState()
    val stoppable = busy || voice == VoiceState.Speaking
    val settings = SettingsStore.get(LocalContext.current)
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
    }

    fun submit() { if (input.isNotBlank()) { vm.send(input); input = "" } }

    Column(Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().imePadding().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onBack).padding(8.dp).size(26.dp))
            Column(Modifier.weight(1f)) {
                Text("J.A.R.V.I.S.", fontSize = 20.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = Jarvis.Text)
                Text("AI conversation", fontSize = 10.sp, color = Jarvis.Cyan)
            }
            Icon(Icons.Filled.DeleteSweep, "Clear conversation", tint = Jarvis.Cyan, modifier = Modifier.clickable { vm.clear() }.padding(8.dp).size(26.dp))
            Icon(Icons.Filled.RecordVoiceOver, "Voice settings", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onOpenVoice).padding(8.dp).size(26.dp))
            Icon(Icons.Filled.Settings, "API configuration", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onOpenConfig).padding(8.dp).size(26.dp))
        }
        Spacer(Modifier.height(6.dp))

        if (!settings.isConfigured) {
            HudPanel(Modifier.fillMaxWidth().clickable(onClick = onOpenConfig), accent = Jarvis.Red) {
                Text("API key or model missing. Tap to configure.", Modifier.padding(10.dp), fontSize = 13.sp, color = Jarvis.Text)
            }
            Spacer(Modifier.height(6.dp))
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Hello ${settings.userName}.", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                    Text("Type a message below.", fontSize = 14.sp, fontStyle = FontStyle.Italic, color = Jarvis.Cyan)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(messages, key = { it.id }) { Bubble(it) }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HudPanel(Modifier.weight(1f)) {
                BasicTextField(
                    value = input, onValueChange = { input = it },
                    textStyle = TextStyle(color = Jarvis.Text, fontSize = 15.sp),
                    cursorBrush = SolidColor(Jarvis.Cyan),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                    decorationBox = { inner ->
                        if (input.isEmpty()) Text("Message J.A.R.V.I.S. (English / தமிழ்)", fontSize = 15.sp, color = Jarvis.Text.copy(alpha = 0.45f))
                        inner()
                    }
                )
            }
            Box(
                Modifier.size(48.dp).background(if (stoppable) Jarvis.Red else Jarvis.Blue, CircleShape)
                    .clickable { if (busy) vm.stop() else if (voice == VoiceState.Speaking) vm.stopSpeaking() else submit() },
                contentAlignment = Alignment.Center
            ) {
                Icon(if (stoppable) Icons.Filled.Stop else Icons.AutoMirrored.Filled.Send, if (stoppable) "Stop" else "Send", tint = Jarvis.Text)
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    val user = m.role == Role.USER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (user) Arrangement.End else Arrangement.Start) {
        HudPanel(
            Modifier.widthIn(max = 310.dp),
            accent = when { m.isError -> Jarvis.Red; user -> Jarvis.Blue; else -> Jarvis.Cyan }
        ) {
            SelectionContainer {
                if (m.text.isBlank()) Text("Thinking...", Modifier.padding(10.dp), fontSize = 14.sp, fontStyle = FontStyle.Italic, color = Jarvis.Cyan)
                else Text(m.text, Modifier.padding(10.dp), fontSize = 15.sp, lineHeight = 21.sp, color = Jarvis.Text)
            }
        }
    }
}
