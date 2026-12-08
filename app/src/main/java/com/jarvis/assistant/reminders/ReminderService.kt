package com.jarvis.assistant.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.data.db.ReminderDao
import com.jarvis.assistant.data.db.ReminderEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Stores reminders in Room and schedules Android alarms that post notifications. */
class ReminderService(private val ctx: Context, private val dao: ReminderDao) {
    private val am = ctx.getSystemService(AlarmManager::class.java)
    val all: Flow<List<ReminderEntity>> = dao.all()

    fun canScheduleExact() = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    fun notificationsAllowed() = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    suspend fun create(title: String, at: Long): ReminderEntity {
        val id = dao.upsert(ReminderEntity(title = title, triggerAt = at))
        return ReminderEntity(id, title, at).also { schedule(it) }
    }

    suspend fun update(r: ReminderEntity) {
        dao.upsert(r)
        cancel(r.id)
        if (!r.done && r.triggerAt > System.currentTimeMillis()) schedule(r)
    }

    suspend fun setDone(r: ReminderEntity, done: Boolean) = update(r.copy(done = done))

    suspend fun delete(r: ReminderEntity) { cancel(r.id); dao.delete(r.id) }

    suspend fun rescheduleAll() { dao.pending(System.currentTimeMillis()).forEach { schedule(it) } }

    fun schedule(r: ReminderEntity) = scheduleRaw(r.id, r.title, r.triggerAt)

    /** Exact when the user allowed exact alarms; otherwise the system may deliver it a little late. */
    fun scheduleRaw(id: Long, title: String, at: Long) {
        val pi = pending(id, title)
        try {
            if (canScheduleExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(id: Long) { am.cancel(pending(id, "")) }

    private fun pending(id: Long, title: String) = PendingIntent.getBroadcast(
        ctx, id.toInt(),
        Intent(ctx, ReminderReceiver::class.java).putExtra("id", id).putExtra("title", title),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    companion object { const val TIMER_ID = 1_999_999_999L }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val id = i.getLongExtra("id", 0L)
        val title = i.getStringExtra("title").orEmpty().ifBlank { "Reminder" }
        val isTimer = id == ReminderService.TIMER_ID
        if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(ctx, JarvisApp.CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(if (isTimer) "J.A.R.V.I.S. timer" else "J.A.R.V.I.S. reminder")
                .setContentText(title)
                .setAutoCancel(true).setContentIntent(open)
                .setPriority(NotificationCompat.PRIORITY_HIGH).setCategory(NotificationCompat.CATEGORY_REMINDER)
                .build()
            try { NotificationManagerCompat.from(ctx).notify(id.toInt(), n) } catch (e: SecurityException) { /* permission revoked */ }
        }
        if (!isTimer) {
            val pr = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try { AppDatabase.get(ctx).reminders().markDone(id) } finally { pr.finish() }
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val pr = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { ReminderService(ctx, AppDatabase.get(ctx).reminders()).rescheduleAll() } finally { pr.finish() }
        }
    }
}
