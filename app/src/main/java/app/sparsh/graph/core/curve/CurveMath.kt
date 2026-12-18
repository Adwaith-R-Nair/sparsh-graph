// Pure Kotlin curve maths for Sparsh Graph. No Android imports, so it runs in JVM unit tests.
package sparsh.curve

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class Pt(val x: Float, val y: Float)

enum class FeatureType { PEAK, TROUGH, X_CROSSING }
data class Feature(val type: FeatureType, val x: Float, val y: Float, val prominence: Float = 0f)

object CurveMath {

    /** Linear interpolation of y at x on points sorted by x. Clamps outside the range. */
    fun yAt(points: List<Pt>, x: Float): Float {
        if (points.isEmpty()) return 0f
        if (x <= points.first().x) return points.first().y
        if (x >= points.last().x) return points.last().y
        var lo = 0
        var hi = points.size - 1
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (points[mid].x <= x) lo = mid else hi = mid
        }
        val a = points[lo]
        val b = points[hi]
        val t = if (b.x == a.x) 0f else (x - a.x) / (b.x - a.x)
        return a.y + t * (b.y - a.y)
    }

    /** Resample to n points evenly spaced in x (for a function curve, one y per x). */
    fun resampleByX(points: List<Pt>, n: Int): List<Pt> {
        require(n >= 2 && points.size >= 2)
        val x0 = points.first().x
        val x1 = points.last().x
        return List(n) { i ->
            val x = x0 + (x1 - x0) * i / (n - 1)
            Pt(x, yAt(points, x))
        }
    }

    /** Resample to n points evenly spaced along arc length (for finger strokes). */
    fun resampleByArcLength(points: List<Pt>, n: Int): List<Pt> {
        require(n >= 2 && points.size >= 2)
        val cum = FloatArray(points.size)
        for (i in 1 until points.size) {
            cum[i] = cum[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        val total = cum.last()
        if (total == 0f) return List(n) { points.first() }
        val out = ArrayList<Pt>(n)
        var j = 0
        for (i in 0 until n) {
            val target = total * i / (n - 1)
            while (j < points.size - 2 && cum[j + 1] < target) j++
            val seg = cum[j + 1] - cum[j]
            val t = if (seg == 0f) 0f else (target - cum[j]) / seg
            out.add(Pt(points[j].x + t * (points[j + 1].x - points[j].x),
                       points[j].y + t * (points[j + 1].y - points[j].y)))
        }
        return out
    }

    /** Centred moving average with edge clamping. window must be odd. */
    fun movingAverage(y: FloatArray, window: Int): FloatArray {
        require(window % 2 == 1)
        val h = window / 2
        return FloatArray(y.size) { i ->
            var s = 0f
            for (k in -h..h) s += y[(i + k).coerceIn(0, y.size - 1)]
            s / window
        }
    }

    /**
     * Savitzky-Golay smoothing, quadratic or cubic fit (same coefficients), any odd window >= 5.
     * Closed form for the centre weight: w_k = (3(3m^2+3m-1) - 15k^2) / ((2m-1)(2m+1)(2m+3)), m = half window.
     * For window 5 this gives the textbook (-3, 12, 17, 12, -3) / 35.
     */
    fun savitzkyGolay(y: FloatArray, window: Int): FloatArray {
        require(window % 2 == 1 && window >= 5)
        val m = window / 2
        val denom = (2.0 * m - 1) * (2.0 * m + 1) * (2.0 * m + 3)
        val w = DoubleArray(window) { idx ->
            val k = idx - m
            (3.0 * (3.0 * m * m + 3.0 * m - 1) - 15.0 * k * k) / denom
        }
        return FloatArray(y.size) { i ->
            var s = 0.0
            for (k in -m..m) s += w[k + m] * y[(i + k).coerceIn(0, y.size - 1)]
            s.toFloat()
        }
    }

    /**
     * Peaks (and troughs when invert = true) with a prominence threshold.
     * Prominence = peak height minus the higher of the two lowest points found walking
     * left and right until a higher sample (or the end) is reached. Same idea as scipy find_peaks.
     * minProminence is in y units; for normalised curves 0.05 means 5 percent of the range.
     */
    fun findPeaks(points: List<Pt>, minProminence: Float, invert: Boolean = false): List<Feature> {
        val n = points.size
        if (n < 3) return emptyList()
        val y = FloatArray(n) { if (invert) -points[it].y else points[it].y }
        val out = ArrayList<Feature>()
        var i = 1
        while (i < n - 1) {
            if (y[i] > y[i - 1]) {
                var j = i
                while (j < n - 1 && y[j + 1] == y[j]) j++          // walk across a flat top
                if (j < n - 1 && y[j + 1] < y[j]) {
                    val mid = (i + j) / 2
                    val h = y[mid]
                    var leftMin = h
                    var k = mid - 1
                    while (k >= 0 && y[k] <= h) { leftMin = min(leftMin, y[k]); k-- }
                    var rightMin = h
                    k = mid + 1
                    while (k < n && y[k] <= h) { rightMin = min(rightMin, y[k]); k++ }
                    val prom = h - max(leftMin, rightMin)
                    if (prom >= minProminence) {
                        out.add(Feature(if (invert) FeatureType.TROUGH else FeatureType.PEAK,
                                        points[mid].x, points[mid].y, prom))
                    }
                }
                i = j + 1
            } else i++
        }
        return out
    }

    /**
     * Crossings of the horizontal line y = level (the x axis), located by linear interpolation.
     * deadband suppresses chatter: the curve must leave the band [level - deadband, level + deadband]
     * on the other side before a new crossing is counted.
     */
    fun findCrossings(points: List<Pt>, level: Float, deadband: Float = 0f): List<Feature> {
        val out = ArrayList<Feature>()
        var lastSign = 0
        var lastIdx = -1
        for (i in points.indices) {
            val d = points[i].y - level
            val s = if (d > deadband) 1 else if (d < -deadband) -1 else 0
            if (s == 0) continue
            if (lastSign != 0 && s != lastSign) {
                // scan the stretch between the two decided samples for the raw sign change
                var cx = (points[lastIdx].x + points[i].x) / 2f
                for (k in lastIdx until i) {
                    val a = points[k].y - level
                    val b = points[k + 1].y - level
                    if (a == 0f) { cx = points[k].x; break }
                    if (a * b < 0f) {
                        val t = a / (a - b)
                        cx = points[k].x + t * (points[k + 1].x - points[k].x)
                        break
                    }
                }
                out.add(Feature(FeatureType.X_CROSSING, cx, level))
            }
            lastSign = s
            lastIdx = i
        }
        return out
    }

    /** Discrete Frechet distance (Eiter and Mannila 1994), iterative, O(n*m) time, O(m) memory. */
    fun discreteFrechet(p: List<Pt>, q: List<Pt>): Float {
        require(p.isNotEmpty() && q.isNotEmpty())
        val m = q.size
        var prev = FloatArray(m)
        var cur = FloatArray(m)
        for (i in p.indices) {
            for (j in 0 until m) {
                val d = hypot(p[i].x - q[j].x, p[i].y - q[j].y)
                cur[j] = when {
                    i == 0 && j == 0 -> d
                    i == 0 -> max(cur[j - 1], d)
                    j == 0 -> max(prev[0], d)
                    else -> max(min(prev[j], min(prev[j - 1], cur[j - 1])), d)
                }
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[m - 1]
    }

    /**
     * Dynamic time warping with a Sakoe-Chiba band. Returns the mean point distance along the
     * warping path (total cost / path length), so the value is in the same units as the points.
     * band is the half width as a fraction of the longer sequence (0.1 = 10 percent).
     */
    fun dtwMeanDistance(p: List<Pt>, q: List<Pt>, band: Float = 0.15f): Float {
        val n = p.size
        val m = q.size
        require(n > 0 && m > 0)
        val w = max((band * max(n, m)).toInt(), abs(n - m)) + 1
        val inf = Float.MAX_VALUE
        var prevC = FloatArray(m + 1) { inf }
        var curC = FloatArray(m + 1) { inf }
        var prevL = IntArray(m + 1)
        var curL = IntArray(m + 1)
        prevC[0] = 0f
        for (i in 1..n) {
            java.util.Arrays.fill(curC, inf)
            val centre = (i.toLong() * m / n).toInt()
            val jLo = max(1, centre - w)
            val jHi = min(m, centre + w)
            for (j in jLo..jHi) {
                val d = hypot(p[i - 1].x - q[j - 1].x, p[i - 1].y - q[j - 1].y)
                var best = prevC[j - 1]; var len = prevL[j - 1]
                if (prevC[j] < best) { best = prevC[j]; len = prevL[j] }
                if (curC[j - 1] < best) { best = curC[j - 1]; len = curL[j - 1] }
                if (best == inf) continue
                curC[j] = best + d
                curL[j] = len + 1
            }
            val tc = prevC; prevC = curC; curC = tc
            val tl = prevL; prevL = curL; curL = tl
        }
        return if (prevC[m] == inf) inf else prevC[m] / prevL[m]
    }

    /**
     * Draw-back match score 0..100 for two curves in normalised plot coordinates (0..1 both axes).
     * Both are resampled to n points by arc length. tolerance is the mean DTW distance at which
     * the score has fallen to about 37 percent; 0.08 is a starting value to tune with real users.
     */
    fun matchScore(target: List<Pt>, drawn: List<Pt>, n: Int = 64, tolerance: Float = 0.08f): Int {
        if (target.size < 2 || drawn.size < 2) return 0
        val a = resampleByArcLength(target, n)
        var b = resampleByArcLength(drawn, n)
        if (b.first().x > b.last().x) b = b.reversed()      // accept right-to-left strokes
        val d = dtwMeanDistance(a, b)
        return (100.0 * exp(-(d / tolerance).toDouble())).toInt().coerceIn(0, 100)
    }

    /** Least squares fit value = a * position + b. Returns (a, b, rmsResidual). Needs >= 2 points. */
    fun fitLine(pos: FloatArray, value: FloatArray): Triple<Double, Double, Double> {
        require(pos.size == value.size && pos.size >= 2)
        val n = pos.size
        var sx = 0.0; var sy = 0.0; var sxx = 0.0; var sxy = 0.0
        for (i in 0 until n) { sx += pos[i]; sy += value[i]; sxx += pos[i].toDouble() * pos[i]; sxy += pos[i].toDouble() * value[i] }
        val den = n * sxx - sx * sx
        require(abs(den) > 1e-9) { "all tick positions are identical" }
        val a = (n * sxy - sx * sy) / den
        val b = (sy - a * sx) / n
        var ss = 0.0
        for (i in 0 until n) { val r = value[i] - (a * pos[i] + b); ss += r * r }
        return Triple(a, b, kotlin.math.sqrt(ss / n))
    }
}

/**
 * Zhang-Suen thinning on a binary image stored row-major in a ByteArray (1 = ink, 0 = background).
 * In place. Border pixels are treated as background. About 20 to 60 passes for typical stroke widths.
 */
object Thinning {
    fun zhangSuen(img: ByteArray, w: Int, h: Int) {
        require(img.size == w * h)
        val toClear = IntArray(w * h)
        var changed = true
        while (changed) {
            changed = false
            for (step in 0..1) {
                var count = 0
                for (y in 1 until h - 1) {
                    val row = y * w
                    for (x in 1 until w - 1) {
                        val i = row + x
                        if (img[i].toInt() == 0) continue
                        val p2 = img[i - w].toInt()
                        val p3 = img[i - w + 1].toInt()
                        val p4 = img[i + 1].toInt()
                        val p5 = img[i + w + 1].toInt()
                        val p6 = img[i + w].toInt()
                        val p7 = img[i + w - 1].toInt()
                        val p8 = img[i - 1].toInt()
                        val p9 = img[i - w - 1].toInt()
                        val b = p2 + p3 + p4 + p5 + p6 + p7 + p8 + p9
                        if (b < 2 || b > 6) continue
                        var a = 0
                        if (p2 == 0 && p3 == 1) a++
                        if (p3 == 0 && p4 == 1) a++
                        if (p4 == 0 && p5 == 1) a++
                        if (p5 == 0 && p6 == 1) a++
                        if (p6 == 0 && p7 == 1) a++
                        if (p7 == 0 && p8 == 1) a++
                        if (p8 == 0 && p9 == 1) a++
                        if (p9 == 0 && p2 == 1) a++
                        if (a != 1) continue
                        val ok = if (step == 0) (p2 * p4 * p6 == 0 && p4 * p6 * p8 == 0)
                                 else (p2 * p4 * p8 == 0 && p2 * p6 * p8 == 0)
                        if (ok) toClear[count++] = i
                    }
                }
                for (k in 0 until count) img[toClear[k]] = 0
                if (count > 0) changed = true
            }
        }
    }

    /** One y per x column: median row of ink pixels in each column, or -1 where the column is empty. */
    fun columnMedians(img: ByteArray, w: Int, h: Int): IntArray {
        val out = IntArray(w) { -1 }
        val rows = IntArray(h)
        for (x in 0 until w) {
            var c = 0
            for (y in 0 until h) if (img[y * w + x].toInt() != 0) rows[c++] = y
            if (c > 0) out[x] = rows[c / 2]
        }
        return out
    }
}
