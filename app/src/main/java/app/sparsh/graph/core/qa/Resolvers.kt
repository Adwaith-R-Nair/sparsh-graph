package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.FrameMath
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import sparsh.curve.CurveMath
import sparsh.curve.Pt

/**
 * Turns an intent into a spoken answer. Pure rules: no model writes these sentences.
 * Numbers are spoken only when the scene is VERIFIED (both axes confirmed by a teacher, or exact from an equation).
 */
object Resolvers {
    private const val NEAR = 0.04f
    /** A landmark this close in height to the true highest or lowest point is named in its place. */
    private const val EXTREME_SNAP = 0.02f
    /** This close to a peak or a dip, in plot widths, the line is turning: neither up nor down is true. */
    private const val TURN_ZONE = 0.012f

    /** The ends of a level part are where the line leaves its usual height by more than this. */
    private const val LEVEL_EDGE = 0.01f
    private const val LEVEL_PART_MIN = 0.2f

    /** The plot's size on the glass, and how near to the line in mm still counts as on it: the strongest vibration band. */
    class Glass(val plotWmm: Float, val plotHmm: Float, val onLineMm: Float)

    fun answer(intent: Intent, scene: Scene, fingerXN: Float?, fingerYN: Float? = null, glass: Glass? = null): Answer {
        val fx = fingerXN?.takeIf { !it.isNaN() }
        val fy = fingerYN?.takeIf { !it.isNaN() }
        return when (intent) {
            Intent.WHERE_PEAK -> extreme(scene, highest = true)
            Intent.WHERE_TROUGH -> extreme(scene, highest = false)
            Intent.WHERE_CROSS_X -> crossings(scene)
            Intent.HOW_MANY_PEAKS -> howManyPeaks(scene)
            Intent.DESCRIBE -> Describe.say(scene).let { Answer(it.hi, it.en) }
            Intent.SLOPE_HERE -> slopeHere(scene, fx)
            Intent.VALUE_HERE -> valueHere(scene, fx)
            Intent.WHERE_AM_I -> whereAmI(scene, fx, fy, glass)
            Intent.GUIDE_PEAK -> guidePeak(scene, fx, fy)
            Intent.PLAY_SWEEP -> Phrases.listen.toAnswer()
            Intent.STOP -> Phrases.stopped.toAnswer()
            Intent.DRAW_BACK -> Phrases.yourTurn.toAnswer()
        }
    }

    /** True when axis numbers may be spoken for this scene. */
    fun numbersAllowed(scene: Scene): Boolean =
        scene.state == SceneState.VERIFIED &&
            // A teacher confirmed the numbers, or the graph was drawn exactly from an equation.
            scene.frame.xAxis?.confirmedBy.let { it == Source.TEACHER || it == Source.SYNTHETIC } &&
            scene.frame.yAxis?.confirmedBy.let { it == Source.TEACHER || it == Source.SYNTHETIC }

    /**
     * The highest (or lowest) point of the whole line, ends included. A peak or trough landmark is never an
     * end of the line, so the landmarks alone cannot answer this. When the highest peak (or lowest trough)
     * landmark is as high (or low) as that point, within [EXTREME_SNAP], the landmark is returned instead,
     * so the spoken place is the spot where the landmark cue is felt.
     */
    fun extremePoint(scene: Scene, highest: Boolean): Pt? {
        val pts = scene.curvePoints
        val best = (if (highest) pts.maxByOrNull { it.y } else pts.minByOrNull { it.y }) ?: return null
        val role = if (highest) PointRole.PEAK else PointRole.TROUGH
        val marks = scene.landmarks.filter { it.role == role }.map { it.at }
        val mark = if (highest) marks.maxByOrNull { it.y } else marks.minByOrNull { it.y }
        if (mark == null) return best
        // Only when both lie on the same top (or bottom): the line between them never leaves that height.
        val from = min(mark.x, best.x); val to = max(mark.x, best.x)
        val sameTop = abs(mark.y - best.y) <= EXTREME_SNAP && pts.none { it.x in from..to && abs(it.y - best.y) > EXTREME_SNAP }
        return if (sameTop) mark else best
    }

    private fun Said.toAnswer(target: Pt? = null) = Answer(hi, en, target)

    private fun where(scene: Scene, p: Pt): Said {
        if (numbersAllowed(scene)) {
            val f = scene.frame
            val x = FrameMath.valueX(f, p.x); val y = FrameMath.valueY(f, p.y)
            if (x != null && y != null) {
                val xs = Phrases.number(x, f.xAxis!!.valueAt1 - f.xAxis.valueAt0)
                val ys = Phrases.number(y, f.yAxis!!.valueAt1 - f.yAxis.valueAt0)
                return Said("x बराबर $xs, y बराबर $ys पर", "at x equals $xs, y equals $ys")
            }
        }
        val a = Phrases.across(p.x); val u = Phrases.up(p.y)
        return Said("${a.hi}, ${u.hi}", "${a.en}, ${u.en}")
    }

    /** A level part of the line from x = from to x = to, at height y. */
    private class LevelPart(val from: Float, val to: Float, val y: Float)

    /** The level part that holds the highest (or lowest) point, or null when that point is a single place. */
    private fun levelExtreme(scene: Scene, p: Pt): LevelPart? {
        for (c in scene.curves) for (l in Describe.levelStretches(c.points)) {
            if (p.x < l.from.x || p.x > l.to.x) continue
            val inside = c.points.filter { it.x >= l.from.x && it.x <= l.to.x }
            val y = inside.map { it.y }.sorted()[inside.size / 2]
            if (abs(y - p.y) > EXTREME_SNAP) continue
            val level = inside.filter { abs(it.y - y) <= LEVEL_EDGE }
            if (level.last().x - level.first().x >= LEVEL_PART_MIN) return LevelPart(level.first().x, level.last().x, y)
        }
        return null
    }

    private fun levelExtremeAnswer(scene: Scene, part: LevelPart, highest: Boolean, p: Pt): Answer {
        val f = scene.frame
        val x0 = FrameMath.valueX(f, part.from); val x1 = FrameMath.valueX(f, part.to); val y = FrameMath.valueY(f, part.y)
        val hi: String
        val en: String
        if (numbersAllowed(scene) && x0 != null && x1 != null && y != null) {
            val xr = f.xAxis!!.valueAt1 - f.xAxis.valueAt0
            val a = Phrases.number(x0, xr); val b = Phrases.number(x1, xr); val ys = Phrases.number(y, f.yAxis!!.valueAt1 - f.yAxis.valueAt0)
            hi = "वह x बराबर $a पर शुरू होता है और x बराबर $b पर खत्म होता है, y बराबर $ys।"
            en = "It starts at x equals $a and ends at x equals $b, y equals $ys."
        } else {
            val a = Phrases.across(part.from); val b = Phrases.across(part.to); val u = Phrases.up(part.y)
            hi = "वह ${a.hi} शुरू होता है और ${b.hi} खत्म होता है, ${u.hi}।"
            en = "It starts ${a.en} and ends ${b.en}, ${u.en}."
        }
        return Answer(
            "रेखा का सबसे ${if (highest) "ऊँचा" else "नीचा"} हिस्सा समतल है। $hi",
            "The ${if (highest) "highest" else "lowest"} part of the line is level. $en", p)
    }

    private fun extreme(scene: Scene, highest: Boolean): Answer {
        val p = extremePoint(scene, highest)
            ?: return Answer("इस ग्राफ़ में कोई रेखा नहीं मिली।", "No line was found on this graph.")
        levelExtreme(scene, p)?.let { return levelExtremeAnswer(scene, it, highest, p) }
        val w = where(scene, p)
        return if (highest) Answer("सबसे ऊँचा बिंदु ${w.hi} है।", "The highest point is ${w.en}.", p)
        else Answer("सबसे नीचा बिंदु ${w.hi} है।", "The lowest point is ${w.en}.", p)
    }

    private fun crossings(scene: Scene): Answer {
        if (scene.frame.xAxisYN == null) return Phrases.noXAxis.toAnswer()
        val cs = scene.landmarks.filter { it.role == PointRole.X_CROSSING }.map { it.at }.sortedBy { it.x }
        if (cs.isEmpty()) return Answer("रेखा x अक्ष को नहीं काटती।", "The line does not cross the x axis.")
        val f = scene.frame
        val verified = numbersAllowed(scene) && f.xAxis != null
        val placesHi = cs.joinToString("; ") {
            if (verified) "x बराबर " + Phrases.number(FrameMath.valueX(f, it.x)!!, f.xAxis!!.valueAt1 - f.xAxis.valueAt0)
            else Phrases.across(it.x).hi
        }
        val placesEn = cs.joinToString("; ") {
            if (verified) "x equals " + Phrases.number(FrameMath.valueX(f, it.x)!!, f.xAxis!!.valueAt1 - f.xAxis.valueAt0)
            else Phrases.across(it.x).en
        }
        val n = cs.size
        return Answer(
            "रेखा x अक्ष को ${Phrases.countHi(n)} बार काटती है: $placesHi।",
            "The line crosses the x axis ${Phrases.countEn(n)} ${if (n == 1) "time" else "times"}: $placesEn.",
            cs.first())
    }

    private fun howManyPeaks(scene: Scene): Answer {
        val n = scene.landmarks.count { it.role == PointRole.PEAK }
        return when (n) {
            0 -> Answer("कोई शिखर नहीं है।", "There are no peaks.")
            1 -> Answer("एक शिखर है।", "There is one peak.")
            else -> Answer("${Phrases.countHi(n)} शिखर हैं।", "There are ${Phrases.countEn(n)} peaks.")
        }
    }

    /** The curve height at x, or null when x lies in a gap or outside the curve. */
    fun curveYAt(scene: Scene, xN: Float): Float? {
        for (c in scene.curves) {
            if (xN >= c.points.first().x - 0.005f && xN <= c.points.last().x + 0.005f) return CurveMath.yAt(c.points, xN)
        }
        return null
    }

    private fun slopeHere(scene: Scene, fx: Float?): Answer {
        if (fx == null) return Phrases.placeFinger.toAnswer()
        val c = scene.curves.firstOrNull { fx >= it.points.first().x - 0.005f && fx <= it.points.last().x + 0.005f }
            ?: return Phrases.noLineHere.toAnswer()
        // The piece of line under the finger: Describe.SLOPE_WINDOW wide, kept between the two turning points
        // (or ends of the line) on either side of the finger, so it can never reach over a peak and report the
        // far side of it. Describe.trend then gives the direction, the same rule the overview uses, so
        // "Up or down" and "Describe graph" agree on a straight stretch.
        var start = c.points.first().x
        var end = c.points.last().x
        for (k in scene.landmarks) {
            if (k.role != PointRole.PEAK && k.role != PointRole.TROUGH) continue
            val x = k.at.x
            if (x <= start || x >= end) continue
            if (abs(x - fx) <= TURN_ZONE) return Answer("आपकी उँगली के पास रेखा लगभग समतल है।", "At your finger the line is about level.")
            if (x < fx) start = x else end = x
        }
        val w = min(Describe.SLOPE_WINDOW, end - start)
        val x0 = (fx - w / 2).coerceIn(start, max(start, end - w))
        val dy = CurveMath.yAt(c.points, x0 + w) - CurveMath.yAt(c.points, x0)
        return when (Describe.trend(dy, w)) {
            // "Here" means nothing to a listener: say whose position, and which way the line is read.
            1 -> Answer("आपकी उँगली के पास, दाएँ चलने पर रेखा ऊपर जाती है।", "At your finger, moving right, the line goes up.")
            -1 -> Answer("आपकी उँगली के पास, दाएँ चलने पर रेखा नीचे जाती है।", "At your finger, moving right, the line goes down.")
            else -> Answer("आपकी उँगली के पास रेखा लगभग समतल है।", "At your finger the line is about level.")
        }
    }

    private fun valueHere(scene: Scene, fx: Float?): Answer {
        if (fx == null) {
            if (numbersAllowed(scene)) return Phrases.placeFinger.toAnswer()
            // say at once that no value can be given, not only after the student has found the line
            return Answer(
                "${Phrases.refusal.hi} ${Phrases.placeFinger.hi}",
                "${Phrases.refusal.en} ${Phrases.placeFinger.en}")
        }
        val y = curveYAt(scene, fx) ?: return Phrases.noLineHere.toAnswer()
        val p = Pt(fx, y)
        if (numbersAllowed(scene)) {
            val w = where(scene, p)
            return Answer("आपकी उँगली के पास रेखा ${w.hi} है।", "At your finger the line is ${w.en}.", p)
        }
        val u = Phrases.up(y)
        return Answer(
            "${Phrases.refusal.hi} आपकी उँगली के पास रेखा ${u.hi} है।",
            "${Phrases.refusal.en} At your finger the line is ${u.en}.", p)
    }

    /**
     * True when the finger is on the line. On a steep stretch a finger can touch the line and still be far above
     * or below it, so the true distance on the glass decides, as it does for the vibration.
     */
    private fun onLine(scene: Scene, fx: Float, fy: Float, dy: Float, glass: Glass?): Boolean {
        if (glass == null || glass.plotWmm <= 0f || glass.plotHmm <= 0f) return abs(dy) <= NEAR
        for (c in scene.curves) for (i in 1 until c.points.size) {
            val a = c.points[i - 1]; val b = c.points[i]
            val ax = (a.x - fx) * glass.plotWmm; val ay = (a.y - fy) * glass.plotHmm
            val vx = (b.x - a.x) * glass.plotWmm; val vy = (b.y - a.y) * glass.plotHmm
            val len2 = vx * vx + vy * vy
            val t = if (len2 <= 0f) 0f else (-(ax * vx + ay * vy) / len2).coerceIn(0f, 1f)
            if (hypot(ax + t * vx, ay + t * vy) <= glass.onLineMm) return true
        }
        return false
    }

    private fun whereAmI(scene: Scene, fx: Float?, fy: Float?, glass: Glass?): Answer {
        if (fx == null) return Phrases.placeFinger.toAnswer()
        val a = Phrases.across(fx)
        val y = curveYAt(scene, fx)
        if (y == null || fy == null) return Answer("आपकी उँगली ${a.hi} है।", "Your finger is ${a.en}.")
        val d = y - fy
        return when {
            onLine(scene, fx, fy, d, glass) -> Answer("आपकी उँगली रेखा पर है, ${a.hi}।", "Your finger is on the line, ${a.en}.", Pt(fx, y))
            d > 0 -> Answer("आपकी उँगली ${a.hi} है। रेखा आपकी उँगली से ऊपर है।", "Your finger is ${a.en}. The line is above your finger.", Pt(fx, y))
            else -> Answer("आपकी उँगली ${a.hi} है। रेखा आपकी उँगली से नीचे है।", "Your finger is ${a.en}. The line is below your finger.", Pt(fx, y))
        }
    }

    private fun guidePeak(scene: Scene, fx: Float?, fy: Float?): Answer {
        var p = extremePoint(scene, highest = true)
            ?: return Answer("इस ग्राफ़ में कोई रेखा नहीं मिली।", "No line was found on this graph.")
        if (fx == null || fy == null) return extreme(scene, highest = true)
        // Every place on a level top is the highest point: lead to the nearest one.
        levelExtreme(scene, p)?.let { p = Pt(fx.coerceIn(it.from, it.to), it.y) }
        val dx = p.x - fx; val dy = p.y - fy
        if (abs(dx) <= NEAR && abs(dy) <= NEAR) {
            return Answer("आपकी उँगली सबसे ऊँचे बिंदु पर है।", "Your finger is at the highest point.", p)
        }
        val hi = ArrayList<String>(); val en = ArrayList<String>()
        if (dy > NEAR) { hi += "ऊपर"; en += "up" } else if (dy < -NEAR) { hi += "नीचे"; en += "down" }
        if (dx > NEAR) { hi += "दाएँ"; en += "to the right" } else if (dx < -NEAR) { hi += "बाएँ"; en += "to the left" }
        return Answer(
            "सबसे ऊँचा बिंदु आपकी उँगली से ${hi.joinToString(" और ")} है।",
            "The highest point is ${en.joinToString(" and ")} of your finger.", p)
    }
}
