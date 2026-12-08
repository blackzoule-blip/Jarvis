package com.jarvis.assistant.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.theme.Jarvis
import com.jarvis.assistant.ui.tools.ToolChip

@Composable
fun LanguageSettingsScreen(onBack: () -> Unit, onOpenVoice: () -> Unit) {
    val settings = SettingsStore.get(LocalContext.current)
    var lang by remember { mutableStateOf(settings.language) }
    var locale by remember { mutableStateOf(settings.englishLocale) }

    SettingsPage("Language", onBack) {
        SectionTitle("Assistant language")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("English", "தமிழ்").forEach { l -> ToolChip(l, lang == l) { lang = l; settings.language = l } }
        }
        Text("This sets which language I listen for when you tap the microphone. I always reply in the language you write or speak in, including Tamil written in English letters. If a message is unclear, I use this setting.", fontSize = 13.sp, color = Jarvis.Text)

        SectionTitle("English accent for speech recognition")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("en-IN" to "India", "en-US" to "US", "en-GB" to "UK", "en-AU" to "Australia").forEach { (code, label) ->
                ToolChip(label, locale == code) { locale = code; settings.englishLocale = code }
            }
        }
        Text("Tamil recognition uses ta-IN. The recognizer listens in one language at a time, so switch the language above when you change between Tamil and English. Mixed sentences depend on Google's recognizer.", fontSize = 13.sp, color = Jarvis.Text)

        SectionTitle("Spoken replies")
        Text("Tamil speech quality depends on the Fish Audio model and voice you choose. Use the Tamil test in Voice settings to check.", fontSize = 13.sp, color = Jarvis.Text)
        Btn("Open voice settings", Modifier.fillMaxWidth(), true) { onOpenVoice() }
    }
}
