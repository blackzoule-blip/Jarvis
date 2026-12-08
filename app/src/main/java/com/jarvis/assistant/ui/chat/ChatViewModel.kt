package com.jarvis.assistant.ui.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.ai.ActionParser
import com.jarvis.assistant.ai.AiError
import com.jarvis.assistant.ai.AssistantAction
import com.jarvis.assistant.automation.*
import com.jarvis.assistant.data.db.AppDatabase
import com.jarvis.assistant.data.db.ChatEntity
import com.jarvis.assistant.memory.MemoryService
import com.jarvis.assistant.data.deviceContext
import com.jarvis.assistant.reminders.ReminderService
import com.jarvis.assistant.weather.WeatherService
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.jarvis.assistant.ai.GroqAIService
import com.jarvis.assistant.ai.GroqException
import com.jarvis.assistant.ai.friendly
import com.jarvis.assistant.data.SettingsStore
import com.jarvis.assistant.domain.ChatMessage
import com.jarvis.assistant.domain.Role
import com.jarvis.assistant.ui.components.VoiceState
import com.jarvis.assistant.voice.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One assistant brain shared by Home (voice) and Chat (typing):
 * mic -> SpeechRecognizer -> Groq -> Fish Audio -> playback. History is in memory until Phase 6.
 */
class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val settings = SettingsStore.get(app)
    private val db = AppDatabase.get(app)
    private val memory = MemoryService(db, settings)
    private val ai = GroqAIService(settings, { app.deviceContext() + WeatherService.cacheLine() }, { memory.promptContext() })
    private val reminders = ReminderService(app, AppDatabase.get(app).reminders())
    private val automation = AndroidAutomationService(app)
    private val appRepo = AppRepository(app)
    private val contacts = ContactsRepository(app)
    private val fish = FishAudioService(settings)
    private val player = SpeechPlayer(app, fish, settings)
    private val stt = SpeechRecognitionService(app)

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _voice = MutableStateFlow(VoiceState.Idle)
    val voice: StateFlow<VoiceState> = _voice.asStateFlow()
    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial.asStateFlow()
    private val _note = MutableStateFlow<String?>(null)
    val note: StateFlow<String?> = _note.asStateFlow()

    private val _pending = MutableStateFlow<Pending?>(null)
    val pending: StateFlow<Pending?> = _pending.asStateFlow()

    private var job: Job? = null
    private var listenJob: Job? = null
    private var speakJob: Job? = null
    private var nextId = System.currentTimeMillis()

    init {
        viewModelScope.launch {
            if (settings.saveHistory) {
                val saved = db.chat().recent(200).reversed().map {
                    ChatMessage(it.id, if (it.role == "user") Role.USER else Role.ASSISTANT, it.text, it.isError)
                }
                _messages.update { saved + it }
            }
        }
    }

    private fun persist(msgs: List<ChatMessage>) {
        if (!settings.saveHistory) return
        val rows = msgs.filter { it.text.isNotBlank() }.map {
            ChatEntity(it.id, if (it.role == Role.USER) "user" else "assistant", it.text, it.isError, System.currentTimeMillis())
        }
        if (rows.isEmpty()) return
        viewModelScope.launch { db.chat().upsertAll(rows); db.chat().prune() }
    }
    private val name get() = settings.userName

    // ---------- text / AI ----------
    fun send(text: String, fromVoice: Boolean = false) {
        val t = text.trim()
        if (t.isEmpty() || _busy.value) return
        speakJob?.cancel()
        val user = ChatMessage(nextId++, Role.USER, t)
        val reply = ChatMessage(nextId++, Role.ASSISTANT, "")
        val history = _messages.value.filter { !it.isError && it.text.isNotBlank() }.takeLast(MAX_HISTORY) + user
        _messages.update { it + user + reply }
        _busy.value = true
        _note.value = null
        _voice.value = VoiceState.Processing
        job = viewModelScope.launch {
            try {
                val raw = StringBuilder()
                ai.stream(history).collect { chunk ->
                    raw.append(chunk)
                    val shown = ActionParser.visible(raw.toString())
                    _messages.update { l -> l.map { if (it.id == reply.id) it.copy(text = shown) else it } }
                }
                val answer = ActionParser.visible(raw.toString())
                val action = ActionParser.parse(raw.toString())
                when {
                    answer.isBlank() && action == null -> flagError("$name, I didn't get a response. Please try again.")
                    answer.isNotBlank() && settings.autoPlay -> speak(answer, fromVoice)
                    else -> _voice.value = VoiceState.Idle
                }
                action?.let { handleAction(it) }
            } catch (e: CancellationException) {
                if (_voice.value == VoiceState.Processing) _voice.value = VoiceState.Idle
                throw e
            } catch (e: GroqException) {
                val m = e.friendly(name); fail(reply.id, m); flagError(m)
            } catch (e: Exception) {
                val m = GroqException(AiError.Unknown, e.message).friendly(name); fail(reply.id, m); flagError(m)
            } finally {
                _busy.value = false
                _messages.update { l -> l.filterNot { it.id == reply.id && it.text.isBlank() && !it.isError } }
                persist(_messages.value.filter { it.id == user.id || it.id == reply.id })
            }
        }
    }

    fun stop() { job?.cancel() }

    fun clear() {
        job?.cancel(); listenJob?.cancel(); speakJob?.cancel()
        _messages.value = emptyList(); _voice.value = VoiceState.Idle
        viewModelScope.launch { db.chat().deleteAll() }
    }

    // ---------- voice output ----------
    private fun speak(text: String, fromVoice: Boolean) {
        if (!fish.isConfigured) {
            if (fromVoice) flagError(VoiceException(VoiceError.NoKey).friendly(name)) else _voice.value = VoiceState.Idle
            return
        }
        speakJob?.cancel()
        speakJob = viewModelScope.launch {
            try {
                player.speak(text) { _voice.value = VoiceState.Speaking }
                _voice.value = VoiceState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: VoiceException) {
                flagError(e.friendly(name))
            } catch (e: Exception) {
                flagError(VoiceException(VoiceError.Unknown, e.message).friendly(name))
            }
        }
    }

    fun stopSpeaking() { speakJob?.cancel(); _voice.value = VoiceState.Idle }

    // ---------- voice input ----------
    /** Mic tap: listen / cancel listening / cancel request / stop speaking, depending on state. */
    fun onMicTapped() {
        when (_voice.value) {
            VoiceState.Listening -> { listenJob?.cancel(); _partial.value = ""; _voice.value = VoiceState.Idle }
            VoiceState.Processing -> stop()
            VoiceState.Speaking -> stopSpeaking()
            else -> startListening()
        }
    }

    private fun startListening() {
        if (!stt.isAvailable()) { flagError(SttException(SttError.Unavailable).friendly(name)); return }
        job?.cancel(); speakJob?.cancel(); listenJob?.cancel()
        _partial.value = ""; _note.value = null; _voice.value = VoiceState.Listening
        listenJob = viewModelScope.launch {
            var heard = ""
            var failure: String? = null
            try {
                stt.listen(settings.recognitionTag).collect { ev ->
                    when (ev) {
                        is SttEvent.Partial -> _partial.value = ev.text
                        is SttEvent.Final -> heard = ev.text
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SttException) {
                failure = e.friendly(name)
            } catch (e: Exception) {
                failure = SttException(SttError.Unknown).friendly(name)
            }
            _partial.value = ""
            when {
                failure != null -> flagError(failure)
                heard.isBlank() -> flagError(SttException(SttError.NoSpeech).friendly(name))
                else -> send(heard, fromVoice = true)
            }
        }
    }

    fun permissionDenied() = flagError(SttException(SttError.Permission).friendly(name))

    // ---------- phone actions ----------
    private fun handleAction(a: AssistantAction) {
        when (a) {
            is AssistantAction.OpenApp -> viewModelScope.launch {
                val match = AppRepository.find(appRepo.list(), a.app)
                if (match != null && automation.launchPackage(match.pkg)) record("Open ${match.label}") else postAssistant("$name, I couldn't find an app called \"${a.app}\" on this phone.")
            }
            is AssistantAction.SettingsPage ->
                if (automation.openSettingsPage(a.page)) record("Open ${a.page} settings") else postAssistant("$name, I couldn't open those settings.")
            is AssistantAction.Reminder -> { record("Set a reminder"); scheduleReminder(a) }
            is AssistantAction.Remember -> _pending.value = Pending.ConfirmMemory(a.text, MemoryService.looksSensitive(a.text))
            is AssistantAction.Call -> { record("Make a call"); _pending.value = Pending.NeedPermission(ContactKind.CALL, a.contact, "") }
            is AssistantAction.Sms -> { record("Send a message"); _pending.value = Pending.NeedPermission(ContactKind.SMS, a.contact, a.body) }
        }
    }

    /** Only schedules after the time has been parsed and is in the future; the result is stated back to the user. */
    private fun scheduleReminder(a: AssistantAction.Reminder) = viewModelScope.launch {
        val at = runCatching { LocalDateTime.parse(a.time.trim()) }.getOrNull()
        val ms = at?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
        if (at == null || ms == null || ms <= System.currentTimeMillis()) {
            postAssistant("$name, I couldn't work out a valid future time for that reminder, so I haven't set it. Please tell me the date and time again.")
            return@launch
        }
        reminders.create(a.title, ms)
        val extra = when {
            !reminders.notificationsAllowed() -> " Notifications are off for this app, so I can't alert you. Please allow them in settings."
            !reminders.canScheduleExact() -> " Exact alarms aren't allowed, so it may arrive a few minutes late. You can allow them in the Reminders screen."
            else -> ""
        }
        postAssistant("Reminder set: \"${a.title}\" on ${at.format(DateTimeFormatter.ofPattern("EEE, MMM d 'at' h:mm a"))}.$extra")
    }

    fun onContactsPermission(granted: Boolean) {
        val p = _pending.value as? Pending.NeedPermission ?: return
        if (!granted) {
            _pending.value = null
            postAssistant("$name, I need access to your contacts to find them. You can allow it in the app's settings.")
            return
        }
        viewModelScope.launch {
            val matches = contacts.search(p.query)
            _pending.value = when {
                matches.isEmpty() -> { postAssistant("$name, I couldn't find a contact matching \"${p.query}\"."); null }
                matches.size == 1 -> Pending.Confirm(p.kind, matches[0], p.body)
                else -> Pending.Choose(p.kind, matches.take(6), p.body)
            }
        }
    }

    fun choose(c: Contact) {
        val p = _pending.value as? Pending.Choose ?: return
        _pending.value = Pending.Confirm(p.kind, c, p.body)
    }

    /** Only reached from the user's tap on the confirmation dialog. */
    fun confirm() {
        val p = _pending.value as? Pending.Confirm ?: return
        _pending.value = null
        val ok = if (p.kind == ContactKind.CALL) automation.dial(p.contact.number) else automation.composeSms(p.contact.number, p.body)
        if (!ok) postAssistant("$name, I couldn't open the ${if (p.kind == ContactKind.CALL) "dialer" else "messaging app"}.")
    }

    fun dismissPending() { _pending.value = null }

    /** Only reached from the user's tap on "Save" in the memory dialog. */
    fun confirmMemory() {
        val p = _pending.value as? Pending.ConfirmMemory ?: return
        _pending.value = null
        viewModelScope.launch { memory.add(p.text); postAssistant("Saved to memory: \"${p.text}\".") }
    }

    /** Records only the kind of command (never names or message text), and only if the user allows learning. */
    private fun record(key: String) { if (settings.learnCommands) viewModelScope.launch { memory.recordCommand(key) } }

    private fun postAssistant(text: String) {
        val m = ChatMessage(nextId++, Role.ASSISTANT, text)
        _messages.update { it + m }
        persist(listOf(m))
    }

    // ---------- helpers ----------
    private fun fail(id: Long, msg: String) =
        _messages.update { l -> l.map { if (it.id == id) it.copy(text = msg, isError = true) else it } }

    private fun flagError(msg: String) {
        _note.value = msg
        _voice.value = VoiceState.Error
        viewModelScope.launch { delay(5000); if (_voice.value == VoiceState.Error) _voice.value = VoiceState.Idle }
    }

    companion object { private const val MAX_HISTORY = 20 }
}

enum class ContactKind { CALL, SMS }

sealed class Pending {
    data class NeedPermission(val kind: ContactKind, val query: String, val body: String) : Pending()
    data class Choose(val kind: ContactKind, val matches: List<Contact>, val body: String) : Pending()
    data class Confirm(val kind: ContactKind, val contact: Contact, val body: String) : Pending()
    data class ConfirmMemory(val text: String, val sensitive: Boolean) : Pending()
}
