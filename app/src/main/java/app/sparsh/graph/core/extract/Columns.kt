package app.sparsh.graph.core.extract

import kotlin.math.abs

/** Small pure helpers used between the mask and the scene. */
object Columns {

    /** A stretch of neighbouring columns that all have a row. first and last are inclusive. */
    data class Run(val first: Int, val last: Int)

    /**
     * rows[x] is the ink row in column x, or a negative number where the column is empty.
     * Gaps up to maxGap columns are filled in place by a straight line; longer gaps split the result.
     */
    fun fillGaps(rows: FloatArray, maxGap: Int): List<Run> {
        val runs = ArrayList<Run>()
        var start = -1
        var prev = -1
        for (x in rows.indices) {
            if (rows[x] < 0f) continue
            if (start < 0) {
                start = x
            } else if (x - prev > 1) {
                if (x - prev - 1 <= maxGap) {
                    for (k in prev + 1 until x) {
                        val t = (k - prev).toFloat() / (x - prev)
                        rows[k] = rows[prev] + t * (rows[x] - rows[prev])
                    }
                } else {
                    runs += Run(start, prev)
                    start = x
                }
            }
            prev = x
        }
        if (start >= 0) runs += Run(start, prev)
        return runs
    }

    /** Value below which the given fraction of a 256-bin histogram lies. */
    fun percentile(hist: IntArray, fraction: Double): Int {
        val total = hist.sum()
        if (total == 0) return 0
        val target = total * fraction
        var acc = 0L
        for (v in hist.indices) {
            acc += hist[v]
            if (acc >= target) return v
        }
        return hist.size - 1
    }

    /** Median of angle values weighted by segment length. Empty input gives null. */
    fun weightedMedian(values: DoubleArray, weights: DoubleArray): Double? {
        if (values.isEmpty()) return null
        val order = values.indices.sortedBy { values[it] }
        val half = weights.sum() / 2.0
        var acc = 0.0
        for (i in order) {
            acc += weights[i]
            if (acc >= half) return values[i]
        }
        return values[order.last()]
    }

    /**
     * rows as in fillGaps. A gap of at most maxGap empty columns whose two neighbours both lie within tol of
     * axisRow is filled with axisRow: the curve ran along the axis there and was erased with it.
     * Returns how many columns were filled.
     */
    fun fillAlongAxis(rows: FloatArray, axisRow: Float, tol: Float, maxGap: Int): Int {
        var filled = 0
        var prev = -1
        for (x in rows.indices) {
            if (rows[x] < 0f) continue
            val gap = x - prev - 1
            if (prev >= 0 && gap in 1..maxGap &&
                kotlin.math.abs(rows[prev] - axisRow) <= tol && kotlin.math.abs(rows[x] - axisRow) <= tol) {
                for (k in prev + 1 until x) rows[k] = axisRow
                filled += gap
            }
            prev = x
        }
        return filled
    }

    /**
     * How many times a list of stroke heights, one per column, swings up or down by at least a third of the usual
     * height. The height of a pen line changes slowly; in a word it goes up and down with every letter, even when
     * the letters have run together into one band of ink.
     */
    fun swings(heights: IntArray): Int {
        if (heights.isEmpty()) return 0
        val need = maxOf(3f, 0.3f * heights.sorted()[heights.size / 2])
        var count = 0
        var direction = 0
        var low = heights[0]
        var high = heights[0]
        for (v in heights) {
            low = minOf(low, v)
            high = maxOf(high, v)
            if (direction >= 0 && high - v >= need) { count++; direction = -1; low = v; high = v }
            else if (direction <= 0 && v - low >= need) { count++; direction = 1; low = v; high = v }
        }
        return count
    }

    /**
     * One row per column of a thinned image (-1 where it is empty), as Thinning.columnMedians gives, but a line
     * that only touches the curve is left out: a line dropped from a peak to the x axis, or a short tangent.
     * Columns with one short stroke are certain. Between two certain columns the curve is looked for near the
     * straight way from one to the other, and the nearest ink on that way is taken. This is done only where a
     * column holds several strokes, or one tall stroke that reaches the x axis; any other steep stroke belongs
     * to the curve. axisRow is in rows of img, reach is how near to it counts as reaching it.
     */
    fun traceRows(img: ByteArray, w: Int, h: Int, axisRow: Float?, tall: Int, reach: Int): IntArray {
        val out = IntArray(w) { -1 }
        val several = BooleanArray(w)
        val tallOnAxis = BooleanArray(w)
        val certain = BooleanArray(w)
        val rows = IntArray(h)
        for (x in 0 until w) {
            var c = 0
            var strokes = 0
            var start = 0
            var longest = 0
            for (y in 0 until h) {
                if (img[y * w + x].toInt() == 0) continue
                if (c == 0 || y - rows[c - 1] > 1) { strokes++; start = y }
                rows[c++] = y
                longest = maxOf(longest, y - start + 1)
                if (axisRow != null && y - start + 1 > tall && abs(y - axisRow) <= reach) tallOnAxis[x] = true
            }
            if (c == 0) continue
            out[x] = rows[c / 2]
            several[x] = strokes > 1
            certain[x] = strokes == 1 && longest <= tall
        }
        var x = 0
        while (x < w) {
            if (out[x] < 0 || certain[x]) { x++; continue }
            var end = x
            var sideLine = false
            while (end < w && out[end] >= 0 && !certain[end]) { sideLine = sideLine || several[end] || tallOnAxis[end]; end++ }
            val left = x - 1
            if (sideLine && left >= 0 && end < w && certain[left] && certain[end]) {
                for (k in x until end) {
                    val way = out[left] + (out[end] - out[left]).toFloat() * (k - left) / (end - left)
                    var nearest = -1
                    for (y in 0 until h) if (img[y * w + k].toInt() != 0 && (nearest < 0 || abs(y - way) < abs(nearest - way))) nearest = y
                    out[k] = nearest
                }
            }
            x = end
        }
        return out
    }

    /**
     * Share of the inked columns of a thinned image in which the ink forms two or more strokes more than minGap
     * empty rows apart. One curve has one stroke per column; two lines that cross, or a closed shape, have two
     * over most of their width, and the median row of such a column lies on only one of them.
     */
    fun doubleShare(img: ByteArray, w: Int, h: Int, minGap: Int): Double {
        var inked = 0
        var double = 0
        for (x in 0 until w) {
            var last = -1
            var two = false
            for (y in 0 until h) {
                if (img[y * w + x].toInt() == 0) continue
                if (last >= 0 && y - last - 1 > minGap) two = true
                last = y
            }
            if (last >= 0) { inked++; if (two) double++ }
        }
        return if (inked == 0) 0.0 else double.toDouble() / inked
    }

    /**
     * Otsu's threshold over the bins from..to (inclusive) of a 256-bin histogram: the value t that best splits
     * them into "at most t" and "above t". Returns from when the range holds fewer than two different values.
     */
    fun otsu(hist: IntArray, from: Int = 0, to: Int = 255): Int {
        var total = 0L
        var sum = 0.0
        for (v in from..to) { total += hist[v]; sum += v.toDouble() * hist[v] }
        if (total == 0L) return from
        var best = from
        var bestScore = -1.0
        var n0 = 0L
        var sum0 = 0.0
        for (t in from until to) {
            n0 += hist[t]
            sum0 += t.toDouble() * hist[t]
            val n1 = total - n0
            if (n0 == 0L || n1 == 0L) continue
            val d = sum0 / n0 - (sum - sum0) / n1
            val score = n0.toDouble() * n1 * d * d
            if (score > bestScore) { bestScore = score; best = t }
        }
        return best
    }
}
