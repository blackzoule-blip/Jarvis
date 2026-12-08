package com.jarvis.assistant.ui.tools

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.reminders.ReminderService
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.settings.Field
import com.jarvis.assistant.ui.theme.Jarvis
import kotlinx.coroutines.delay

/** Lives outside composition so a running timer survives leaving the screen. The alarm itself rings via notification. */
object TimerState { var endAt by mutableLongStateOf(0L) }

object StopwatchState {
    var running by mutableStateOf(false)
    var startedAt by mutableLongStateOf(0L)
    var accumulated by mutableLongStateOf(0L)
    val laps = mutableStateListOf<Long>()
    fun elapsed(now: Long) = accumulated + if (running) now - startedAt else 0L
}

private fun clock(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

@Composable
fun TimerTool() {
    val ctx = LocalContext.current
    val svc = remember { ReminderService(ctx, AppDatabase.get(ctx).reminders()) }
    var minutes by remember { mutableStateOf("5") }
    var seconds by remember { mutableStateOf("0") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(TimerState.endAt) {
        while (TimerState.endAt > 0 && System.currentTimeMillis() < TimerState.endAt) { now = System.currentTimeMillis(); delay(250) }
        if (TimerState.endAt > 0) { TimerState.endAt = 0; finished = true }
    }
    val running = TimerState.endAt > 0
    val remaining = (TimerState.endAt - now).coerceAtLeast(0)

    ToolColumn {
        HudPanel(Modifier.fillMaxWidth(), accent = if (finished) Jarvis.Red else Jarvis.Cyan) {
            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                Text(if (finished) "Time's up!" else if (running) clock(remaining + 999) else clock(((minutes.toLongOrNull() ?: 0) * 60 + (seconds.toLongOrNull() ?: 0)) * 1000), fontSize = 42.sp, color = Jarvis.Text)
            }
        }
        if (!running) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { Field("Minutes", minutes, { minutes = it.filter(Char::isDigit).take(4); finished = false }, "5") }
                Box(Modifier.weight(1f)) { Field("Seconds", seconds, { seconds = it.filter(Char::isDigit).take(2); finished = false }, "0") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 25).forEach { m -> ToolChip("$m min", false) { minutes = m.toString(); seconds = "0"; finished = false } }
            }
            Btn("Start", Modifier.fillMaxWidth(), true) {
                val total = ((minutes.toLongOrNull() ?: 0) * 60 + (seconds.toLongOrNull() ?: 0)) * 1000
                if (total > 0) {
                    finished = false
                    now = System.currentTimeMillis()
                    TimerState.endAt = now + total
                    svc.scheduleRaw(ReminderService.TIMER_ID, "Your timer has finished.", TimerState.endAt)
                }
            }
        } else {
            Btn("Cancel timer", Modifier.fillMaxWidth(), true, Jarvis.Red) { svc.cancel(ReminderService.TIMER_ID); TimerState.endAt = 0 }
        }
        Text("The timer alerts you with a notification even if the app is closed.", fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.6f))
    }
}

@Composable
fun StopwatchTool() {
    var tick by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(StopwatchState.running) { while (StopwatchState.running) { tick = SystemClock.elapsedRealtime(); delay(40) } }
    val ms = StopwatchState.elapsed(tick)
    ToolColumn {
        HudPanel(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                Text("%02d:%02d.%02d".format(ms / 60000, (ms / 1000) % 60, (ms / 10) % 100), fontSize = 44.sp, color = Jarvis.Text)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(if (StopwatchState.running) "Stop" else "Start", Modifier.weight(1f), true, if (StopwatchState.running) Jarvis.Red else Jarvis.Cyan) {
                if (StopwatchState.running) {
                    StopwatchState.accumulated = StopwatchState.elapsed(SystemClock.elapsedRealtime()); StopwatchState.running = false
                } else { StopwatchState.startedAt = SystemClock.elapsedRealtime(); StopwatchState.running = true }
            }
            Btn("Lap", Modifier.weight(1f), StopwatchState.running) { StopwatchState.laps.add(0, StopwatchState.elapsed(SystemClock.elapsedRealtime())) }
            Btn("Reset", Modifier.weight(1f), !StopwatchState.running && ms > 0) { StopwatchState.accumulated = 0; StopwatchState.laps.clear(); tick = SystemClock.elapsedRealtime() }
        }
        StopwatchState.laps.forEachIndexed { i, lap ->
            Text("Lap ${StopwatchState.laps.size - i}   %02d:%02d.%02d".format(lap / 60000, (lap / 1000) % 60, (lap / 10) % 100), fontSize = 15.sp, color = Jarvis.Text)
        }
    }
}
