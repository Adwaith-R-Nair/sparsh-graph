package app.sparsh.graph.ai

import android.graphics.Bitmap
import app.sparsh.graph.AppGraph

/**
 * One way to ask an AI, in a fixed order: Gemini Nano on the phone first (private, free, works offline), then the
 * cloud model if the user allows it and the phone is online. Returns the reply and which one gave it, for the step
 * log ("on-device gemini-nano" or "cloud <model>"), or null so the caller uses the app's own rules.
 */
object Brains {

    data class Reply(val text: String, val who: String)

    /** [allowCloud] false keeps the request on the phone: on-device model or nothing. */
    suspend fun text(system: String, user: String, allowCloud: Boolean = true): Reply? {
        OnDeviceAI.ask(system, user)?.takeIf { it.isNotBlank() }?.let { return Reply(it, "on-device ${OnDeviceAI.nanoModelName.ifBlank { "gemini-nano" }}") }
        val brain = AppGraph.brain
        if (!brain.active || !allowCloud) return null
        return runCatching { brain.chatOnce(system, user) }.getOrNull()?.let { Reply(it, "cloud ${brain.model}") }
    }

    /** A question about a picture. [jpeg] is only made if the cloud is needed. */
    suspend fun vision(system: String, question: String, image: Bitmap, jpeg: () -> String, history: List<Pair<String, String>> = emptyList()): Reply? {
        val withHistory = if (history.isEmpty()) question
            else history.joinToString("\n") { "Earlier question: ${it.first}\nEarlier answer: ${it.second}" } + "\nNew question: $question"
        OnDeviceAI.ask(system, withHistory, image, timeoutMs = 20_000)?.takeIf { it.isNotBlank() }
            ?.let { return Reply(it, "on-device ${OnDeviceAI.nanoModelName.ifBlank { "gemini-nano" }}") }
        val brain = AppGraph.brain
        if (!brain.active) return null
        return runCatching { brain.see(jpeg(), system, question, history) }.getOrNull()?.let { Reply(it, "cloud ${brain.model}") }
    }

    /** True when some AI can answer: on the phone, or in the cloud. */
    val any: Boolean get() = OnDeviceAI.nanoReady || AppGraph.brain.active
}
