package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import kotlin.math.max
import sparsh.curve.Pt

/**
 * A spoken overview of a curve in movement words ("goes up, then comes down"), never shape names:
 * a student blind from birth may never have seen what a "bell" or a "wave" looks like.
 */
object Describe {
    /**
     * Rise per width below which a stretch of line counts as level, both in plot units: 0.1 is a tenth of
     * the plot height over the whole plot width. Used through [trend] by this overview and by "Up or down".
     */
    const val LEVEL_SLOPE = 0.1f

    /**
     * Width of the piece of line that "Up or down" looks at around the finger. A stretch narrower than
     * this is judged as if it were this wide, so a rise under 0.02 of the plot height, which is no more
     * than the wobble of a pen, is never called up or down.
     */
    const val SLOPE_WINDOW = 0.2f
    private const val MAX_SEGMENTS = 5

    data class Summary(val moves: List<Int>, val peaks: Int, val troughs: Int, val crossings: Int, val gaps: Int)

    /**
     * 1 when a stretch that rises by dy over a width of dx goes up, -1 when it comes down, 0 when it is
     * about level. This is the ONE rule for the direction of the line. The overview applies it to each
     * stretch between two turning points and "Up or down" applies it to the piece under the finger, so
     * on a straight stretch the two answers cannot disagree.
     */
    fun trend(dy: Float, dx: Float): Int {
        val need = LEVEL_SLOPE * max(dx, SLOPE_WINDOW)
        return if (dy > need) 1 else if (dy < -need) -1 else 0
    }

    /**
     * The turning points and the counts come from the scene's own PEAK and TROUGH landmarks, never from a
     * second search with another threshold: the overview, "How many peaks" and the landmark cue under the
     * finger then count the same peaks.
     */
    fun summarise(scene: Scene): Summary {
        val pts = scene.curvePoints
        if (pts.size < 2) return Summary(emptyList(), 0, 0, 0, 0)
        val peaks = scene.landmarks.filter { it.role == PointRole.PEAK }.map { it.at }
        val troughs = scene.landmarks.filter { it.role == PointRole.TROUGH }.map { it.at }
        val stops = ArrayList<Pt>()
        stops += pts.first()
        stops += (peaks + troughs).sortedBy { it.x }
        stops += pts.last()
        val moves = ArrayList<Int>()
        for (i in 1 until stops.size) {
            val m = trend(stops[i].y - stops[i - 1].y, stops[i].x - stops[i - 1].x)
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
                hi.append(when (m) { 1 -> "ऊपर जाती है"; -1 -> "नीचे आती है"; else -> "लगभग समतल रहती है" })
                en.append(when (m) { 1 -> "goes up"; -1 -> "comes down"; else -> "stays about level" })
            }
        }
        hi.append("।"); en.append(".")
        if (s.peaks > Phrases.MAX_COUNT) {
            // "About more than ten" is not a sentence
            hi.append(" ${Phrases.countHi(s.peaks)} शिखर।")
            en.append(" ${Phrases.countEn(s.peaks).replaceFirstChar { it.uppercase() }} peaks.")
        } else if (s.peaks > 0) {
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
