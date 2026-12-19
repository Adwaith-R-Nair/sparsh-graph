package app.sparsh.graph.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * One spoken question, heard with the phone's own speech recogniser. Call from the main thread.
 *
 * Many phones have the recogniser but not its Hindi language pack (error 13), and then it fails at once.
 * In that case [onResult] reports [Heard.NeedsFallback], the caller opens Google's voice typing window (which
 * works over the network), and a download of the pack is requested so the next question works on the phone.
 */
class VoiceInput(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    /** What came of one attempt. */
    sealed interface Heard {
        data class Text(val text: String) : Heard
        /** Nothing understood: silence or noise. */
        data object Nothing : Heard
        /** The recogniser cannot do this language here (or failed in a way a retry will not fix). */
        data class NeedsFallback(val code: Int) : Heard
    }

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context) || windowAvailable

    /** True when some app (normally Google) shows a voice typing window for ACTION_RECOGNIZE_SPEECH. */
    val windowAvailable: Boolean
        get() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null

    fun listen(hindi: Boolean, onListening: () -> Unit, onResult: (Heard) -> Unit) {
        cancel()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) { onResult(Heard.NeedsFallback(-1)); return }
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        var done = false
        fun finish(h: Heard) {
            if (done) return
            done = true
            cancel()
            onResult(h)
        }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onListening()
            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                finish(if (t.isNullOrEmpty()) Heard.Nothing else Heard.Text(t))
            }
            override fun onError(error: Int) {
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> finish(Heard.Nothing)
                    else -> {
                        if (error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE || error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED) {
                            requestLanguagePack(hindi)
                        }
                        finish(Heard.NeedsFallback(error))
                    }
                }
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(intent(hindi))
    }

    /** The same request, for Google's voice typing window, used when the recogniser above cannot help. */
    fun windowIntent(hindi: Boolean): Intent = intent(hindi).apply {
        putExtra(RecognizerIntent.EXTRA_PROMPT, if (hindi) "सवाल पूछिए" else "Ask your question")
    }

    private fun intent(hindi: Boolean) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        val lang = if (hindi) "hi-IN" else "en-IN"
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
    }

    /** Asks the recogniser to download the missing language, so later questions are heard on the phone itself. */
    private fun requestLanguagePack(hindi: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        try {
            val r = SpeechRecognizer.createSpeechRecognizer(context)
            r.triggerModelDownload(intent(hindi))
            r.destroy()
        } catch (e: Exception) { }
    }

    fun cancel() {
        recognizer?.let { try { it.cancel(); it.destroy() } catch (e: Exception) { } }
        recognizer = null
    }

    companion object {
        /** The text Google's voice typing window sent back, if any. */
        fun textFrom(data: Intent?): String? =
            data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }
}
