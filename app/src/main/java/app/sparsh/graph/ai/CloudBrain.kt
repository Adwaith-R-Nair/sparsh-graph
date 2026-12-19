package app.sparsh.graph.ai

import android.content.Context
import app.sparsh.graph.BuildConfig
import app.sparsh.graph.core.ai.Agent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The cloud AI: any service that speaks the OpenAI chat-completions format (the organisers' credits gateway,
 * OpenRouter, Gemini's OpenAI endpoint and others). Set in local.properties, which git ignores:
 *
 *     ai.baseUrl=https://.../v1
 *     ai.model=<model name>
 *     ai.apiKey=<key>
 *
 * Only the question and the facts the app worked out are sent: never the photo, never a name.
 * When it is not set up, switched off, offline or slow, the app answers with [app.sparsh.graph.core.ai.PhraseRouter].
 */
class CloudBrain(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ai", Context.MODE_PRIVATE)

    /** True when a service is set up in the build. */
    val configured: Boolean = BuildConfig.AI_BASE_URL.isNotBlank() && BuildConfig.AI_MODEL.isNotBlank() && BuildConfig.AI_API_KEY.isNotBlank()

    /** The user's own switch: questions go to the internet only while this is on. */
    var allowed: Boolean
        get() = prefs.getBoolean(KEY_ALLOWED, true)
        set(v) { prefs.edit().putBoolean(KEY_ALLOWED, v).apply() }

    val active: Boolean get() = configured && allowed

    val model: String get() = BuildConfig.AI_MODEL

    /** The raw reply text, or throws. Runs on the IO dispatcher. */
    suspend fun ask(facts: String, question: String, history: List<Agent.Turn>): String =
        chat(JSONArray()
            .put(JSONObject().put("role", "system").put("content", Agent.systemPrompt()))
            .put(JSONObject().put("role", "user").put("content", Agent.userPrompt(facts, question, history))), maxTokens = 900)

    /** One system instruction and one user message; used by the phone assistant. */
    suspend fun chatOnce(system: String, user: String): String =
        chat(JSONArray()
            .put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", user)), maxTokens = 900)

    /**
     * Sparsh Lens: one photo and an instruction, with earlier questions about the same photo. [jpegBase64] is the
     * photo, already made small. Only used when the user opens Lens; the graph photos never come here.
     */
    suspend fun see(jpegBase64: String, system: String, question: String, history: List<Pair<String, String>> = emptyList()): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", system))
        // The photo once, then the earlier questions and answers in order, then the new question.
        val content = JSONArray()
            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$jpegBase64")))
            .put(JSONObject().put("type", "text").put("text", "This is the photo the user took."))
        messages.put(JSONObject().put("role", "user").put("content", content))
        history.forEach { (q, a) ->
            messages.put(JSONObject().put("role", "user").put("content", q))
            messages.put(JSONObject().put("role", "assistant").put("content", a))
        }
        messages.put(JSONObject().put("role", "user").put("content", question))
        return chat(messages, maxTokens = 2000, timeoutMs = 30_000)
    }

    private suspend fun chat(messages: JSONArray, maxTokens: Int, timeoutMs: Int = 12_000): String = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("model", BuildConfig.AI_MODEL)
            .put("temperature", 0.2)
            // The model may spend part of this on hidden reasoning before it writes; too small a limit cuts the
            // JSON off halfway (seen on 19 December 2026). Low effort keeps replies quick and cheap.
            .put("max_tokens", maxTokens)
            .put("reasoning", JSONObject().put("effort", "low"))
            .put("messages", messages)
        val url = URL(BuildConfig.AI_BASE_URL.trimEnd('/') + "/chat/completions")
        val c = url.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 6000
            c.readTimeout = timeoutMs
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Authorization", "Bearer " + BuildConfig.AI_API_KEY)
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("AI service answered $code")
            JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
        } finally { c.disconnect() }
    }

    private companion object { const val KEY_ALLOWED = "cloud_allowed" }
}
