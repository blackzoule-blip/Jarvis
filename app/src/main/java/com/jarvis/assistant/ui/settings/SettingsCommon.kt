package com.jarvis.assistant.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis

@Composable
fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().imePadding().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onBack).padding(8.dp).size(26.dp))
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun SectionTitle(t: String) = Text(t, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Jarvis.Cyan, modifier = Modifier.padding(top = 8.dp))

@Composable
fun SettingToggle(label: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, fontSize = 14.sp, color = Jarvis.Text)
            Text(desc, fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.6f))
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedThumbColor = Jarvis.Cyan, checkedTrackColor = Jarvis.Blue))
    }
}

@Composable
fun NavRow(label: String, desc: String, onClick: () -> Unit) {
    HudPanel(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 15.sp, color = Jarvis.Text)
                Text(desc, fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.6f))
            }
            Icon(Icons.Filled.ChevronRight, null, tint = Jarvis.Cyan)
        }
    }
}
