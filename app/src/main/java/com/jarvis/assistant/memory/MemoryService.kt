package com.jarvis.assistant.memory

import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.data.db.CommandUsage
import com.jarvis.assistant.data.db.MemoryEntity

/** Local, user-controlled memory. Nothing is added without the user's approval; everything can be viewed, edited and deleted. */
class MemoryService(private val db: AppDatabase, private val settings: SettingsStore) {
    val memories = db.memories().all()
    val memoryCount = db.memories().count()
    val topCommands = db.commands().top(8)

    suspend fun add(text: String) {
        val t = text.trim()
        if (t.isNotEmpty()) db.memories().upsert(MemoryEntity(text = t, createdAt = System.currentTimeMillis()))
    }
    suspend fun update(m: MemoryEntity) { if (m.text.isNotBlank()) db.memories().upsert(m.copy(text = m.text.trim())) }
    suspend fun delete(id: Long) = db.memories().delete(id)
    suspend fun deleteAllMemories() = db.memories().deleteAll()

    suspend fun recordCommand(key: String) {
        val d = db.commands()
        d.upsert(CommandUsage(key, (d.get(key)?.uses ?: 0) + 1, System.currentTimeMillis()))
    }
    suspend fun clearCommands() = db.commands().deleteAll()
    suspend fun clearHistory() = db.chat().deleteAll()

    /** Text appended to the AI's system prompt. Memories and frequent commands obey the master switch. */
    suspend fun promptContext(): String {
        val parts = mutableListOf<String>()
        if (settings.memoryEnabled) {
            val mems = db.memories().recent(30)
            if (mems.isNotEmpty()) parts += "Saved memory (facts and preferences the user asked you to remember; use them naturally and never recite them unprompted):\n" +
                mems.joinToString("\n") { "- ${it.text.take(300)}" }
            val cmds = db.commands().topList(5)
            if (cmds.isNotEmpty()) parts += "Commands the user uses often: " + cmds.joinToString { "${it.command} (x${it.uses})" }
        }
        val ci = settings.customInstructions.trim()
        if (ci.isNotEmpty()) parts += "Custom instructions from the user (follow them): ${ci.take(1000)}"
        return parts.joinToString("\n")
    }

    companion object {
        private val sensitive = Regex("(password|passcode|\\bpin\\b|\\botp\\b|cvv|card number|aadhaar|aadhar|\\bssn\\b|bank account|account number|\\d{6,})", RegexOption.IGNORE_CASE)
        /** Heuristic warning only; the user still decides. */
        fun looksSensitive(text: String) = sensitive.containsMatchIn(text)
    }
}
