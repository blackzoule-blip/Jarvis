package com.jarvis.assistant.ai

import org.json.JSONException
import org.json.JSONObject

sealed class AssistantAction {
    data class OpenApp(val app: String) : AssistantAction()
    data class Call(val contact: String) : AssistantAction()
    data class Sms(val contact: String, val body: String) : AssistantAction()
    data class SettingsPage(val page: String) : AssistantAction()
    data class Reminder(val title: String, val time: String) : AssistantAction()
    data class Remember(val text: String) : AssistantAction()
}

/** Extracts the [[ACTION {...}]] line the model may append, and hides it from display and speech. */
object ActionParser {
    private val re = Regex("\\[\\[ACTION\\s*(\\{.*?\\})\\s*\\]\\]", RegexOption.DOT_MATCHES_ALL)

    /** Text with any (even half-streamed) action tag removed. */
    fun visible(raw: String): String {
        val i = raw.indexOf("[[")
        val t = if (i >= 0) raw.substring(0, i) else raw.removeSuffix("[")
        return t.trimEnd()
    }

    fun parse(raw: String): AssistantAction? {
        val m = re.find(raw) ?: return null
        return try {
            val o = JSONObject(m.groupValues[1])
            when (o.optString("type")) {
                "open_app" -> o.optString("app").takeIf { it.isNotBlank() }?.let { AssistantAction.OpenApp(it) }
                "call" -> o.optString("contact").takeIf { it.isNotBlank() }?.let { AssistantAction.Call(it) }
                "sms" -> o.optString("contact").takeIf { it.isNotBlank() }?.let { AssistantAction.Sms(it, o.optString("body")) }
                "reminder" -> if (o.optString("title").isNotBlank() && o.optString("time").isNotBlank()) AssistantAction.Reminder(o.optString("title"), o.optString("time")) else null
                "remember" -> o.optString("text").takeIf { it.isNotBlank() }?.let { AssistantAction.Remember(it) }
                "settings" -> AssistantAction.SettingsPage(o.optString("page", "main"))
                else -> null
            }
        } catch (e: JSONException) { null }
    }
}
