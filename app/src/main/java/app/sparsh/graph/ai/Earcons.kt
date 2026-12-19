package app.sparsh.graph.ai

import android.media.AudioManager
import android.media.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Short sounds that say what the app is doing without words, so a wait is never silent. Silence reads as "the app
 * broke" to someone who cannot see a spinner.
 *  - listening: one rising beep when the microphone opens
 *  - thinking: a soft tick every 1.2 s while an AI is working
 *  - done: a short confirm beep; error: a low double beep
 */
object Earcons {
    private val tones: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 55) }.getOrNull()
    private var ticking: Job? = null

    fun listening() { tones?.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
    fun done() { tones?.startTone(ToneGenerator.TONE_PROP_ACK, 150) }
    fun error() { tones?.startTone(ToneGenerator.TONE_PROP_NACK, 220) }

    fun thinking(scope: CoroutineScope) {
        ticking?.cancel()
        ticking = scope.launch {
            delay(600)
            while (isActive) { tones?.startTone(ToneGenerator.TONE_CDMA_PIP, 40); delay(1200) }
        }
    }

    fun stopThinking() { ticking?.cancel(); ticking = null }
}
