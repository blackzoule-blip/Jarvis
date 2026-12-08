package com.jarvis.assistant.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ai.GroqAIService
import com.jarvis.assistant.ai.GroqException
import com.jarvis.assistant.ai.PromptBuilder
import com.jarvis.assistant.ai.friendly
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.domain.ChatMessage
import com.jarvis.assistant.domain.Role
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch

@Composable
fun ApiConfigScreen(onBack: () -> Unit) {
    val settings = SettingsStore.get(LocalContext.current)
    val service = remember { GroqAIService(settings) }
    val scope = rememberCoroutineScope()

    var key by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(settings.groqApiKey.isNotBlank()) }
    var model by remember { mutableStateOf(settings.groqModel) }
    var baseUrl by remember { mutableStateOf(settings.groqBaseUrl.takeIf { it != GroqAIService.BASE }.orEmpty()) }
    var name by remember { mutableStateOf(settings.userName) }
    var prompt by remember { mutableStateOf(settings.systemPrompt) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }

    fun save() {
        if (key.isNotBlank()) { settings.groqApiKey = key; key = ""; hasKey = true }
        settings.groqModel = model
        settings.groqBaseUrl = baseUrl
        settings.userName = name
        settings.systemPrompt = prompt
    }

    fun guarded(block: suspend () -> Unit) = scope.launch {
        working = true
        try { block() }
        catch (e: CancellationException) { throw e }
        catch (e: GroqException) { status = e.friendly(settings.userName) }
        catch (e: Exception) { status = "${settings.userName}, an unexpected error occurred: ${e.message}" }
        finally { working = false }
    }

    Column(Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().imePadding().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onBack).padding(8.dp).size(26.dp))
            Text("API configuration", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Stored encrypted on this device only. Never paste keys into a chat or share them.", fontSize = 12.sp, fontStyle = FontStyle.Italic, color = Jarvis.Cyan)

            Field("Groq API key", key, { key = it }, if (hasKey) "Key saved (hidden). Type to replace." else "gsk_...", password = true)
            Field("Model ID", model, { model = it }, "Load models below, or type one")
            if (models.isNotEmpty()) {
                HudPanel(Modifier.fillMaxWidth().heightIn(max = 190.dp)) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(6.dp)) {
                        models.forEach { m ->
                            Text(m, Modifier.fillMaxWidth().clickable { model = m }.padding(8.dp), fontSize = 13.sp,
                                color = if (m == model) Jarvis.Cyan else Jarvis.Text)
                        }
                    }
                }
            }
            Field("Proxy base URL (optional, HTTPS)", baseUrl, { baseUrl = it }, "Leave blank to call Groq directly")
            Field("What should I call you?", name, { name = it }, "Boss")
            Field("System prompt ({name} = your name)", prompt, { prompt = it }, "", singleLine = false)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Load models", Modifier.weight(1f), !working) {
                    save(); guarded { models = service.listModels(); status = "${models.size} models available on your account." }
                }
                Btn("Reset prompt", Modifier.weight(1f), !working) { prompt = PromptBuilder.DEFAULT_PROMPT }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Save", Modifier.weight(1f), !working) { save(); status = "Saved, ${settings.userName}." }
                Btn("Save & test", Modifier.weight(1f), !working, Jarvis.Red) {
                    save()
                    guarded {
                        status = "Testing connection..."
                        service.stream(listOf(ChatMessage(0, Role.USER, "Reply with the single word OK.")), maxTokens = 8).toList()
                        status = "Connection successful, ${settings.userName}. My AI system is online."
                    }
                }
            }
            if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text, textAlign = TextAlign.Start)
        }
    }
}

@Composable
internal fun Field(label: String, value: String, onChange: (String) -> Unit, hint: String, password: Boolean = false, singleLine: Boolean = true) {
    HudPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, fontSize = 11.sp, color = Jarvis.Cyan)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = singleLine,
                textStyle = TextStyle(color = Jarvis.Text, fontSize = 14.sp),
                cursorBrush = SolidColor(Jarvis.Cyan),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                decorationBox = { inner ->
                    if (value.isEmpty() && hint.isNotEmpty()) Text(hint, fontSize = 14.sp, color = Jarvis.Text.copy(alpha = 0.4f))
                    inner()
                }
            )
        }
    }
}

@Composable
internal fun Btn(label: String, modifier: Modifier, enabled: Boolean, accent: Color = Jarvis.Cyan, onClick: () -> Unit) {
    HudPanel(modifier.clickable(enabled = enabled, onClick = onClick), accent = if (enabled) accent else Color(0xFF334455)) {
        Text(label, Modifier.fillMaxWidth().padding(12.dp), textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            color = if (enabled) Jarvis.Text else Jarvis.Text.copy(alpha = 0.4f))
    }
}
