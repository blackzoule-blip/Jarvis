package com.jarvis.assistant.ui.tools

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.text.HtmlCompat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.ui.components.HudPanel
import com.jarvis.assistant.ui.settings.Btn
import com.jarvis.assistant.ui.settings.Field
import com.jarvis.assistant.ui.theme.Jarvis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

private data class Hit(val title: String, val snippet: String)

private val http = OkHttpClient()

private suspend fun wikiSearch(q: String, lang: String): List<Hit> = withContext(Dispatchers.IO) {
    val url = "https://$lang.wikipedia.org/w/api.php".toHttpUrl().newBuilder()
        .addQueryParameter("action", "query").addQueryParameter("list", "search")
        .addQueryParameter("srsearch", q).addQueryParameter("srlimit", "6")
        .addQueryParameter("format", "json").addQueryParameter("utf8", "1").build()
    http.newCall(Request.Builder().url(url).header("User-Agent", "JARVIS-Android/0.5 (personal assistant app)").build()).execute().use { r ->
        if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
        val arr = JSONObject(r.body?.string() ?: "{}").getJSONObject("query").getJSONArray("search")
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Hit(o.getString("title"), HtmlCompat.fromHtml(o.optString("snippet"), HtmlCompat.FROM_HTML_MODE_LEGACY).toString())
        }
    }
}

@Composable
fun WebSearchTool() {
    val ctx = LocalContext.current
    val settings = SettingsStore.get(ctx)
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(if (settings.language == "தமிழ்") "ta" else "en") }
    var hits by remember { mutableStateOf<List<Hit>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun open(url: String) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { status = "No browser found." } }

    ToolColumn {
        Field("Search", q, { q = it }, "What do you want to know?")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolChip("Wikipedia (English)", lang == "en") { lang = "en" }
            ToolChip("விக்கிப்பீடியா", lang == "ta") { lang = "ta" }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Search Wikipedia", Modifier.weight(1f), !busy && q.isNotBlank()) {
                scope.launch {
                    busy = true; status = "Searching..."; hits = emptyList()
                    try {
                        hits = wikiSearch(q, lang)
                        status = if (hits.isEmpty()) "No Wikipedia results for \"$q\"." else ""
                    } catch (e: java.io.IOException) { status = "${settings.userName}, I can't reach the web right now. Please check your internet connection." }
                    catch (e: Exception) { status = "${settings.userName}, the search failed unexpectedly." }
                    finally { busy = false }
                }
            }
            Btn("Search the web", Modifier.weight(1f), q.isNotBlank()) { open("https://duckduckgo.com/?q=" + Uri.encode(q)) }
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = Jarvis.Text)
        hits.forEach { h ->
            HudPanel(Modifier.fillMaxWidth().clickable { open("https://$lang.wikipedia.org/wiki/" + Uri.encode(h.title.replace(' ', '_'))) }) {
                Column(Modifier.padding(12.dp)) {
                    Text(h.title, fontSize = 15.sp, color = Jarvis.Cyan)
                    Text(h.snippet, fontSize = 13.sp, color = Jarvis.Text)
                }
            }
        }
        Text("Results come from Wikipedia. \"Search the web\" opens your browser.", fontSize = 12.sp, color = Jarvis.Text.copy(alpha = 0.6f))
    }
}
