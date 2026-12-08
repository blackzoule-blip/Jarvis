package com.jarvis.assistant.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.jarvis.assistant.data.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Speaks text through any [VoiceProvider]. Sentence-sized chunks are synthesized one ahead of playback,
 * so long replies start quickly and play gapless-ish. Cancelling the calling coroutine stops audio at once.
 * Call from the main thread (MediaPlayer callbacks run on the creating thread's looper).
 */
class SpeechPlayer(private val ctx: Context, private val provider: VoiceProvider, private val settings: SettingsStore) {

    suspend fun speak(text: String, voiceId: String? = null, onFirstAudio: () -> Unit = {}) {
        val chunks = TextChunker.split(text.take(MAX_CHARS))
        if (chunks.isEmpty()) return
        coroutineScope {
            val files = Channel<File>(1)
            val producer = launch {
                try {
                    for (c in chunks) {
                        val bytes = provider.synthesize(c, voiceId)
                        val f = File(ctx.cacheDir, "tts_${System.nanoTime()}.mp3")
                        withContext(Dispatchers.IO) { f.writeBytes(bytes) }
                        files.send(f)
                    }
                    files.close()
                } catch (e: CancellationException) { throw e }
                catch (e: Throwable) { files.close(e) }
            }
            try {
                var first = true
                for (f in files) {
                    try { play(f, if (first) onFirstAudio else null); first = false } finally { f.delete() }
                }
            } finally {
                producer.cancel()
                files.cancel()
                ctx.cacheDir.listFiles { x -> x.name.startsWith("tts_") }?.forEach { it.delete() }
            }
        }
    }

    private suspend fun play(file: File, onStart: (() -> Unit)?) = suspendCancellableCoroutine<Unit> { cont ->
        val mp = MediaPlayer()
        cont.invokeOnCancellation { runCatching { mp.release() } }
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            mp.setDataSource(file.absolutePath)
            val v = settings.speechVolume
            mp.setVolume(v, v)
            mp.setOnPreparedListener { onStart?.invoke(); it.start() }
            mp.setOnCompletionListener { runCatching { it.release() }; if (cont.isActive) cont.resume(Unit) }
            mp.setOnErrorListener { p, _, _ ->
                runCatching { p.release() }
                if (cont.isActive) cont.resumeWithException(VoiceException(VoiceError.Playback))
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            runCatching { mp.release() }
            if (cont.isActive) cont.resumeWithException(VoiceException(VoiceError.Playback, e.message))
        }
    }

    companion object { private const val MAX_CHARS = 2500 } // caps cost/time for very long replies
}
