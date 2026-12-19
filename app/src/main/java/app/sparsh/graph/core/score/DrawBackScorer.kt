package app.sparsh.graph.core.score

import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import sparsh.curve.CurveMath
import sparsh.curve.Pt

data class DrawBackResult(
    val complete: Boolean, val score: Int, val coverage: Float,
    val offsetY: Float, val largestMiss: Float,
    val feedbackHi: String, val feedbackEn: String)

/** A prototype shape-similarity measure for the draw-back step. Not an assessment. */
object DrawBackScorer {
    /** Only a guard against a stray touch: a quick, confident stroke can arrive as very few points. */
    const val MIN_SAMPLES = 4
    const val MIN_COVERAGE = 0.6f
    const val OFFSET_SPOKEN_ABOVE = 0.1f
    const val OFFSET_LARGE_ABOVE = 0.25f
    private const val N = 64

    const val HI_TOO_SHORT = "पूरे ग्राफ़ पर रेखा खींचिए।"
    const val EN_TOO_SHORT = "Draw across the whole graph."
    const val HI_HIGH = "आपकी रेखा थोड़ी ऊपर है।"
    const val EN_HIGH = "Your line is a little high."
    const val HI_LOW = "आपकी रेखा थोड़ी नीचे है।"
    const val EN_LOW = "Your line is a little low."
    // The score is for the shape alone, so a right shape in the wrong place has to be said in words.
    const val HI_MUCH_HIGH = "यह मिलान केवल आकार का है। आपकी रेखा बहुत ऊपर है।"
    const val EN_MUCH_HIGH = "That is for the shape. Your line is much too high."
    const val HI_MUCH_LOW = "यह मिलान केवल आकार का है। आपकी रेखा बहुत नीचे है।"
    const val EN_MUCH_LOW = "That is for the shape. Your line is much too low."

    /**
     * target: the scene's paths (only CURVE paths are used, joined in x order).
     * drawn: the stroke in the same normalised plot frame, capture order. It is never rescaled.
     */
    fun score(target: List<PathEl>, drawn: List<Pt>, tolerance: Float = 0.08f): DrawBackResult {
        val curves = target.filter { it.role == PathRole.CURVE && it.points.isNotEmpty() }
            .sortedBy { it.points.first().x }
        val t = curves.flatMap { it.points }
        if (t.size < 2 || drawn.isEmpty()) return incomplete(0f)

        val tx0 = t.first().x
        val tx1 = t.last().x
        var dx0 = drawn[0].x
        var dx1 = drawn[0].x
        for (p in drawn) { dx0 = min(dx0, p.x); dx1 = max(dx1, p.x) }
        // Only the part of the stroke that lies over the target counts as coverage.
        val lo = max(tx0, dx0)
        val hi = min(tx1, dx1)
        val span = tx1 - tx0
        val coverage = if (span <= 0f) 0f else (max(0f, hi - lo) / span).coerceIn(0f, 1f)
        if (drawn.size < MIN_SAMPLES || coverage < MIN_COVERAGE) return incomplete(coverage)

        // Offset removal: mean of drawn minus target at 64 x positions across the shared x span.
        val byX = drawn.sortedBy { it.x }
        var sum = 0f
        for (i in 0 until N) {
            val x = lo + (hi - lo) * i / (N - 1)
            sum += CurveMath.yAt(byX, x) - CurveMath.yAt(t, x)
        }
        val offsetY = sum / N
        val shifted = drawn.map { Pt(it.x, it.y - offsetY) }

        val score = CurveMath.matchScore(t, shifted, N, tolerance)

        val a = CurveMath.resampleByArcLength(t, N)
        var b = CurveMath.resampleByArcLength(shifted, N)
        if (b.first().x > b.last().x) b = b.reversed()
        val largestMiss = CurveMath.discreteFrechet(a, b)

        var hiText = "मिलान $score प्रतिशत।"
        var enText = "Match $score percent."
        if (abs(offsetY) > OFFSET_LARGE_ABOVE) {
            hiText += " " + if (offsetY > 0f) HI_MUCH_HIGH else HI_MUCH_LOW
            enText += " " + if (offsetY > 0f) EN_MUCH_HIGH else EN_MUCH_LOW
        } else if (abs(offsetY) > OFFSET_SPOKEN_ABOVE) {
            hiText += " " + if (offsetY > 0f) HI_HIGH else HI_LOW
            enText += " " + if (offsetY > 0f) EN_HIGH else EN_LOW
        }
        return DrawBackResult(true, score, coverage, offsetY, largestMiss, hiText, enText)
    }

    private fun incomplete(coverage: Float) =
        DrawBackResult(false, 0, coverage, 0f, 0f, HI_TOO_SHORT, EN_TOO_SHORT)
}
