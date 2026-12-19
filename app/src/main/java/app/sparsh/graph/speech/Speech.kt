package app.sparsh.graph.speech

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface SpeechOut {
    /** True when a Hindi voice that needs no network was found on this phone. */
    val hindiOffline: Boolean
    val speaking: StateFlow<Boolean>
    fun speak(hi: String, en: String, interrupt: Boolean = true)
    fun stop()
}

/**
 * The phone's own text to speech. Speaks Hindi when an installed, offline Hindi voice exists,
 * otherwise the English sentence, so the app never needs the network to talk.
 */
class TtsSpeechOut(context: Context) : SpeechOut {
    private val access = context.applicationContext.getSystemService(Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
    private val appContext = context.applicationContext
    private val _speaking = MutableStateFlow(false)
    override val speaking: StateFlow<Boolean> = _speaking
    private val _hindiFound = MutableStateFlow(false)
    /** Turns true when the engine has started and an offline Hindi voice exists, so a screen can follow it. */
    val hindiFound: StateFlow<Boolean> = _hindiFound
    override val hindiOffline: Boolean get() = _hindiFound.value

    private val _problem = MutableStateFlow<String?>(null)
    /** Set when the phone cannot speak at all, so a screen can say so in text. */
    val problem: StateFlow<String?> = _problem

    @Volatile private var ready = false
    private var hindiVoice: Voice? = null
    private var englishVoice: Voice? = null
    private var pending: Pair<String, String>? = null
    private var counter = 0
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    private val settings = context.applicationContext.getSharedPreferences("speech", Context.MODE_PRIVATE)
    private val _english = MutableStateFlow(settings.getBoolean(KEY_ENGLISH, false))
    /** English even when a Hindi voice exists. Kept on the phone, so it survives Android ending the app. */
    val english: StateFlow<Boolean> = _english
    /** Set by the home screen switch. */
    var preferEnglish: Boolean
        get() = _english.value
        set(value) { _english.value = value; settings.edit().putBoolean(KEY_ENGLISH, value).apply() }
    /** True when answers are spoken in Hindi right now. */
    val speaksHindi: Boolean get() = hindiVoice != null && !preferEnglish

    private val _rate = MutableStateFlow(settings.getFloat(KEY_RATE, 1.0f))
    /** Speech speed: 0.8 slow, 1.0 normal, 1.4 fast, 1.8 very fast. Screen-reader users often listen fast. */
    val rate: StateFlow<Float> = _rate
    fun setRate(r: Float) { _rate.value = r; settings.edit().putFloat(KEY_RATE, r).apply(); if (ready) tts.setSpeechRate(r) }

    /** True while TalkBack's touch exploration is on: then sentences go through TalkBack, in its voice and speed. */
    val screenReaderOn: Boolean get() = access?.isTouchExplorationEnabled == true
    @Volatile private var lastId = ""
    private val lines = ArrayList<String>()

    /** One line per finding, for the Diagnostics screen. */
    val report: List<String> get() = synchronized(lines) { lines.toList() }

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status -> onInit(status) }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            note("Text to speech failed to start (status $status)")
            _problem.value = "Speech is not available on this phone. Install a text to speech engine."
            return
        }
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        val voices: Set<Voice> = try { tts.voices ?: emptySet() } catch (e: Exception) { emptySet() }
        fun installed(v: Voice) = v.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        fun best(lang: String): Voice? = voices
            .filter { it.locale.language == lang && installed(it) && !it.isNetworkConnectionRequired }
            .maxWithOrNull(compareBy<Voice> { if (it.locale.country == "IN") 1 else 0 }.thenBy { it.quality })
        hindiVoice = best("hi")
        englishVoice = best("en")
        _hindiFound.value = hindiVoice != null
        val hiAll = voices.count { it.locale.language == "hi" }
        note("TTS engine: ${tts.defaultEngine}; voices: ${voices.size}; Hindi voices: $hiAll")
        note(if (hindiOffline) "Offline Hindi voice: ${hindiVoice?.name}" else "No offline Hindi voice: speaking English")
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            // Callbacks arrive on another thread, so a late one for a sentence that was already stopped is ignored.
            override fun onStart(utteranceId: String?) { main.post { if (utteranceId == lastId) _speaking.value = true } }
            override fun onDone(utteranceId: String?) { main.post { if (utteranceId == lastId) _speaking.value = false } }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { main.post { if (utteranceId == lastId) _speaking.value = false } }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { main.post { if (utteranceId == lastId) _speaking.value = false } }
        })
        tts.setSpeechRate(_rate.value)
        ready = true
        pending?.let { speak(it.first, it.second) }
        pending = null
    }

    @Volatile private var lastHi = ""
    @Volatile private var lastEn = ""

    override fun speak(hi: String, en: String, interrupt: Boolean) {
        if (en.isNotBlank() || hi.isNotBlank()) { lastHi = hi; lastEn = en }
        speakNow(hi, en, interrupt, attempt = 0)
    }

    /** Says the last sentence again: "what did it say?" is the question users ask most. */
    fun repeatLast(): Boolean {
        if (lastEn.isBlank() && lastHi.isBlank()) return false
        speakNow(lastHi, lastEn, true, attempt = 0)
        return true
    }

    private fun speakNow(hi: String, en: String, interrupt: Boolean, attempt: Int) {
        val useHindiText = !preferEnglish && hi.isNotBlank() && (hindiVoice != null || !ready)
        if (screenReaderOn && attempt == 0) {
            // TalkBack is talking already: a second voice on top of it is the worst thing for a blind user.
            // The sentence goes to TalkBack, which reads it in the user's own voice and speed.
            val text = if (useHindiText) hi else en
            if (text.isBlank()) return
            announce(text)
            return
        }
        if (!ready) { pending = hi to en; return }
        val useHindi = hindiVoice != null && !preferEnglish && hi.isNotBlank()
        val text = if (useHindi) hi else en
        if (text.isBlank()) return
        if (useHindi) tts.voice = hindiVoice
        else if (englishVoice != null) tts.voice = englishVoice
        else tts.language = Locale.US
        val id = "u" + (++counter)
        lastId = id
        // True from now, not from the engine's later callback, so nothing else starts in the gap.
        _speaking.value = true
        val ok = tts.speak(text, if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        if (ok != TextToSpeech.SUCCESS) {
            _speaking.value = false
            // Android restarts a speech engine it has stopped (seen on a low memory device: "Disconnected from
            // TTS engine", then bound again within a second). The sentence is tried again a few times before the
            // screen reports a problem; a newer sentence replaces it.
            if (attempt < RETRIES) main.postDelayed({ if (lastId == id) speakNow(hi, en, interrupt, attempt + 1) }, RETRY_MS * (attempt + 1))
            else _problem.value = "Speech is not working. Close the app and open it again."
            return
        }
        if (_problem.value != null) _problem.value = null
        // An engine that never calls back must not leave the tone ducked and the guidance muted for ever.
        main.postDelayed({ if (lastId == id) _speaking.value = false }, 3000L + 110L * text.length)
    }

    @Suppress("DEPRECATION")
    private fun announce(text: String) {
        val am = access ?: return
        if (!am.isEnabled) return
        val e = android.view.accessibility.AccessibilityEvent.obtain(android.view.accessibility.AccessibilityEvent.TYPE_ANNOUNCEMENT)
        e.className = javaClass.name
        e.packageName = appContext.packageName
        e.text.add(text)
        am.sendAccessibilityEvent(e)
        // A short pause stands in for "speaking", so the tone ducks and guidance waits as it would for our own voice.
        _speaking.value = true
        val id = "a" + (++counter); lastId = id
        main.postDelayed({ if (lastId == id) _speaking.value = false }, 600L + 60L * text.length)
    }

    override fun stop() {
        pending = null
        lastId = ""          // also drops a sentence that is waiting to be tried again
        if (ready) tts.stop()
        _speaking.value = false
    }

    fun shutdown() { ready = false; tts.shutdown() }

    private companion object {
        const val KEY_RATE = "rate"
        const val KEY_ENGLISH = "english"
        const val RETRIES = 3
        const val RETRY_MS = 600L
    }

    private fun note(s: String) { synchronized(lines) { lines += s } }
}
