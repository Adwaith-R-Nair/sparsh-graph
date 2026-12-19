package app.sparsh.graph.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.sparsh.graph.AppGraph
import app.sparsh.graph.assistant.SparshAssistantService

/**
 * Debug builds only. `adb shell am broadcast -a app.sparsh.graph.debug.HEARD --es text "..." [--es to assistant]`
 * hands the sentence to the screen that is listening (graph or Lens), or to the phone assistant.
 */
class DebugHeardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val text = intent.getStringExtra("text") ?: return
        AppGraph.steps.add(android.os.SystemClock.uptimeMillis(), "debug", "heard (test hook)", text)
        if (intent.getStringExtra("to") == "assistant") SparshAssistantService.instance?.runRequest(text)
            ?: AppGraph.steps.add(android.os.SystemClock.uptimeMillis(), "debug", "assistant is not switched on")
        else AppGraph.debugHeard.tryEmit(text)
    }
}
