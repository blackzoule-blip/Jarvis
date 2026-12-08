package com.jarvis.assistant.ui.reminders

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.data.db.ReminderEntity
import com.jarvis.assistant.reminders.ReminderService
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.settings.Field
import com.jarvis.assistant.ui.theme.Jarvis
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun LocalDateTime.millis() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
private fun Long.toLdt(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

@Composable
fun RemindersScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val svc = remember { ReminderService(ctx, AppDatabase.get(ctx).reminders()) }
    val list by remember { svc.all }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<ReminderEntity?>(null) }
    val fmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy  h:mm a") }
    val now = System.currentTimeMillis()
    val notifOff = !svc.notificationsAllowed()

    Column(Modifier.fillMaxSize().background(Jarvis.Black).systemBarsPadding().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Jarvis.Cyan, modifier = Modifier.clickable(onClick = onBack).padding(8.dp).size(26.dp))
            Text("Reminders", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
        }
        if (notifOff) {
            HudPanel(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            }, accent = Jarvis.Red) { Text("Notifications are off, so reminders can't alert you. Tap to allow.", Modifier.padding(10.dp), fontSize = 13.sp, color = Jarvis.Text) }
        }
        if (!svc.canScheduleExact()) {
            HudPanel(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                if (Build.VERSION.SDK_INT >= 31) ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")))
            }, accent = Jarvis.Red) { Text("Exact alarms are off, so reminders may arrive a few minutes late. Tap to allow.", Modifier.padding(10.dp), fontSize = 13.sp, color = Jarvis.Text) }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (list.isEmpty()) item { Text("No reminders yet. Tap \"New reminder\", or ask me: \"remind me to call Ravi tomorrow at 10 AM\".", Modifier.padding(8.dp), fontSize = 14.sp, color = Jarvis.Text.copy(alpha = 0.7f)) }
            items(list, key = { it.id }) { r ->
                val overdue = !r.done && r.triggerAt <= now
                HudPanel(Modifier.fillMaxWidth(), accent = if (overdue) Jarvis.Red else Jarvis.Cyan) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(26.dp).border(2.dp, Jarvis.Cyan, CircleShape)
                                .background(if (r.done) Jarvis.Cyan else Color.Transparent, CircleShape)
                                .clickable { scope.launch { svc.setDone(r, !r.done) } }
                        )
                        Column(Modifier.weight(1f).clickable { editing = r }.padding(horizontal = 12.dp)) {
                            Text(r.title, fontSize = 15.sp, color = Jarvis.Text, textDecoration = if (r.done) TextDecoration.LineThrough else null)
                            Text(r.triggerAt.toLdt().format(fmt) + if (overdue) "  (overdue)" else "", fontSize = 12.sp, color = if (overdue) Jarvis.Red else Jarvis.Cyan)
                        }
                        Icon(Icons.Filled.Delete, "Delete", tint = Jarvis.Cyan, modifier = Modifier.clickable { scope.launch { svc.delete(r) } }.padding(6.dp).size(24.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Btn("New reminder", Modifier.fillMaxWidth(), true) {
            editing = ReminderEntity(0, "", LocalDateTime.now().plusHours(1).withSecond(0).withNano(0).millis())
        }
    }

    editing?.let { e ->
        ReminderDialog(e, onDismiss = { editing = null }) { title, at ->
            scope.launch {
                if (e.id == 0L) svc.create(title, at) else svc.update(e.copy(title = title, triggerAt = at, done = false))
                editing = null
            }
        }
    }
}

@Composable
private fun ReminderDialog(initial: ReminderEntity, onDismiss: () -> Unit, onSave: (String, Long) -> Unit) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var time by remember { mutableStateOf(initial.triggerAt.toLdt()) }
    var error by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        HudPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (initial.id == 0L) "New reminder" else "Edit reminder", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Jarvis.Text)
                Field("What should I remind you about?", title, { title = it }, "e.g. Call my friend")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(time.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")), Modifier.weight(1f), true) {
                        DatePickerDialog(ctx, { _, y, m, d -> time = LocalDateTime.of(LocalDate.of(y, m + 1, d), time.toLocalTime()) }, time.year, time.monthValue - 1, time.dayOfMonth).show()
                    }
                    Btn(time.format(DateTimeFormatter.ofPattern("h:mm a")), Modifier.weight(1f), true) {
                        TimePickerDialog(ctx, { _, h, min -> time = time.withHour(h).withMinute(min).withSecond(0) }, time.hour, time.minute, DateFormat.is24HourFormat(ctx)).show()
                    }
                }
                if (error.isNotBlank()) Text(error, fontSize = 13.sp, color = Jarvis.Red)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Cancel", Modifier.weight(1f), true, Jarvis.Red) { onDismiss() }
                    Btn("Save", Modifier.weight(1f), true) {
                        val at = time.millis()
                        when {
                            title.isBlank() -> error = "Please add a title."
                            at <= System.currentTimeMillis() -> error = "Pick a time in the future."
                            else -> onSave(title.trim(), at)
                        }
                    }
                }
            }
        }
    }
}
