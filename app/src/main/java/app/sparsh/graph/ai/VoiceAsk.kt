package app.sparsh.graph.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * One spoken question, start to end: the microphone permission, the phone's recogniser, and Google's voice
 * window when the recogniser lacks the language. Used by Lens and the phone assistant.
 */
class VoiceAsker internal constructor(private val start: () -> Unit, private val stop: () -> Unit, private val isListening: () -> Boolean) {
    val listening: Boolean get() = isListening()
    fun ask() = start()
    fun cancel() = stop()
}

/** Problems a voice question can end in, for the caller to say aloud. */
enum class VoiceProblem { NOTHING_HEARD, MIC_REFUSED, NO_RECOGNISER }

@Composable
fun rememberVoiceAsker(hindi: () -> Boolean, onHeard: (String) -> Unit, onProblem: (VoiceProblem) -> Unit): VoiceAsker {
    val context = LocalContext.current
    // The newest callbacks, so a remembered asker never calls code from an older composition.
    val heardNow by rememberUpdatedState(onHeard)
    val problemNow by rememberUpdatedState(onProblem)
    val hindiNow by rememberUpdatedState(hindi)
    val voice = remember { VoiceInput(context) }
    var listening by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { voice.cancel() } }
    val window = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        listening = false
        val t = VoiceInput.textFrom(r.data)
        if (t == null) problemNow(VoiceProblem.NOTHING_HEARD) else heardNow(t)
    }
    fun listen() {
        listening = true
        voice.listen(hindiNow(), onListening = {}, onResult = { h ->
            when (h) {
                is VoiceInput.Heard.Text -> { listening = false; heardNow(h.text) }
                VoiceInput.Heard.Nothing -> { listening = false; problemNow(VoiceProblem.NOTHING_HEARD) }
                is VoiceInput.Heard.NeedsFallback -> {
                    if (voice.windowAvailable) {
                        try { window.launch(voice.windowIntent(hindiNow())) } catch (e: Exception) { listening = false; problemNow(VoiceProblem.NO_RECOGNISER) }
                    } else { listening = false; problemNow(VoiceProblem.NO_RECOGNISER) }
                }
            }
        })
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) listen() else problemNow(VoiceProblem.MIC_REFUSED)
    }
    return remember {
        VoiceAsker(
            start = {
                if (!voice.available) problemNow(VoiceProblem.NO_RECOGNISER)
                else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
                else permission.launch(Manifest.permission.RECORD_AUDIO)
            },
            stop = { voice.cancel(); listening = false },
            isListening = { listening })
    }
}
