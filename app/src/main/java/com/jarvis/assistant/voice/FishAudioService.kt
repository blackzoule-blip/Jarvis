package com.jarvis.assistant.voice

import com.jarvis.assistant.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Fish Audio: POST /v1/tts (Bearer auth, `model` header) and GET /model. Never logs the key. */
class FishAudioService(private val settings: SettingsStore) : VoiceProvider {
    private val base get() = settings.fishBaseUrl.trimEnd('/')
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    override val isConfigured get() = settings.fishApiKey.isNotBlank()

    override suspend fun synthesize(text: String, voiceId: String?): ByteArray = withContext(Dispatchers.IO) {
        val key = settings.fishApiKey
        if (key.isBlank()) throw VoiceException(VoiceError.NoKey)
        val body = JSONObject()
            .put("text", text)
            .put("format", "mp3")
            .put("mp3_bitrate", 128)
            .put("latency", "balanced")
            .put("prosody", JSONObject().put("speed", settings.speechSpeed.toDouble()))
        val vid = (voiceId ?: settings.fishVoiceId).trim()
        if (vid.isNotBlank()) body.put("reference_id", vid)

        val rb = Request.Builder().url("$base/v1/tts")
            .header("Authorization", "Bearer $key")
            .post(body.toString().toRequestBody(jsonType))
        settings.fishModel.takeIf { it.isNotBlank() }?.let { rb.header("model", it) }

        val call = client.newCall(rb.build())
        val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { r ->
                if (!r.isSuccessful) throw mapHttp(r.code, r.body?.string())
                r.body?.bytes()?.takeIf { it.isNotEmpty() } ?: throw VoiceException(VoiceError.Unknown, "Empty audio")
            }
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw mapIo(e)
        } finally { handle.dispose() }
    }

    /** Searches the public Voice Library. [language] is a code such as "en" or "ta", or null for any. */
    suspend fun searchVoices(query: String, language: String?): List<VoiceInfo> = withContext(Dispatchers.IO) {
        val key = settings.fishApiKey
        if (key.isBlank()) throw VoiceException(VoiceError.NoKey)
        val url = "$base/model".toHttpUrl().newBuilder()
            .addQueryParameter("page_size", "12").addQueryParameter("page_number", "1").addQueryParameter("sort_by", "score")
            .apply {
                if (query.isNotBlank()) addQueryParameter("title", query.trim())
                if (!language.isNullOrBlank()) addQueryParameter("language", language)
            }.build()
        try {
            client.newCall(Request.Builder().url(url).header("Authorization", "Bearer $key").build()).execute().use { r ->
                val text = r.body?.string()
                if (!r.isSuccessful) throw mapHttp(r.code, text)
                val items = JSONObject(text ?: "{}").optJSONArray("items") ?: throw VoiceException(VoiceError.Unknown, "Unexpected voice list format")
                (0 until items.length()).mapNotNull {
                    val o = items.getJSONObject(it)
                    val id = o.optString("_id")
                    if (id.isBlank()) null else VoiceInfo(id, o.optString("title", id))
                }
            }
        } catch (e: IOException) { throw mapIo(e) }
        catch (e: JSONException) { throw VoiceException(VoiceError.Unknown, "Unreadable voice list") }
    }

    private fun mapIo(e: IOException) = when (e) {
        is UnknownHostException, is ConnectException -> VoiceException(VoiceError.NoInternet)
        is SocketTimeoutException -> VoiceException(VoiceError.Unknown, "The request timed out")
        else -> VoiceException(VoiceError.NoInternet)
    }

    private fun mapHttp(code: Int, body: String?): VoiceException {
        val msg = try { JSONObject(body ?: "").optString("message").ifBlank { null } } catch (e: Exception) { null }
        return when {
            code == 401 || code == 403 -> VoiceException(VoiceError.InvalidKey)
            code == 402 -> VoiceException(VoiceError.NoCredit)
            code == 429 -> VoiceException(VoiceError.RateLimited)
            code == 400 || code == 404 || code == 422 -> VoiceException(VoiceError.BadRequest, msg)
            code >= 500 -> VoiceException(VoiceError.Server)
            else -> VoiceException(VoiceError.Unknown, msg ?: "HTTP $code")
        }
    }

    companion object { const val BASE = "https://api.fish.audio" }
}
