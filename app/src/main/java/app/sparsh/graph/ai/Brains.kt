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

    private var ctx: android.content.Context? = null
    fun init(c: android.content.Context) { ctx = c.applicationContext }

    /** True when the phone has a working internet connection (Wi-Fi or mobile data). */
    fun online(): Boolean {
        val cm = ctx?.getSystemService(android.net.ConnectivityManager::class.java) ?: return true
        return runCatching {
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(true)
    }

    /** Why no answer came, in words a user can act on: Hindi, English. */
    fun whyNoAnswer(): Pair<String, String> = when {
        OnDeviceAI.nanoReady -> "जवाब नहीं मिला। फिर से पूछिए।" to "I could not answer that. Please ask again."
        !AppGraph.brain.active -> "ऑनलाइन AI बंद है। सेटिंग्स में चालू कीजिए।" to "The online AI is switched off. Turn it on in Settings to ask questions."
        CloudBrain.lastHttpCode == 429 -> "अभी बहुत सवाल आ गए हैं। कुछ सेकंड बाद फिर पूछिए।" to "Too many requests right now. Please ask again in a few seconds."
        CloudBrain.lastHttpCode == 402 -> "ऑनलाइन AI के क्रेडिट ख़त्म हो गए हैं।" to "The online AI has run out of credits."
        !online() -> "फ़ोन इंटरनेट से जुड़ा नहीं है। सवाल पूछने के लिए वाई-फ़ाई या मोबाइल डेटा चालू कीजिए।" to "Your phone is not connected to the internet. Turn on Wi-Fi or mobile data to ask questions."
        else -> "जवाब आने में देर हुई। फिर से पूछिए।" to "The answer took too long. Please ask again."
    }

    /** [allowCloud] false keeps the request on the phone: on-device model or nothing. */
    suspend fun text(system: String, user: String, allowCloud: Boolean = true): Reply? {
        OnDeviceAI.ask(system, user)?.takeIf { it.isNotBlank() }?.let { return Reply(it, "on-device ${OnDeviceAI.nanoModelName.ifBlank { "gemini-nano" }}") }
        val brain = AppGraph.brain
        if (!brain.active || !allowCloud || !online()) return null
        return runCatching { brain.chatOnce(system, user) }.getOrNull()?.let { Reply(it, "cloud ${brain.model}") }
    }

    /** A question about a picture. [jpeg] is only made if the cloud is needed. */
    suspend fun vision(system: String, question: String, image: Bitmap, jpeg: () -> String, history: List<Pair<String, String>> = emptyList()): Reply? {
        val withHistory = if (history.isEmpty()) question
            else history.joinToString("\n") { "Earlier question: ${it.first}\nEarlier answer: ${it.second}" } + "\nNew question: $question"
        OnDeviceAI.ask(system, withHistory, image, timeoutMs = 20_000)?.takeIf { it.isNotBlank() }
            ?.let { return Reply(it, "on-device ${OnDeviceAI.nanoModelName.ifBlank { "gemini-nano" }}") }
        val brain = AppGraph.brain
        if (!brain.active || !online()) return null
        return runCatching { brain.see(jpeg(), system, question, history) }.getOrNull()?.let { Reply(it, "cloud ${brain.model}") }
    }

    /**
     * A quick look at a picture, for live description and live questions: the on-device model when the phone has
     * one, else the fast cloud model, streamed sentence by sentence into [onSentence]. Falls back to the main cloud
     * model if the fast one fails. Returns the full reply, or null.
     */
    suspend fun visionFast(system: String, question: String, image: Bitmap, jpeg: () -> String, onSentence: (String) -> Unit): Reply? {
        OnDeviceAI.ask(system, question, image, timeoutMs = 8_000)?.takeIf { it.isNotBlank() }
            ?.let { onSentence(it); return Reply(it, "on-device ${OnDeviceAI.nanoModelName.ifBlank { "gemini-nano" }}") }
        val brain = AppGraph.brain
        if (!brain.active || !online()) return null
        val pic = jpeg()
        runCatching { brain.seeStreaming(pic, system, question, onSentence) }.getOrNull()?.takeIf { it.isNotBlank() }
            ?.let { return Reply(it, "cloud ${brain.fastModel}") }
        return runCatching { brain.see(pic, system, question) }.getOrNull()?.also(onSentence)?.let { Reply(it, "cloud ${brain.model}") }
    }

    /** A quick text answer: on-device model, else the fast cloud model. */
    suspend fun textFast(system: String, user: String): String? {
        OnDeviceAI.ask(system, user, timeoutMs = 3_000)?.takeIf { it.isNotBlank() }?.let { return it }
        val brain = AppGraph.brain
        if (!brain.active || !online()) return null
        return runCatching { brain.chatFast(system, user) }.getOrNull()
    }

    /** A quick JSON look at a picture (finding a thing): on-device model, else the fast cloud model. */
    suspend fun lookFast(system: String, image: Bitmap, jpeg: () -> String): String? {
        OnDeviceAI.ask(system, "Look at the photo.", image, timeoutMs = 5_000)?.takeIf { it.isNotBlank() }?.let { return it }
        val brain = AppGraph.brain
        if (!brain.active || !online()) return null
        return runCatching { brain.seeFast(jpeg(), system) }.getOrNull()
    }

    /** True when some AI can answer: on the phone, or in the cloud. */
    val any: Boolean get() = OnDeviceAI.nanoReady || AppGraph.brain.active
}
