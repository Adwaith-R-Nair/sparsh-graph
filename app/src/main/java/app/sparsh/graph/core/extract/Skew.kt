package app.sparsh.graph.core.extract

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Picks the page tilt out of the straight segments found in a photo, and shifts rows to stand leaning lines up. */
object Skew {

    /**
     * level: how far the x direction of the page is turned, in degrees; positive drops to the right (rows grow
     * downwards), which is also the counter-clockwise turn that levels it.
     * upright: the same for the lines that should stand upright (the y axis, a margin line), or null when there
     * are none. On a flat scan the two agree; in a photo taken at an angle they differ.
     */
    data class Tilt(val level: Double, val upright: Double?)

    /**
     * segments holds x1, y1, x2, y2 for each straight segment, in pixels.
     *
     * Segments within nearDeg of level are candidates for the x axis or a ruling; they are grouped into
     * clusters whose angles are at most gapDeg apart. Clusters with less than minShare of the heaviest
     * cluster's length are ignored. A long, gently sloped stroke of the curve is level-ish too, so the
     * clusters are told apart by the upright segments (a y axis, a margin line):
     *   1. a cluster one of whose segments meets an upright segment, to within meetTol pixels, beats one that
     *      does not: axes cross or touch, the curve usually starts a little way in;
     *   2. then the cluster most nearly at right angles to the upright segments wins.
     * Without any upright segment the heaviest cluster wins.
     *
     * Null when nothing is level-ish.
     */
    fun pageTilt(segments: IntArray, nearDeg: Double, gapDeg: Double, minShare: Double, meetTol: Double): Tilt? {
        val n = segments.size / 4
        val angle = DoubleArray(n)
        val length = DoubleArray(n)
        for (i in 0 until n) {
            val dx = (segments[i * 4 + 2] - segments[i * 4]).toDouble()
            val dy = (segments[i * 4 + 3] - segments[i * 4 + 1]).toDouble()
            var a = Math.toDegrees(atan2(dy, dx))
            if (a > 90.0) a -= 180.0
            if (a <= -90.0) a += 180.0
            angle[i] = a
            length[i] = hypot(dx, dy)
        }
        val level = (0 until n).filter { length[it] > 0.0 && abs(angle[it]) <= nearDeg }.sortedBy { angle[it] }
        if (level.isEmpty()) return null
        val upright = (0 until n).filter { length[it] > 0.0 && abs(angle[it]) >= 90.0 - nearDeg }
        // an upright line turned by t reads 90 + t, which wraps to t - 90 once it passes 90
        val upTilt = Columns.weightedMedian(
            DoubleArray(upright.size) { val a = angle[upright[it]]; if (a > 0) a - 90.0 else a + 90.0 },
            DoubleArray(upright.size) { length[upright[it]] })

        val clusters = ArrayList<List<Int>>()
        var current = ArrayList<Int>()
        for (i in level) {
            if (current.isNotEmpty() && angle[i] - angle[current.last()] > gapDeg) { clusters += current; current = ArrayList() }
            current += i
        }
        clusters += current

        val weight = clusters.map { c -> c.sumOf { length[it] } }
        val tilt = clusters.map { c ->
            Columns.weightedMedian(DoubleArray(c.size) { angle[c[it]] }, DoubleArray(c.size) { length[c[it]] })!!
        }
        val meets = clusters.map { c -> c.any { l -> upright.any { u -> meet(segments, l, u, length[l], length[u], meetTol) } } }
        val heaviest = weight.max()
        var best = -1
        for (k in clusters.indices) {
            if (weight[k] < minShare * heaviest) continue
            val better = when {
                best < 0 -> true
                upTilt == null -> weight[k] > weight[best]
                meets[k] != meets[best] -> meets[k]
                else -> abs(tilt[k] - upTilt) < abs(tilt[best] - upTilt)
            }
            if (better) best = k
        }
        return Tilt(tilt[best], upTilt)
    }

    /** True when segments a and b, each made tol pixels longer at both ends, cross. */
    private fun meet(s: IntArray, a: Int, b: Int, lenA: Double, lenB: Double, tol: Double): Boolean {
        val ax = s[a * 4].toDouble()
        val ay = s[a * 4 + 1].toDouble()
        val adx = s[a * 4 + 2] - ax
        val ady = s[a * 4 + 3] - ay
        val bx = s[b * 4].toDouble()
        val by = s[b * 4 + 1].toDouble()
        val bdx = s[b * 4 + 2] - bx
        val bdy = s[b * 4 + 3] - by
        val den = adx * bdy - ady * bdx
        if (abs(den) < 1e-9) return false
        val t = ((bx - ax) * bdy - (by - ay) * bdx) / den      // along a, 0..1
        val u = ((bx - ax) * ady - (by - ay) * adx) / den      // along b, 0..1
        return t >= -tol / lenA && t <= 1 + tol / lenA && u >= -tol / lenB && u <= 1 + tol / lenB
    }

    /**
     * Row shifts that stand up a line leaning by leanDeg (as Tilt.upright measures it): row y moves
     * shifts[y] pixels to the right, and the middle row stays where it is.
     */
    fun rowShifts(h: Int, leanDeg: Double): IntArray {
        val t = Math.tan(Math.toRadians(leanDeg))
        val cy = (h - 1) / 2.0
        return IntArray(h) { y -> Math.round(t * (y - cy)).toInt() }
    }

    /**
     * A row-major image with every row y moved sign * shifts[y] pixels to the right. What leaves the image is
     * lost and what enters is empty, so shifting by sign = 1 and then by sign = -1 gives back everything that
     * stayed inside.
     */
    fun shiftRows(src: ByteArray, w: Int, h: Int, shifts: IntArray, sign: Int): ByteArray {
        require(src.size == w * h && shifts.size == h)
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            val d = sign * shifts[y]
            val from = maxOf(0, -d)
            val to = minOf(w, w - d)                         // exclusive
            if (to > from) System.arraycopy(src, y * w + from, out, y * w + from + d, to - from)
        }
        return out
    }
}
