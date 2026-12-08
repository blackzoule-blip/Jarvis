package com.jarvis.assistant.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.theme.Jarvis

@Composable
fun GeneralSettingsScreen(
    onBack: () -> Unit, onOpenApi: () -> Unit, onOpenVoice: () -> Unit,
    onOpenMemory: () -> Unit, onOpenLanguage: () -> Unit, onOpenAbout: () -> Unit
) {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    var name by remember { mutableStateOf(settings.userName) }
    var autoPlay by remember { mutableStateOf(settings.autoPlay) }
    var status by remember { mutableStateOf("") }
    fun launch(i: Intent) { try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { status = "I couldn't open that screen." } }

    SettingsPage("Settings", onBack) {
        Field("What should I call you?", name, { name = it }, "Boss")
        Btn("Save name", Modifier.fillMaxWidth(), true) { settings.userName = name; name = settings.userName; status = "Saved, ${settings.userName}." }
        SettingToggle("Speak replies automatically", "Uses your Fish Audio voice after each answer.", autoPlay) { autoPlay = it; settings.autoPlay = it }

        SectionTitle("Configure")
        NavRow("API configuration", "Groq key, model and system prompt", onOpenApi)
        NavRow("Voice settings", "Fish Audio key, voice, speed and volume", onOpenVoice)
        NavRow("Memory", "Saved memories, history and custom instructions", onOpenMemory)
        NavRow("Language", "English / தமிழ் and recognition accent", onOpenLanguage)
        NavRow("About J.A.R.V.I.S.", "Version, data use and limits", onOpenAbout)

        SectionTitle("Android permissions")
        Btn("App permissions and info", Modifier.fillMaxWidth(), true) {
            launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
        }
        Btn("Notification settings", Modifier.fillMaxWidth(), true) {
            launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
        }
        if (Build.VERSION.SDK_INT >= 31) Btn("Exact alarm access (reminders)", Modifier.fillMaxWidth(), true) {
            launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")))
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
    }
}
