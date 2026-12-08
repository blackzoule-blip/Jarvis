package com.jarvis.assistant.automation

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Phone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Contact(val name: String, val number: String)

/** Read-only contact search. Requires READ_CONTACTS, which the UI requests at runtime. */
class ContactsRepository(private val ctx: Context) {
    private val stop = setOf("my", "the")

    suspend fun search(query: String): List<Contact> = withContext(Dispatchers.IO) {
        val q = query.trim()
        val terms = (listOf(q) + q.split(Regex("\\s+")).filter { it.length > 2 && it.lowercase() !in stop }).distinct()
        for (t in terms) {
            val r = lookup(t)
            if (r.isNotEmpty()) return@withContext r
        }
        emptyList()
    }

    private fun lookup(term: String): List<Contact> = try {
        ctx.contentResolver.query(
            Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            "${Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$term%"), "${Phone.DISPLAY_NAME} ASC"
        )?.use { c ->
            val out = mutableListOf<Contact>()
            while (c.moveToNext() && out.size < 30) out += Contact(c.getString(0).orEmpty(), c.getString(1).orEmpty())
            out.filter { it.number.isNotBlank() }.distinctBy { it.number.filter(Char::isDigit) }
        } ?: emptyList()
    } catch (e: SecurityException) { emptyList() }
}
