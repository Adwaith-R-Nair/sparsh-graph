package app.sparsh.graph.speech

import android.view.KeyEvent
import app.sparsh.graph.AppGraph

/**
 * Two hardware-key shortcuts, so nobody is stuck: press volume-up twice quickly to hear the last sentence again,
 * hold volume-down to stop speaking. Single presses still change the volume as usual. Used by the app's screens and,
 * when it is on, by the phone assistant in every app.
 */
object SpeechKeys {
    private var lastUpMs = 0L

    /** True when the event was used and should not change the volume. */
    fun handle(e: KeyEvent): Boolean {
        when (e.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
                if (e.eventTime - lastUpMs < 450) { lastUpMs = 0; android.util.Log.i("SparshSteps", "keys: repeat last sentence"); return AppGraph.speech.repeatLast() }
                lastUpMs = e.eventTime
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> if (e.action == KeyEvent.ACTION_DOWN && e.isLongPress) {
                android.util.Log.i("SparshSteps", "keys: stop speaking")
                AppGraph.speech.stop()
                AppGraph.speech.speak("रुक गया।", "Stopped.")
                return true
            }
        }
        return false
    }
}
