package com.jarvis.assistant.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.data.db.NoteEntity
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.theme.Jarvis
import kotlinx.coroutines.launch

@Composable
fun NotesTool() {
    val ctx = LocalContext.current
    val dao = remember { AppDatabase.get(ctx).notes() }
    val notes by remember { dao.all() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<NoteEntity?>(null) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (notes.isEmpty()) item { Text("No notes yet.", fontSize = 14.sp, color = Jarvis.Text.copy(alpha = 0.7f)) }
            items(notes, key = { it.id }) { n ->
                HudPanel(Modifier.fillMaxWidth().clickable { editing = n }) {
                    Text(n.text, Modifier.padding(12.dp), fontSize = 14.sp, color = Jarvis.Text, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Btn("New note", Modifier.fillMaxWidth(), true) { editing = NoteEntity(0, "", 0) }
    }

    editing?.let { n ->
        var text by remember(n.id) { mutableStateOf(n.text) }
        Dialog(onDismissRequest = { editing = null }) {
            HudPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (n.id == 0L) "New note" else "Edit note", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                    BasicTextField(
                        text, { text = it },
                        textStyle = TextStyle(color = Jarvis.Text, fontSize = 15.sp), cursorBrush = SolidColor(Jarvis.Cyan),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 300.dp),
                        decorationBox = { inner -> if (text.isEmpty()) Text("Write your note...", fontSize = 15.sp, color = Jarvis.Text.copy(alpha = 0.4f)); inner() }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Cancel", Modifier.weight(1f), true) { editing = null }
                        if (n.id != 0L) Btn("Delete", Modifier.weight(1f), true, Jarvis.Red) { scope.launch { dao.delete(n.id); editing = null } }
                        Btn("Save", Modifier.weight(1f), text.isNotBlank()) {
                            scope.launch { dao.upsert(n.copy(text = text.trim(), updatedAt = System.currentTimeMillis())); editing = null }
                        }
                    }
                }
            }
        }
    }
}
