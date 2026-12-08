package com.jarvis.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class SttError { NoSpeech, Permission, Network, Language, Busy, Unavailable, Unknown }

class SttException(val kind: SttError) : Exception(kind.name)

sealed class SttEvent {
    data class Partial(val text: String) : SttEvent()
    data class Final(val text: String) : SttEvent()
}

fun SttException.friendly(name: String): String = when (kind) {
    SttError.NoSpeech -> "$name, I didn't catch that. Tap the microphone and try again."
    SttError.Permission -> "$name, I need microphone permission to hear you. Please allow it in the app's settings."
    SttError.Network -> "$name, speech recognition needs a connection right now. Please check your internet."
    SttError.Language -> "$name, this device's speech recognizer doesn't support that language. Install it in your Google voice settings."
    SttError.Busy -> "$name, the speech recognizer is busy. Try again in a moment."
    SttError.Unavailable -> "$name, speech recognition isn't available on this device."
    SttError.Unknown -> "$name, I couldn't hear you properly. Please try again."
}

/**
 * Speech-to-text via Android's SpeechRecognizer (this is recognition, not voice generation).
 * Collect on the main thread. Cancelling the collector cancels recognition and releases the recognizer.
 */
class SpeechRecognitionService(private val ctx: Context) {
    fun isAvailable() = SpeechRecognizer.isRecognitionAvailable(ctx)

    fun listen(languageTag: String): Flow<SttEvent> = callbackFlow {
        val rec = SpeechRecognizer.createSpeechRecognizer(ctx)
        rec.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(b: Bundle?) { first(b)?.let { trySend(SttEvent.Partial(it)) } }
            override fun onResults(b: Bundle?) { trySend(SttEvent.Final(first(b).orEmpty())); close() }
            override fun onError(code: Int) { close(SttException(map(code))) }
        })
        rec.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        )
        awaitClose { rec.cancel(); rec.destroy() }
    }

    private fun first(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    private fun map(code: Int) = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SttError.NoSpeech
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SttError.Permission
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> SttError.Network
        12, 13 -> SttError.Language // ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE (API 31+)
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SttError.Busy
        else -> SttError.Unknown
    }
}
