package com.jarvis.assistant.ai

import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.domain.ChatMessage
import com.jarvis.assistant.domain.Role
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

enum class AiError { NoKey, NoModel, NoInternet, InvalidKey, RateLimited, BadModel, Server, Unknown }

class GroqException(val error: AiError, val detail: String? = null) : Exception(detail)

fun GroqException.friendly(name: String): String = when (error) {
    AiError.NoKey -> "$name, I don't have an API key yet. Open API configuration and add your Groq key."
    AiError.NoModel -> "$name, I need a model to think with. Open API configuration and choose one."
    AiError.NoInternet -> "$name, I'm unable to connect to my AI system right now. Please check your internet connection."
    AiError.InvalidKey -> "$name, Groq rejected my API key. Please check it in API configuration."
    AiError.RateLimited -> "$name, I've hit my usage limit for the moment. Give me a little while and try again."
    AiError.BadModel -> "$name, that model isn't available on your account. Please pick another in API configuration." + (detail?.let { " ($it)" } ?: "")
    AiError.Server -> "$name, Groq's servers are having trouble. Please try again shortly."
    AiError.Unknown -> "$name, something went wrong with my AI system." + (detail?.let { " ($it)" } ?: "")
}

/** Groq's OpenAI-compatible chat API. No logging anywhere in this class: the key must never reach logs. */
class GroqAIService(private val settings: SettingsStore, private val deviceContext: () -> String = { "" }, private val memoryContext: suspend () -> String = { "" }) {
    private val base get() = settings.groqBaseUrl.trimEnd('/')
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()

    /** Emits text chunks as they arrive. Cancelling the collector cancels the HTTP call. */
    fun stream(history: List<ChatMessage>, maxTokens: Int? = null): Flow<String> = flow {
        val key = settings.groqApiKey
        val model = settings.groqModel
        if (key.isBlank()) throw GroqException(AiError.NoKey)
        if (model.isBlank()) throw GroqException(AiError.NoModel)

        val msgs = JSONArray().put(
            JSONObject().put("role", "system")
                .put("content", PromptBuilder.build(settings, history.lastOrNull { it.role == Role.USER }?.text.orEmpty(), deviceContext(), memoryContext()))
        )
        history.forEach {
            msgs.put(JSONObject().put("role", if (it.role == Role.USER) "user" else "assistant").put("content", it.text))
        }
        val body = JSONObject().put("model", model).put("messages", msgs).put("stream", true).put("temperature", 0.7)
        maxTokens?.let { body.put("max_tokens", it) }

        val call = client.newCall(
            Request.Builder().url("$base/chat/completions")
                .header("Authorization", "Bearer $key")
                .post(body.toString().toRequestBody(jsonType)).build()
        )
        val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) throw mapHttp(resp.code, resp.body?.string())
                val source = resp.body?.source() ?: throw GroqException(AiError.Unknown, "Empty response")
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val payload = line.removePrefix("data:").trim()
                    if (payload == "[DONE]") break
                    val chunk = try {
                        val delta = JSONObject(payload).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")
                        if (delta != null && delta.has("content") && !delta.isNull("content")) delta.getString("content") else null
                    } catch (e: JSONException) { null }
                    if (chunk != null) emit(chunk)
                }
            }
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw mapIo(e)
        } finally { handle.dispose() }
    }.flowOn(Dispatchers.IO)

    /** One-shot, non-streaming completion for tools such as the translator. */
    suspend fun complete(system: String, user: String, maxTokens: Int? = null): String = withContext(Dispatchers.IO) {
        val key = settings.groqApiKey
        val model = settings.groqModel
        if (key.isBlank()) throw GroqException(AiError.NoKey)
        if (model.isBlank()) throw GroqException(AiError.NoModel)
        val msgs = JSONArray()
            .put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", user))
        val body = JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.2)
        maxTokens?.let { body.put("max_tokens", it) }
        try {
            client.newCall(
                Request.Builder().url("$base/chat/completions").header("Authorization", "Bearer $key")
                    .post(body.toString().toRequestBody(jsonType)).build()
            ).execute().use { r ->
                val text = r.body?.string()
                if (!r.isSuccessful) throw mapHttp(r.code, text)
                JSONObject(text ?: "{}").getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
            }
        } catch (e: IOException) { throw mapIo(e) }
        catch (e: JSONException) { throw GroqException(AiError.Unknown, "Unreadable response") }
    }

    /** Real model list from the account, so nothing is guessed. */
    suspend fun listModels(): List<String> = withContext(Dispatchers.IO) {
        val key = settings.groqApiKey
        if (key.isBlank()) throw GroqException(AiError.NoKey)
        try {
            client.newCall(Request.Builder().url("$base/models").header("Authorization", "Bearer $key").build())
                .execute().use { resp ->
                    val text = resp.body?.string()
                    if (!resp.isSuccessful) throw mapHttp(resp.code, text)
                    val arr = JSONObject(text ?: "{}").optJSONArray("data") ?: JSONArray()
                    (0 until arr.length()).map { arr.getJSONObject(it).getString("id") }.sorted()
                }
        } catch (e: IOException) { throw mapIo(e) }
        catch (e: JSONException) { throw GroqException(AiError.Unknown, "Unreadable model list") }
    }

    private fun mapIo(e: IOException) = when (e) {
        is UnknownHostException, is ConnectException -> GroqException(AiError.NoInternet)
        is SocketTimeoutException -> GroqException(AiError.Unknown, "The request timed out")
        else -> GroqException(AiError.NoInternet)
    }

    private fun mapHttp(code: Int, body: String?): GroqException {
        val msg = try { JSONObject(body ?: "").getJSONObject("error").getString("message") } catch (e: Exception) { null }
        return when {
            code == 401 || code == 403 -> GroqException(AiError.InvalidKey)
            code == 429 -> GroqException(AiError.RateLimited)
            code == 404 || (code == 400 && msg?.contains("model", true) == true) -> GroqException(AiError.BadModel, msg)
            code >= 500 -> GroqException(AiError.Server)
            else -> GroqException(AiError.Unknown, msg ?: "HTTP $code")
        }
    }

    companion object { const val BASE = "https://api.groq.com/openai/v1" }
}
