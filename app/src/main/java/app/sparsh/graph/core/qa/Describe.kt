package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.FakeScenes
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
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
    /**
     * A stretch at least this wide stays level when its height changes by no more than [LEVEL_RANGE] of its width.
     * Tight enough that the rounded top of an ordinary arch is not called level.
     */
    private const val LEVEL_MIN_WIDTH = 0.25f
    private const val LEVEL_RANGE = 0.06f
    /** A change in height smaller than this beside a level stretch is its rounded end, not a move of its own. */
    private const val SCRAP = 0.05f

    /** A level part of the line: its two end points and the height halfway between its lowest and highest point. */
    class Level(val from: Pt, val to: Pt, val height: Float)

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
        // A level stretch is not a turning point: a line that rises and then runs flat has no peak at all. So the
        // level stretches are found first, and the rest of the line is judged between them and the turning points.
        val level = scene.curves.flatMap { c -> levelStretches(c.points) }.sortedBy { it.from.x }
        val turns = (peaks + troughs).sortedBy { it.x }
        var moves = moves(pts, turns, level)
        // One level part has swallowed the whole line, yet the line turns or ends at another height: say that instead.
        if (moves == listOf(0) && (turns.isNotEmpty() || trend(pts.last().y - pts.first().y, pts.last().x - pts.first().x) != 0)) {
            moves = moves(pts, turns, emptyList())
        }
        val crossings = scene.landmarks.count { it.role == PointRole.X_CROSSING }
        // Several equations drawn together are separate lines, not one line with breaks.
        val lines = scene.curves.map { it.label?.text }.distinct().size
        return Summary(moves, peaks.size, troughs.size, crossings, scene.curves.size - lines)
    }

    private fun moves(pts: List<Pt>, allTurns: List<Pt>, level: List<Level>): List<Int> {
        val turns = allTurns.filter { t -> level.none { t.x >= it.from.x && t.x <= it.to.x } }
        val moves = ArrayList<Int>()
        fun add(m: Int) { if (moves.isEmpty() || moves.last() != m) moves += m }
        // fromHeight and toHeight: a level part takes in a little of the climb beside it, so its own height is compared.
        fun stretch(from: Pt, to: Pt, fromHeight: Float, toHeight: Float, besideLevel: Boolean) {
            val inner = turns.filter { it.x > from.x && it.x < to.x }
            if (inner.isEmpty()) {
                val dy = toHeight - fromHeight
                if (!besideLevel && to.x <= from.x || besideLevel && abs(dy) < SCRAP) return
                add(trend(dy, to.x - from.x))
                return
            }
            val stops = listOf(from) + inner + to
            for (i in 1 until stops.size) {
                if (stops[i].x > stops[i - 1].x) add(trend(stops[i].y - stops[i - 1].y, stops[i].x - stops[i - 1].x))
            }
        }
        var at = pts.first()
        var height = at.y
        for (l in level) {
            stretch(at, l.from, height, l.height, besideLevel = true)
            add(0)
            at = l.to
            height = l.height
        }
        stretch(at, pts.last(), height, pts.last().y, besideLevel = level.isNotEmpty())
        return moves
    }

    /** The widest stretches of one unbroken line that stay level, left to right. */
    fun levelStretches(pts: List<Pt>): List<Level> {
        val out = ArrayList<Level>()
        fun search(lo: Int, hi: Int) {
            if (hi <= lo || pts[hi].x - pts[lo].x < LEVEL_MIN_WIDTH) return
            var bestFrom = -1
            var bestTo = -1
            var best = 0f
            var height = 0f
            for (i in lo..hi) {
                val widest = pts[hi].x - pts[i].x
                if (widest < max(best, LEVEL_MIN_WIDTH)) break
                var low = pts[i].y
                var high = low
                for (j in i + 1..hi) {
                    low = min(low, pts[j].y)
                    high = max(high, pts[j].y)
                    if (high - low > LEVEL_RANGE * widest) break
                    val dx = pts[j].x - pts[i].x
                    if (dx >= LEVEL_MIN_WIDTH && dx > best && high - low <= LEVEL_RANGE * dx) {
                        best = dx; bestFrom = i; bestTo = j; height = (low + high) / 2f
                    }
                }
            }
            if (bestFrom < 0) return
            search(lo, bestFrom)
            out += Level(pts[bestFrom], pts[bestTo], height)
            search(bestTo, hi)
        }
        search(0, pts.size - 1)
        return out
    }

    fun say(scene: Scene): Said {
        val names = scene.curves.mapNotNull { it.label?.text }.distinct()
        if (names.size > 1) return sayLines(scene, names)
        val s = summarise(scene)
        if (s.moves.isEmpty()) return Said("इस ग्राफ़ में कोई रेखा नहीं मिली।", "No line was found on this graph.")
        val hi = StringBuilder("रेखा बाएँ से शुरू होकर ")
        val en = StringBuilder("From the left, the line ")
        // Too many parts to follow by ear: leave the level stretches out, and say only that there are some.
        val turning = s.moves.filter { it != 0 }.let { m -> m.filterIndexed { i, v -> i == 0 || v != m[i - 1] } }
        if (s.moves.size > MAX_SEGMENTS && turning.size == 1) {
            hi.append(if (turning[0] > 0) "सीढ़ियों की तरह ऊपर जाती है" else "सीढ़ियों की तरह नीचे आती है")
            en.append(if (turning[0] > 0) "goes up in steps" else "comes down in steps")
        } else if (turning.size > MAX_SEGMENTS) {
            hi.append("कई बार ऊपर नीचे होती है")
            en.append("goes up and down several times")
        } else {
            val told = if (s.moves.size > MAX_SEGMENTS) turning else s.moves
            told.forEachIndexed { i, m ->
                if (i > 0) { hi.append(", फिर "); en.append(", then ") }
                hi.append(when (m) { 1 -> "ऊपर जाती है"; -1 -> "नीचे आती है"; else -> "लगभग समतल रहती है" })
                en.append(when (m) { 1 -> "goes up"; -1 -> "comes down"; else -> "stays about level" })
            }
        }
        if (s.moves.size > MAX_SEGMENTS && turning.size in 2..MAX_SEGMENTS) {
            hi.append(", और बीच में समतल हिस्से हैं"); en.append(", with level parts in between")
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
            hi.append(" ${Phrases.countHi(s.troughs)} ${if (s.troughs == 1) "घाटी" else "घाटियाँ"}।")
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

    /** Two or three equations drawn together: each line on its own, then where they meet. */
    private fun sayLines(scene: Scene, names: List<String>): Said {
        val hi = StringBuilder("${Phrases.countHi(names.size)} रेखाएँ।")
        val en = StringBuilder("${Phrases.countEn(names.size).replaceFirstChar { it.uppercase() }} lines.")
        names.forEachIndexed { i, name ->
            val paths = scene.curves.filter { it.label?.text == name }.map { it.points }
            val one = say(FakeScenes.fromPaths(name, paths, scene.frame.xAxisYN, scene.frame.yAxisXN))
            hi.append(" रेखा ${i + 1}, $name: ").append(one.hi.removePrefix("रेखा "))
            en.append(" Line ${i + 1}, $name: ").append(one.en.replaceFirst("From the left, the line", "from the left, it"))
        }
        val meets = scene.landmarks.filter { it.role == PointRole.INTERSECTION }
        val parallel = scene.checks.any { it.rule == "lines parallel" }
        val same = scene.checks.any { it.rule == "same line" }
        when {
            meets.size == 1 -> { hi.append(" दोनों रेखाएँ एक बिंदु पर मिलती हैं: ${meets[0].label?.text}। यही हल है।"); en.append(" They meet at one point: ${meets[0].label?.text}. That is the solution.") }
            meets.size > 1 -> { val w = meets.joinToString("; ") { it.label?.text ?: "" }; hi.append(" रेखाएँ ${meets.size} बिंदुओं पर मिलती हैं: $w।"); en.append(" They meet at ${meets.size} points: $w.") }
            same -> { hi.append(" दोनों एक ही रेखा हैं, इसलिए अनगिनत हल हैं।"); en.append(" They are the same line, so there are infinitely many solutions.") }
            parallel -> { hi.append(" रेखाएँ समानांतर हैं और कभी नहीं मिलतीं, इसलिए कोई हल नहीं।"); en.append(" The lines are parallel and never meet, so there is no solution.") }
            else -> { hi.append(" इस हिस्से में रेखाएँ नहीं मिलतीं।"); en.append(" The lines do not meet on this graph.") }
        }
        return Said(hi.toString(), en.toString())
    }
}
