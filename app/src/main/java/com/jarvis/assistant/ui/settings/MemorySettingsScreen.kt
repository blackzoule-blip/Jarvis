package com.jarvis.assistant.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.data.db.MemoryEntity
import com.jarvis.assistant.memory.MemoryService
import com.jarvis.assistant.ui.chat.ChatViewModel
import com.jarvis.assistant.ui.components.ConfirmDialog
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.theme.Jarvis
import kotlinx.coroutines.launch

@Composable
fun MemorySettingsScreen(onBack: () -> Unit, vm: ChatViewModel = viewModel()) {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    val memory = remember { MemoryService(AppDatabase.get(ctx), settings) }
    val mems by remember { memory.memories }.collectAsState(emptyList())
    val cmds by remember { memory.topCommands }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(settings.memoryEnabled) }
    var saveHistory by remember { mutableStateOf(settings.saveHistory) }
    var learn by remember { mutableStateOf(settings.learnCommands) }
    var custom by remember { mutableStateOf(settings.customInstructions) }
    var editing by remember { mutableStateOf<MemoryEntity?>(null) }
    var confirm by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    SettingsPage("Memory", onBack) {
        Text("Everything here is stored only on this phone. I never save a memory without your approval, and you can edit or delete anything.", fontSize = 12.sp, color = Jarvis.Cyan)

        SettingToggle("Use saved memory", "Lets me use your saved memories and frequent commands in conversations.", enabled) { enabled = it; settings.memoryEnabled = it }
        SettingToggle("Save conversation history", "Keeps your chat after the app closes (last 200 messages).", saveHistory) { saveHistory = it; settings.saveHistory = it }
        SettingToggle("Learn frequent commands", "Counts only the type of command, like \"Open YouTube\". Never contact names or message text.", learn) { learn = it; settings.learnCommands = it }

        SectionTitle("Custom instructions")
        Field("Always follow these", custom, { custom = it }, "e.g. Keep answers short. Explain technical topics simply.", singleLine = false)
        Btn("Save instructions", Modifier.fillMaxWidth(), true) { settings.customInstructions = custom; status = "Instructions saved." }

        SectionTitle("Saved memories (${mems.size})")
        if (mems.isEmpty()) Text("Nothing saved yet. Say \"remember that I prefer Tamil replies\" and I'll ask before saving.", fontSize = 13.sp, color = Jarvis.Text.copy(alpha = 0.7f))
        mems.forEach { m ->
            HudPanel(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.text, Modifier.weight(1f).clickable { editing = m }, fontSize = 14.sp, color = Jarvis.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Filled.Delete, "Delete", tint = Jarvis.Cyan, modifier = Modifier.clickable { scope.launch { memory.delete(m.id) } }.padding(6.dp).size(24.dp))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Add memory", Modifier.weight(1f), true) { editing = MemoryEntity(0, "", 0) }
            Btn("Delete all", Modifier.weight(1f), mems.isNotEmpty(), Jarvis.Red) { confirm = "memories" }
        }

        SectionTitle("Frequently used commands")
        if (cmds.isEmpty()) Text("None yet.", fontSize = 13.sp, color = Jarvis.Text.copy(alpha = 0.7f))
        cmds.forEach { c -> Text("${c.command}  ×${c.uses}", fontSize = 14.sp, color = Jarvis.Text) }
        Btn("Clear command history", Modifier.fillMaxWidth(), cmds.isNotEmpty(), Jarvis.Red) { confirm = "commands" }

        SectionTitle("Conversation")
        Btn("Clear conversation history", Modifier.fillMaxWidth(), true, Jarvis.Red) { confirm = "history" }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
    }

    when (confirm) {
        "memories" -> ConfirmDialog("Delete all memories?", "This permanently removes everything I've remembered about you.", "Delete all",
            { scope.launch { memory.deleteAllMemories(); status = "All memories deleted." }; confirm = "" }, { confirm = "" })
        "commands" -> ConfirmDialog("Clear command history?", "This resets the counts of your frequently used commands.", "Clear",
            { scope.launch { memory.clearCommands(); status = "Command history cleared." }; confirm = "" }, { confirm = "" })
        "history" -> ConfirmDialog("Clear conversation history?", "This deletes your chat, on screen and in storage.", "Clear",
            { vm.clear(); status = "Conversation cleared."; confirm = "" }, { confirm = "" })
    }

    editing?.let { m ->
        var text by remember(m.id) { mutableStateOf(m.text) }
        Dialog(onDismissRequest = { editing = null }) {
            HudPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (m.id == 0L) "Add memory" else "Edit memory", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                    BasicTextField(
                        text, { text = it },
                        textStyle = TextStyle(color = Jarvis.Text, fontSize = 15.sp), cursorBrush = SolidColor(Jarvis.Cyan),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp, max = 240.dp),
                        decorationBox = { inner -> if (text.isEmpty()) Text("e.g. Prefers Tamil replies", fontSize = 15.sp, color = Jarvis.Text.copy(alpha = 0.4f)); inner() }
                    )
                    if (MemoryService.looksSensitive(text)) Text("This may contain sensitive information. Only save it if you're sure.", fontSize = 12.sp, color = Jarvis.Red)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Cancel", Modifier.weight(1f), true, Jarvis.Red) { editing = null }
                        Btn("Save", Modifier.weight(1f), text.isNotBlank()) {
                            scope.launch { if (m.id == 0L) memory.add(text) else memory.update(m.copy(text = text)); editing = null }
                        }
                    }
                }
            }
        }
    }
}
