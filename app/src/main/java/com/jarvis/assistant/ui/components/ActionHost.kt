package com.jarvis.assistant.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ui.chat.ChatViewModel
import com.jarvis.assistant.ui.chat.ContactKind
import com.jarvis.assistant.ui.chat.Pending
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.theme.Jarvis

/** Runs the permission request and confirmation dialogs for call/SMS requests. Nothing is placed or sent without a tap. */
@Composable
fun ActionHost(vm: ChatViewModel) {
    val ctx = LocalContext.current
    val pending by vm.pending.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.onContactsPermission(it) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val p = pending

    LaunchedEffect(p) {
        if (p is Pending.NeedPermission) {
            val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            if (granted) vm.onContactsPermission(true) else launcher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    when (p) {
        is Pending.Choose -> Dialog(onDismissRequest = vm::dismissPending) {
            HudPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Which contact?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                    p.matches.forEach { c ->
                        Column(Modifier.fillMaxWidth().clickable { vm.choose(c) }.padding(vertical = 6.dp)) {
                            Text(c.name, fontSize = 15.sp, color = Jarvis.Text)
                            Text(c.number, fontSize = 12.sp, color = Jarvis.Cyan)
                        }
                    }
                    Btn("Cancel", Modifier.fillMaxWidth(), true, Jarvis.Red) { vm.dismissPending() }
                }
            }
        }
        is Pending.Confirm -> Dialog(onDismissRequest = vm::dismissPending) {
            HudPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val call = p.kind == ContactKind.CALL
                    Text(if (call) "Call ${p.contact.name}?" else "Message ${p.contact.name}?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                    Text(p.contact.number, fontSize = 13.sp, color = Jarvis.Cyan)
                    if (!call && p.body.isNotBlank()) Text("\"${p.body}\"", fontSize = 14.sp, color = Jarvis.Text)
                    Text(if (call) "I'll open the dialer. You press call." else "I'll open a draft you can edit. You press send.", fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.7f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Cancel", Modifier.weight(1f), true, Jarvis.Red) { vm.dismissPending() }
                        Btn(if (call) "Open dialer" else "Open draft", Modifier.weight(1f), true) { vm.confirm() }
                    }
                }
            }
        }
        is Pending.ConfirmMemory -> Dialog(onDismissRequest = vm::dismissPending) {
            HudPanel(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Save to memory?", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                    Text("\"${p.text}\"", fontSize = 15.sp, color = Jarvis.Cyan)
                    if (p.sensitive) Text("This may contain sensitive information. Only save it if you're sure.", fontSize = 13.sp, color = Jarvis.Red)
                    Text("Stored on this phone. You can edit or delete it anytime in Memory settings.", fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.7f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Don't save", Modifier.weight(1f), true, Jarvis.Red) { vm.dismissPending() }
                        Btn("Save", Modifier.weight(1f), true) { vm.confirmMemory() }
                    }
                }
            }
        }
        else -> {}
    }
}
