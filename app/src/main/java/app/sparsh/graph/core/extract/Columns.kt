package app.sparsh.graph.core.extract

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
}
