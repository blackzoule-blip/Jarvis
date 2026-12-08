package com.jarvis.assistant.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.BuildConfig
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis

@Composable
fun AboutScreen(onBack: () -> Unit) {
    SettingsPage("About", onBack) {
        Text("J.A.R.V.I.S.", fontSize = 30.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, color = Jarvis.Text)
        Text("Just A Rather Very Intelligent System", fontSize = 13.sp, fontStyle = FontStyle.Italic, color = Jarvis.Cyan)
        Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = Jarvis.Text.copy(alpha = 0.7f))

        SectionTitle("Where your data goes")
        HudPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Groq (AI): your messages, plus your saved memories, battery, network, device model, date and time, and latest weather, so I can answer accurately.", fontSize = 13.sp, color = Jarvis.Text)
                Text("Fish Audio (voice): only the text of my replies, to turn it into speech.", fontSize = 13.sp, color = Jarvis.Text)
                Text("Your phone's speech recognizer (usually Google): your voice while you're speaking to me.", fontSize = 13.sp, color = Jarvis.Text)
                Text("Open-Meteo and Wikipedia: the city or search words you enter.", fontSize = 13.sp, color = Jarvis.Text)
                Text("Stored only on this phone: memories, history, notes, reminders, and your API keys (encrypted).", fontSize = 13.sp, color = Jarvis.Text)
            }
        }

        SectionTitle("What I can't do")
        Text("I use official Android features only. I open apps and settings screens, but I can't change settings, place calls or send messages by myself: you press call or send. I don't listen in the background, and there is no \"Hey Jarvis\" wake word yet.", fontSize = 13.sp, color = Jarvis.Text)

        SectionTitle("Built with")
        Text("Kotlin, Jetpack Compose, Room, Groq, Fish Audio, Open-Meteo, Wikipedia and Google Code Scanner.", fontSize = 13.sp, color = Jarvis.Text)
    }
}
