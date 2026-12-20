package app.sparsh.graph.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.util.Base64
import app.sparsh.graph.BuildConfig
import app.sparsh.graph.core.speech.ScriptGuard
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicInteger

/**
 * A natural, human-sounding voice: an AI voice model reads our sentence aloud, streamed, so the first words are
 * heard about a second and a half after asking. Safe by design:
 *  - nothing is played until the voice's own transcript shows it is reading our words ([ScriptGuard]); if it drifts
 *    (answers a question instead of reading it), it is stopped and the phone's voice says the sentence instead;
 *  - if no sound comes within [FIRST_SOUND_MS], the phone's voice speaks instead;
 *  - sentences heard once are kept on the phone, so welcome lines and hints play instantly the next time.
 * Runs on one worker thread with a queue, like a speech engine: [say] with flush replaces what is playing.
 */
class CloudVoice(context: Context, private val fallback: (String) -> Unit, private val onIdle: () -> Unit) {

    private data class Job(val text: String, val gen: Int, val playIt: Boolean = true)

    private val queue = LinkedBlockingQueue<Job>()
    private val gen = AtomicInteger(0)
    private val cacheDir = File(context.cacheDir, "voice").apply { mkdirs() }
    @Volatile private var track: AudioTrack? = null
    @Volatile var voice: String = "coral"
    @Volatile var rate: Float = 1f
    @Volatile var busy = false; private set

    // The voice model is only on OpenRouter; with another service (Groq) the phone's own voice speaks.
    val configured: Boolean get() = BuildConfig.AI_BASE_URL.isNotBlank() && BuildConfig.AI_API_KEY.isNotBlank() && app.sparsh.graph.ai.CloudBrain.OPENROUTER

    init {
        Thread({ while (true) runCatching { work(queue.take()) } }, "sparsh-voice").apply { isDaemon = true; start() }
    }

    /** Speak [text]; [flush] stops what is playing and drops what is waiting. */
    fun say(text: String, flush: Boolean) {
        if (flush) stop()
        busy = true
        queue.put(Job(text, gen.get()))
    }

    /** True when [text] has been heard before and plays instantly from the phone. */
    fun cached(text: String): Boolean = File(cacheDir, key(text) + ".pcm").exists()

    /**
     * Prepares short, often-heard cues ("Left.", "Hold still.") in the natural voice ahead of time, on a separate
     * thread and without playing them, so they never have to fall back to the phone's voice: one voice throughout.
     */
    fun prepare(texts: List<String>) {
        Thread({
            for (t in texts) {
                if (cached(t)) continue
                runCatching { stream(Job(t, -1, playIt = false), File(cacheDir, key(t) + ".pcm")) }
            }
        }, "sparsh-voice-prepare").apply { isDaemon = true; priority = Thread.MIN_PRIORITY; start() }
    }

    fun stop() {
        gen.incrementAndGet()
        queue.clear()
        runCatching { track?.pause(); track?.flush() }
        busy = false
    }

    private fun work(job: Job) {
        if (job.gen != gen.get()) return
        val file = File(cacheDir, key(job.text) + ".pcm")
        android.util.Log.i("SparshVoice", "speak (${if (file.exists()) "cached" else "streamed"}): ${job.text.take(60)}")
        if (file.exists()) play(listOf(file.readBytes()), job) else stream(job, file)
        if (queue.isEmpty() && job.gen == gen.get()) { busy = false; onIdle() }
    }

    private fun key(text: String): String =
        MessageDigest.getInstance("SHA-1").digest("$voice|$text".toByteArray()).joinToString("") { "%02x".format(it) }

    private fun newTrack(): AudioTrack {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT) * 4)
            .build()
        // Speech speed from Settings, keeping the voice's pitch.
        runCatching { if (rate != 1f) t.playbackParams = PlaybackParams().setSpeed(rate).setPitch(1f) }
        t.play()
        return t
    }

    private fun play(chunks: List<ByteArray>, job: Job) {
        val t = newTrack(); track = t
        try {
            var frames = 0L
            for (c in chunks) { if (job.gen != gen.get()) return; t.write(c, 0, c.size); frames += c.size / 2 }
            writtenFrames[t] = frames
            drain(t, job)
        } finally { runCatching { t.stop(); t.release() }; writtenFrames.remove(t); if (track === t) track = null }
    }

    /** Waits until the last written sound has been heard (or a newer sentence takes over). */
    private fun drain(t: AudioTrack, job: Job) {
        val total = written(t)
        val deadline = System.currentTimeMillis() + 20_000
        while (job.gen == gen.get() && System.currentTimeMillis() < deadline) {
            if (t.playbackHeadPosition >= total) break
            Thread.sleep(40)
        }
    }
    private val writtenFrames = HashMap<AudioTrack, Long>()
    private fun written(t: AudioTrack): Long = writtenFrames[t] ?: 0L

    private fun stream(job: Job, cache: File) {
        val t0 = System.currentTimeMillis()
        val body = JSONObject()
            .put("model", MODEL).put("stream", true).put("temperature", 0)
            .put("modalities", JSONArray().put("text").put("audio"))
            .put("audio", JSONObject().put("voice", voice).put("format", "pcm16"))
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", SYSTEM))
                .put(JSONObject().put("role", "user").put("content", "Speak this script aloud exactly, and nothing else:\n\"\"\"\n${job.text}\n\"\"\"")))
        var ok = false
        var started = false
        val held = ArrayList<ByteArray>()
        val all = ByteArrayOutputStream()
        var t: AudioTrack? = null
        var frames = 0L
        var firstAt = 0L
        val heard = StringBuilder()
        try {
            val c = URL(BuildConfig.AI_BASE_URL.trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.connectTimeout = 3000; c.readTimeout = FIRST_SOUND_MS.toInt(); c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Authorization", "Bearer " + BuildConfig.AI_API_KEY)
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (c.responseCode !in 200..299) { c.errorStream?.close(); throw IllegalStateException("voice ${c.responseCode}") }
            c.inputStream.bufferedReader(Charsets.UTF_8).use { r ->
                while (true) {
                    if (job.playIt && job.gen != gen.get()) return
                    if (!started && System.currentTimeMillis() - t0 > FIRST_SOUND_MS) throw IllegalStateException("voice slow")
                    if (System.currentTimeMillis() - t0 > 25_000) break
                    val line = r.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.substring(5).trim()
                    if (data == "[DONE]") break
                    val a = runCatching { JSONObject(data).getJSONArray("choices").getJSONObject(0).optJSONObject("delta")?.optJSONObject("audio") }.getOrNull() ?: continue
                    a.optString("transcript").takeIf { it.isNotEmpty() }?.let { heard.append(it) }
                    a.optString("data").takeIf { it.isNotEmpty() }?.let { held += Base64.decode(it, Base64.DEFAULT) }
                    if (!ScriptGuard.onScript(job.text, heard.toString())) throw IllegalStateException("voice off script: $heard")
                    if (!started && ScriptGuard.canJudge(job.text, heard.toString())) { started = true; firstAt = System.currentTimeMillis(); if (job.playIt) { t = newTrack(); track = t } }
                    if (!job.playIt) { for (b in held) { all.write(b); frames += b.size / 2 }; held.clear(); continue }
                    val tr = t
                    if (started && tr != null && held.isNotEmpty()) {
                        for (b in held) { tr.write(b, 0, b.size); all.write(b); frames += b.size / 2 }
                        held.clear()
                    }
                    // The voice has said the whole sentence; some streams stay open a while after that.
                    if (started && heard.length >= job.text.length * 0.97 && held.isEmpty()) { /* keep reading audio until DONE */ }
                }
            }
            if (!job.playIt) {
                if (frames > 0 && ScriptGuard.onScript(job.text, heard.toString())) cache.writeBytes(all.toByteArray())
                return
            }
            val tr = t ?: newTrack().also { t = it; track = it }
            for (b in held) { tr.write(b, 0, b.size); all.write(b); frames += b.size / 2 }
            writtenFrames[tr] = frames
            drain(tr, job)
            ok = job.gen == gen.get() && frames > 0
            android.util.Log.i("SparshVoice", "natural voice: first sound after ${firstAt - t0} ms, ${frames / RATE.toFloat()} s of speech")
            if (ok && job.text.length <= 400) runCatching { cache.writeBytes(all.toByteArray()) }
        } catch (e: Exception) {
            android.util.Log.i("SparshVoice", "natural voice not used: ${e.message}")
        } finally {
            t?.let { tr -> runCatching { tr.stop(); tr.release() }; writtenFrames.remove(tr); if (track === tr) track = null }
        }
        // Nothing (or not all) was heard and this sentence is still wanted: the phone's own voice says it.
        if (job.playIt && !ok && !started && job.gen == gen.get()) fallback(job.text)
    }

    companion object {
        const val MODEL = "openai/gpt-audio-mini"
        const val RATE = 24_000
        const val FIRST_SOUND_MS = 3_500L
        /** The natural voices offered in Settings, in order. */
        val VOICES = listOf("coral", "sage", "ash", "verse")
        private const val SYSTEM = "You are a text-to-speech engine, not an assistant. You never answer, explain or add anything. " +
            "You only speak the given script aloud, word for word, in its own language, naturally and warmly, at a calm pace."
    }
}
