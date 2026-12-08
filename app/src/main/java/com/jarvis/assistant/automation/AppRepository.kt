package com.jarvis.assistant.automation

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppInfo(val label: String, val pkg: String)

/** Launchable apps. The manifest <queries> entry for the LAUNCHER intent makes them visible on Android 11+. */
class AppRepository(private val ctx: Context) {
    suspend fun list(): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    companion object {
        private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

        fun find(apps: List<AppInfo>, query: String): AppInfo? {
            val q = norm(query)
            if (q.isEmpty()) return null
            return apps.firstOrNull { norm(it.label) == q }
                ?: apps.firstOrNull { norm(it.label).startsWith(q) }
                ?: apps.firstOrNull { norm(it.label).contains(q) }
                ?: apps.firstOrNull { norm(it.label).length >= 4 && q.contains(norm(it.label)) }
        }
    }
}
