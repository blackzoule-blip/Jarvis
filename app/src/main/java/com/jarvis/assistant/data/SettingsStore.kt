package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jarvis.assistant.BuildConfig
import com.jarvis.assistant.ai.GroqAIService
import com.jarvis.assistant.ai.PromptBuilder
import com.jarvis.assistant.voice.FishAudioService

/**
 * All settings live in EncryptedSharedPreferences (Android Keystore-backed).
 * If encrypted storage can't be created, values stay in memory only: secrets are never written in plain text.
 */
class SettingsStore private constructor(ctx: Context) {
    private val memory = mutableMapOf<String, String>()
    private val prefs: SharedPreferences? = try {
        EncryptedSharedPreferences.create(
            ctx, "jarvis_secure_prefs",
            MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) { null }

    private fun get(k: String, d: String) = prefs?.getString(k, null) ?: memory[k] ?: d
    private fun put(k: String, v: String) { if (prefs != null) prefs.edit().putString(k, v).apply() else memory[k] = v }

    var groqApiKey: String
        get() = get("groq_key", BuildConfig.GROQ_API_KEY)
        set(v) = put("groq_key", v.trim())
    var groqModel: String
        get() = get("groq_model", BuildConfig.GROQ_MODEL)
        set(v) = put("groq_model", v.trim())
    var userName: String
        get() = get("user_name", "Boss").ifBlank { "Boss" }
        set(v) = put("user_name", v.trim())
    var language: String
        get() = get("language", "English")
        set(v) = put("language", v)
    var systemPrompt: String
        get() = get("system_prompt", PromptBuilder.DEFAULT_PROMPT)
        set(v) = put("system_prompt", v)

    // --- optional proxy endpoints (HTTPS only; blank = the provider's official API) ---
    var groqBaseUrl: String
        get() = get("groq_base", "").trim().takeIf { it.startsWith("https://") } ?: GroqAIService.BASE
        set(v) = put("groq_base", v.trim())
    var fishBaseUrl: String
        get() = get("fish_base", "").trim().takeIf { it.startsWith("https://") } ?: FishAudioService.BASE
        set(v) = put("fish_base", v.trim())

    // --- memory & language ---
    private fun bool(k: String, d: Boolean) = get(k, d.toString()) == "true"
    var memoryEnabled: Boolean
        get() = bool("memory_on", true)
        set(v) = put("memory_on", v.toString())
    var saveHistory: Boolean
        get() = bool("save_history", true)
        set(v) = put("save_history", v.toString())
    var learnCommands: Boolean
        get() = bool("learn_cmds", true)
        set(v) = put("learn_cmds", v.toString())
    var customInstructions: String
        get() = get("custom_instr", "")
        set(v) = put("custom_instr", v)
    /** Locale used by Android's recognizer when English is selected (en-IN, en-US, en-GB, en-AU). */
    var englishLocale: String
        get() = get("en_locale", "en-IN")
        set(v) = put("en_locale", v)

    // --- weather location ---
    var weatherName: String
        get() = get("w_name", "")
        set(v) = put("w_name", v)
    var weatherLat: String
        get() = get("w_lat", "")
        set(v) = put("w_lat", v)
    var weatherLon: String
        get() = get("w_lon", "")
        set(v) = put("w_lon", v)
    val weatherSet get() = weatherLat.isNotBlank() && weatherLon.isNotBlank()

    // --- voice (Fish Audio) ---
    var fishApiKey: String
        get() = get("fish_key", "")
        set(v) = put("fish_key", v.trim())
    /** A Fish Audio voice model ID. Blank = Fish's default voice. Never an ElevenLabs ID. */
    var fishVoiceId: String
        get() = get("fish_voice", "")
        set(v) = put("fish_voice", v.trim())
    /** Sent as the `model` header; documented values include s3-pro, s3-pro-free, s2.1-pro. */
    var fishModel: String
        get() = get("fish_model", "s3-pro")
        set(v) = put("fish_model", v.trim())
    var speechSpeed: Float
        get() = get("speech_speed", "1.0").toFloatOrNull()?.coerceIn(0.5f, 2f) ?: 1f
        set(v) = put("speech_speed", v.coerceIn(0.5f, 2f).toString())
    var speechVolume: Float
        get() = get("speech_volume", "1.0").toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
        set(v) = put("speech_volume", v.coerceIn(0f, 1f).toString())
    var autoPlay: Boolean
        get() = get("auto_play", "true") == "true"
        set(v) = put("auto_play", v.toString())

    /** Locale hint for Android's speech recognizer. */
    val recognitionTag get() = recognitionTagFor(language)
    fun recognitionTagFor(lang: String) = if (lang == "தமிழ்") "ta-IN" else englishLocale

    val isConfigured get() = groqApiKey.isNotBlank() && groqModel.isNotBlank()

    companion object {
        @Volatile private var instance: SettingsStore? = null
        fun get(ctx: Context): SettingsStore =
            instance ?: synchronized(this) { instance ?: SettingsStore(ctx.applicationContext).also { instance = it } }
    }
}
