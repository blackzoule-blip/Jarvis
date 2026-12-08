package com.jarvis.assistant.voice

enum class VoiceError { NoKey, InvalidKey, NoCredit, RateLimited, BadRequest, NoInternet, Server, Playback, Unknown }

class VoiceException(val error: VoiceError, val detail: String? = null) : Exception(detail)

fun VoiceException.friendly(name: String): String = when (error) {
    VoiceError.NoKey -> "$name, my voice isn't configured yet. Add your Fish Audio key in voice settings."
    VoiceError.InvalidKey -> "$name, Fish Audio rejected my API key. Please check it in voice settings."
    VoiceError.NoCredit -> "$name, my Fish Audio account is out of credit."
    VoiceError.RateLimited -> "$name, I've hit my voice usage limit for the moment. Try again shortly."
    VoiceError.BadRequest -> "$name, Fish Audio couldn't use that voice or model. Check the voice ID and model in voice settings." + (detail?.let { " ($it)" } ?: "")
    VoiceError.NoInternet -> "$name, I can't reach my voice system. Please check your internet connection."
    VoiceError.Server -> "$name, the voice service is having trouble. Please try again shortly."
    VoiceError.Playback -> "$name, I couldn't play the audio."
    VoiceError.Unknown -> "$name, something went wrong with my voice." + (detail?.let { " ($it)" } ?: "")
}

data class VoiceInfo(val id: String, val title: String)

/** Provider-independent TTS contract: another engine can be added by implementing this. */
interface VoiceProvider {
    val isConfigured: Boolean
    /** Returns encoded audio (mp3) for [text]. [voiceId] overrides the saved voice. */
    suspend fun synthesize(text: String, voiceId: String? = null): ByteArray
}
