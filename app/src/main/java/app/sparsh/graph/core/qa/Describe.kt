package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import sparsh.curve.CurveMath
import sparsh.curve.Pt

/**
 * A spoken overview of a curve in movement words ("goes up, then comes down"), never shape names:
 * a student blind from birth may never have seen what a "bell" or a "wave" looks like.
 */
object Describe {
    /** Peaks and troughs must stand out by this much of the plot height to be counted in the overview. */
    const val PROMINENCE = 0.08f
    private const val FLAT = 0.04f
    private const val MAX_SEGMENTS = 5

    data class Summary(val moves: List<Int>, val peaks: Int, val troughs: Int, val crossings: Int, val gaps: Int)

    fun summarise(scene: Scene): Summary {
        val pts = scene.curvePoints
        if (pts.size < 2) return Summary(emptyList(), 0, 0, 0, 0)
        val peaks = CurveMath.findPeaks(pts, PROMINENCE)
        val troughs = CurveMath.findPeaks(pts, PROMINENCE, invert = true)
        val stops = ArrayList<Pt>()
        stops += pts.first()
        (peaks + troughs).sortedBy { it.x }.forEach { stops += Pt(it.x, it.y) }
        stops += pts.last()
        val moves = ArrayList<Int>()
        for (i in 1 until stops.size) {
            val dy = stops[i].y - stops[i - 1].y
            val m = if (dy > FLAT) 1 else if (dy < -FLAT) -1 else 0
            if (moves.isEmpty() || moves.last() != m) moves += m
        }
        val crossings = scene.landmarks.count { it.role == PointRole.X_CROSSING }
        return Summary(moves, peaks.size, troughs.size, crossings, scene.curves.size - 1)
    }

    fun say(scene: Scene): Said {
        val s = summarise(scene)
        if (s.moves.isEmpty()) return Said("इस ग्राफ़ में कोई रेखा नहीं मिली।", "No line was found on this graph.")
        val hi = StringBuilder("रेखा बाएँ से शुरू होकर ")
        val en = StringBuilder("From the left, the line ")
        if (s.moves.size > MAX_SEGMENTS) {
            hi.append("कई बार ऊपर नीचे होती है")
            en.append("goes up and down several times")
        } else {
            s.moves.forEachIndexed { i, m ->
                if (i > 0) { hi.append(", फिर "); en.append(", then ") }
                hi.append(when (m) { 1 -> "ऊपर जाती है"; -1 -> "नीचे आती है"; else -> "लगभग सीधी रहती है" })
                en.append(when (m) { 1 -> "goes up"; -1 -> "comes down"; else -> "stays about level" })
            }
        }
        hi.append("।"); en.append(".")
        if (s.peaks > 0) {
            hi.append(" लगभग ${Phrases.countHi(s.peaks)} शिखर।")
            en.append(" About ${Phrases.countEn(s.peaks)} ${if (s.peaks == 1) "peak" else "peaks"}.")
        }
        if (s.troughs > 0) {
            hi.append(" ${Phrases.countHi(s.troughs)} घाटी।")
            en.append(" ${Phrases.countEn(s.troughs).replaceFirstChar { it.uppercase() }} ${if (s.troughs == 1) "dip" else "dips"}.")
        }
        if (s.crossings > 0) {
            hi.append(" x अक्ष को ${Phrases.countHi(s.crossings)} बार काटती है।")
            en.append(" It crosses the x axis ${Phrases.countEn(s.crossings)} ${if (s.crossings == 1) "time" else "times"}.")
        }
        if (s.gaps > 0) {
            hi.append(" रेखा बीच में टूटी हुई है।")
            en.append(" The line has a break in it.")
        }
        return Said(hi.toString(), en.toString())
    }
}
