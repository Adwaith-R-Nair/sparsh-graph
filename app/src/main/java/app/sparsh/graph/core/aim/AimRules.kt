package app.sparsh.graph.core.aim

/**
 * Spoken aiming for someone who cannot see the camera preview: from a small grey copy of each camera frame, find
 * where the dark ink is (a graph, a diagram, writing) and say one thing to do: move left, closer, hold still.
 * When the ink is fully inside the frame, big enough and sharp for a moment, the photo is taken by itself.
 * Pure Kotlin on a grey pixel array, so it is unit tested.
 */
object AimRules {

    enum class Cue { NOTHING, TOO_DARK, MOVE_LEFT, MOVE_RIGHT, MOVE_UP, MOVE_DOWN, CLOSER, FURTHER, HOLD_STILL, READY }

    data class Look(val cue: Cue, val inkLeft: Float, val inkTop: Float, val inkRight: Float, val inkBottom: Float, val brightness: Int, val sharpness: Float)

    /**
     * [grey] is w*h luminance values (0-255), row by row. Ink is pixels clearly darker than their neighbourhood
     * mean; the box around the ink decides the cue. [minSharpness] is the edge strength below which the frame is
     * blurred by a moving hand.
     */
    fun look(grey: IntArray, w: Int, h: Int, minSharpness: Float = 6f): Look {
        var sum = 0L
        for (v in grey) sum += v
        val mean = (sum / grey.size).toInt()
        if (mean < 45) return Look(Cue.TOO_DARK, 0f, 0f, 0f, 0f, mean, 0f)
        // Ink: darker than the frame's mean by a margin. Count per column and row, then trim stray specks (2 percent).
        val thr = mean - maxOf(30, mean / 4)
        val col = IntArray(w); val row = IntArray(h)
        var ink = 0
        var edges = 0f
        for (y in 0 until h) for (x in 0 until w) {
            val v = grey[y * w + x]
            if (v < thr) { col[x]++; row[y]++; ink++ }
            if (x > 0) edges += kotlin.math.abs(v - grey[y * w + x - 1])
        }
        val sharp = edges / (w * h)
        if (ink < grey.size / 400) return Look(Cue.NOTHING, 0f, 0f, 0f, 0f, mean, sharp)
        fun span(a: IntArray): Pair<Int, Int> {
            val total = a.sum(); val cut = total / 50
            var acc = 0; var lo = 0
            while (lo < a.size - 1 && acc + a[lo] <= cut) { acc += a[lo]; lo++ }
            acc = 0; var hi = a.size - 1
            while (hi > lo && acc + a[hi] <= cut) { acc += a[hi]; hi-- }
            return lo to hi
        }
        val (x0, x1) = span(col); val (y0, y1) = span(row)
        val l = x0.toFloat() / w; val r = (x1 + 1).toFloat() / w; val t = y0.toFloat() / h; val b = (y1 + 1).toFloat() / h
        val edge = 0.03f
        val atL = l <= edge; val atR = r >= 1 - edge; val atT = t <= edge; val atB = b >= 1 - edge
        val cue = when {
            atL && atR && atT && atB -> Cue.FURTHER
            atL && !atR -> Cue.MOVE_LEFT
            atR && !atL -> Cue.MOVE_RIGHT
            atT && !atB -> Cue.MOVE_UP
            atB && !atT -> Cue.MOVE_DOWN
            (atL && atR) || (atT && atB) -> Cue.FURTHER
            r - l < 0.45f && b - t < 0.45f -> Cue.CLOSER
            sharp < minSharpness -> Cue.HOLD_STILL
            else -> Cue.READY
        }
        return Look(cue, l, t, r, b, mean, sharp)
    }

    /** What to say for a cue, Hindi then English. */
    fun words(c: Cue): Pair<String, String> = when (c) {
        Cue.NOTHING -> "बोर्ड या काग़ज़ की ओर फ़ोन कीजिए।" to "Point the phone at the board or the paper."
        Cue.TOO_DARK -> "बहुत अँधेरा है। रोशनी की ओर जाइए।" to "Too dark. Move towards the light."
        Cue.MOVE_LEFT -> "थोड़ा बाएँ।" to "Move left."
        Cue.MOVE_RIGHT -> "थोड़ा दाएँ।" to "Move right."
        Cue.MOVE_UP -> "थोड़ा ऊपर।" to "Move up."
        Cue.MOVE_DOWN -> "थोड़ा नीचे।" to "Move down."
        Cue.CLOSER -> "पास लाइए।" to "Closer."
        Cue.FURTHER -> "थोड़ा पीछे।" to "Move back a little."
        Cue.HOLD_STILL -> "स्थिर रखिए।" to "Hold still."
        Cue.READY -> "बढ़िया, स्थिर रखिए।" to "Good. Hold still."
    }
}
