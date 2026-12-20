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

    /** The fast vision model for live description, or the main model. */
    val fastModel: String get() = BuildConfig.AI_FAST_MODEL.ifBlank { BuildConfig.AI_MODEL }

    /**
     * Opens the connection to the AI service ahead of time (DNS and the secure handshake cost about half a second
     * on mobile data); the next real request then reuses it. Safe to call often.
     */
    suspend fun warm() = withContext(Dispatchers.IO) {
        if (!configured) return@withContext
        runCatching {
            val c = URL(BuildConfig.AI_BASE_URL.trimEnd('/') + "/models").openConnection() as HttpURLConnection
            c.requestMethod = "HEAD"; c.connectTimeout = 4000; c.readTimeout = 4000
            c.setRequestProperty("Authorization", "Bearer " + BuildConfig.AI_API_KEY)
            c.responseCode; c.inputStream.close()
        }
    }

    /**
     * A question about one picture, answered by the fast model and streamed: [onSentence] gets each whole sentence
     * the moment it is complete, so speech starts after the first sentence instead of after the whole reply.
     * Returns the full reply, or throws.
     */
    suspend fun seeStreaming(jpegBase64: String, system: String, question: String, onSentence: (String) -> Unit): String = withContext(Dispatchers.IO) {
        val content = JSONArray()
            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$jpegBase64")))
            .put(JSONObject().put("type", "text").put("text", question))
        val body = JSONObject()
            .put("model", fastModel)
            .put("temperature", 0.2)
            .put("max_tokens", 90)
            .put("stream", true)
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", system)).put(JSONObject().put("role", "user").put("content", content)))
        // Live description needs no hidden reasoning: it only slows the first word.
        if (OPENROUTER) body.put("reasoning", if (fastModel == BuildConfig.AI_MODEL) JSONObject().put("effort", "low") else JSONObject().put("enabled", false))
        val c = open(body, 15_000)
        val code = c.responseCode
        if (code !in 200..299) lastHttpCode = code
        if (code !in 200..299) { c.errorStream?.close(); throw IllegalStateException("AI service answered $code") }
        val full = StringBuilder()
        val cut = app.sparsh.graph.core.ai.Sentences()
        c.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                if (!line.startsWith("data:")) continue
                val data = line.substring(5).trim()
                if (data == "[DONE]") break
                val delta = runCatching { JSONObject(data).getJSONArray("choices").getJSONObject(0).optJSONObject("delta")?.optString("content").orEmpty() }.getOrDefault("")
                if (delta.isEmpty()) continue
                full.append(delta)
                cut.add(delta).forEach(onSentence)
            }
        }
        cut.finish()?.let(onSentence)
        full.toString()
    }

    /** A short text answer from the fast model (understanding what the user said); no hidden reasoning. */
    suspend fun chatFast(system: String, user: String, maxTokens: Int = 60): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("model", fastModel).put("temperature", 0).put("max_tokens", maxTokens)
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", system)).put(JSONObject().put("role", "user").put("content", user)))
        if (OPENROUTER) body.put("reasoning", if (fastModel == BuildConfig.AI_MODEL) JSONObject().put("effort", "low") else JSONObject().put("enabled", false))
        val c = open(body, 6_000)
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) lastHttpCode = code
        if (code !in 200..299) throw IllegalStateException("AI service answered $code")
        JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    /** A short answer about one picture from the fast model, not streamed (for replies that are JSON). */
    suspend fun seeFast(jpegBase64: String, system: String, maxTokens: Int = 80): String = withContext(Dispatchers.IO) {
        val content = JSONArray().put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$jpegBase64")))
        val body = JSONObject().put("model", fastModel).put("temperature", 0).put("max_tokens", maxTokens)
            .put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", system)).put(JSONObject().put("role", "user").put("content", content)))
        if (OPENROUTER) body.put("reasoning", if (fastModel == BuildConfig.AI_MODEL) JSONObject().put("effort", "low") else JSONObject().put("enabled", false))
        val c = open(body, 8_000)
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) lastHttpCode = code
        if (code !in 200..299) throw IllegalStateException("AI service answered $code")
        JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    private fun open(body: JSONObject, timeoutMs: Int): HttpURLConnection {
        val c = URL(BuildConfig.AI_BASE_URL.trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 6000
        c.readTimeout = timeoutMs
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.setRequestProperty("Authorization", "Bearer " + BuildConfig.AI_API_KEY)
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        return c
    }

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
            .put("messages", messages)
        // "reasoning" is OpenRouter's setting; other OpenAI-compatible services (Groq) reject unknown fields.
        if (OPENROUTER) body.put("reasoning", JSONObject().put("effort", "low"))
        // No disconnect(): reading the reply to the end hands the connection back for the next request to reuse.
        val c = open(body, timeoutMs)
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) lastHttpCode = code
        if (code !in 200..299) throw IllegalStateException("AI service answered $code")
        JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    companion object {
        private const val KEY_ALLOWED = "cloud_allowed"
        /** True when the service is OpenRouter (or Reskilll's gateway to it), which takes its own extra settings. */
        /** The last error the AI service answered with (402 out of credits, 429 too many requests), or 0. */
        @Volatile var lastHttpCode: Int = 0
        val OPENROUTER: Boolean = BuildConfig.AI_BASE_URL.contains("openrouter.ai") || BuildConfig.AI_BASE_URL.contains("reskilll.com")
    }
}
