package app.sparsh.graph.core.aim

import kotlin.math.abs

/**
 * Live description for someone who cannot see: the camera keeps looking, and the scene is described only when it
 * has really changed and the phone has been held steady for a moment, never more often than every [minGapMs].
 * A description that says nearly the same as the last one is not spoken. Pure Kotlin, unit tested.
 */
class LiveNarrator(
    private val minGapMs: Long = 2500, private val steadyMs: Long = 450,
    private val changed: Float = 14f, private val still: Float = 6f) {

    private var described: IntArray? = null
    private var previous: IntArray? = null
    private var steadySince = 0L
    private var lastAt = -1_000_000L

    /** True when a description should be made now, from this frame. [sig] is a small grey copy of the frame. */
    fun onFrame(sig: IntArray, nowMs: Long, busy: Boolean): Boolean {
        val prev = previous; previous = sig
        if (prev == null || diff(prev, sig) > still) { steadySince = nowMs; return false }
        if (busy || nowMs - steadySince < steadyMs || nowMs - lastAt < minGapMs) return false
        val d = described
        return d == null || diff(d, sig) > changed
    }

    private var asked: IntArray? = null

    /** A description of the frame [sig] has been asked for. */
    fun asking(sig: IntArray) { asked = sig }

    /**
     * True when the camera now looks somewhere clearly different from the frame being described: what is being
     * said (or is still on its way) is about something no longer in front, so it should stop at once.
     */
    fun movedAway(sig: IntArray): Boolean = asked?.let { diff(it, sig) > changed * 1.4f } == true

    /** The frame [sig] was described (or tried) at [nowMs]. */
    fun done(sig: IntArray, nowMs: Long) { described = sig; lastAt = nowMs }

    /** Forget the last description, so the next steady frame is described again ("describe now"). */
    fun reset() { described = null; lastAt = -1_000_000L }

    companion object {
        /** Mean absolute difference of two grey copies, 0-255. */
        fun diff(a: IntArray, b: IntArray): Float {
            if (a.size != b.size || a.isEmpty()) return 255f
            var s = 0L
            for (i in a.indices) s += abs(a[i] - b[i])
            return s.toFloat() / a.size
        }

        /** True when two descriptions say nearly the same (most of their words in common). */
        fun similar(a: String, b: String): Boolean {
            fun words(s: String) = s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 2 }.toSet()
            val x = words(a); val y = words(b)
            if (x.isEmpty() || y.isEmpty()) return false
            return x.intersect(y).size.toFloat() / x.union(y).size >= 0.6f
        }

        /** Without the internet: what the phone itself can tell, from image labels and the text it read. */
        fun offline(labels: List<String>, text: String, hindi: Boolean): String {
            val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
            val read = words.take(14).joinToString(" ")
            val things = labels.take(3)
            return if (hindi) buildString {
                if (things.isNotEmpty()) append("शायद: ${things.joinToString(", ")}। ")
                if (read.isNotEmpty()) append("लिखा है: $read")
                if (isEmpty()) append("साफ़ कुछ समझ नहीं आया।")
            }.trim() else buildString {
                if (things.isNotEmpty()) append("Looks like: ${things.joinToString(", ")}. ")
                if (read.isNotEmpty()) append("It says: $read")
                if (isEmpty()) append("Nothing clear yet.")
            }.trim()
        }

        /** The instruction for a spoken question about what the camera sees. */
        fun askPrompt(hindi: Boolean, today: String): String = """
            You help a blind person in India who is pointing a phone camera and asking about what it sees. Today is $today.
            Answer the question in one or two short sentences, the answer first. Read text exactly when it matters.
            Say "expired" if an expiry date is before today. Never tell them to take or not take a medicine; for a
            medicine, say what it is and that a doctor or pharmacist should confirm. If you cannot tell from the
            picture, say so and say how to hold the phone (closer, more light, turn the pack over).
            Reply in ${if (hindi) "simple Hindi, in Devanagari script" else "simple English"}. Plain text, no lists.
        """.trimIndent()

        /** The instruction for the AI that describes what the camera sees. */
        fun prompt(hindi: Boolean, today: String, said: List<String>): String = """
            You are the eyes of a blind person in India who is pointing a phone camera. Today is $today.
            Say what is in front of the camera in ONE short sentence of at most 15 words, the most useful thing first,
            the way a calm, helpful friend would: the main object, a person (never guess who), a sign, a step or obstacle.
            Add a second short sentence only to read important text. Leave out small background things.
            Read short important text exactly: medicine names and strength, prices, bus or room numbers, expiry dates,
            warnings. Say "expired" if an expiry date is before today.
            Never tell them to take or not take a medicine; for a medicine, name it and its strength, and add that a
            doctor or pharmacist should confirm.
            Do not start with "I see" or "The image shows". Do not repeat what was already said.
            If the scene is the same as what was already said, reply with exactly: SAME
            ${if (said.isEmpty()) "" else "Already said: " + said.takeLast(3).joinToString(" | ")}
            Reply in ${if (hindi) "simple Hindi, in Devanagari script" else "simple English"}. Plain text, no lists.
        """.trimIndent()
    }
}
