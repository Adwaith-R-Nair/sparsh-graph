package app.sparsh.graph.core.extract

/**
 * Removes axes, rulings and grid lines from the ink without cutting the curve where it crosses them.
 *
 * A long straight line marks the rows it runs along. In those rows, ink that is only about as thick
 * as the line itself is the line (also the short bits between two arms of the curve, which no
 * long-line detector finds). Ink that is clearly thicker there is something crossing the line, and stays.
 */
object LineEraser {

    /**
     * ink and lines are row-major images, non-zero = set. lines holds the long straight lines of one
     * direction (horizontal = true: lines along rows). ink is changed in place.
     * A row counts as a line row when it holds at least minLinePx line pixels.
     * Returns how many pixels were cleared.
     */
    fun erase(ink: ByteArray, lines: ByteArray, w: Int, h: Int, horizontal: Boolean, minLinePx: Int, slack: Int = 1): Int {
        require(ink.size == w * h && lines.size == w * h)
        val alongN = if (horizontal) w else h
        val acrossN = if (horizontal) h else w
        val stepAcross = if (horizontal) w else 1           // index change for one step across the line
        val stepAlong = if (horizontal) 1 else w

        val count = IntArray(acrossN)
        for (j in 0 until acrossN) {
            var c = 0
            var k = j * stepAcross
            for (i in 0 until alongN) { if (lines[k].toInt() != 0) c++; k += stepAlong }
            count[j] = c
        }

        var cleared = 0
        var j = 0
        while (j < acrossN) {
            if (count[j] < minLinePx) { j++; continue }
            var j1 = j
            while (j1 + 1 < acrossN && count[j1 + 1] >= minLinePx) j1++
            cleared += eraseBand(ink, lines, alongN, acrossN, stepAlong, stepAcross, j, j1, slack)
            j = j1 + 1
        }
        return cleared
    }

    /** One band of neighbouring line rows j0..j1. Works on runs of ink across the band, one position along at a time. */
    private fun eraseBand(
        ink: ByteArray, lines: ByteArray, alongN: Int, acrossN: Int,
        stepAlong: Int, stepAcross: Int, j0: Int, j1: Int, slack: Int): Int {
        // each run: position along, first and last index across
        val runs = ArrayList<IntArray>()
        val lineLengths = ArrayList<Int>()
        for (i in 0 until alongN) {
            val base = i * stepAlong
            var j = j0
            while (j <= j1) {
                if (ink[base + j * stepAcross].toInt() == 0) { j++; continue }
                var a = j
                while (a > 0 && ink[base + (a - 1) * stepAcross].toInt() != 0) a--
                var b = j
                while (b < acrossN - 1 && ink[base + (b + 1) * stepAcross].toInt() != 0) b++
                runs += intArrayOf(i, a, b)
                var onLine = false
                for (k in maxOf(a, j0)..minOf(b, j1)) if (lines[base + k * stepAcross].toInt() != 0) { onLine = true; break }
                if (onLine) lineLengths += b - a + 1
                j = b + 1
            }
        }
        if (lineLengths.isEmpty()) return 0
        lineLengths.sort()
        // The line's own thickness: most of its runs are this thick or thinner. Where a flat stretch of the
        // curve lies along the line for more than a quarter of it, "most" would already include the curve,
        // so the limit also stays within one and a half times the typical (median) run.
        val median = lineLengths[lineLengths.size / 2]
        val limit = minOf(lineLengths[(lineLengths.size * 3) / 4], maxOf(median, 3 * median / 2)) + slack
        var cleared = 0
        for (r in runs) {
            val len = r[2] - r[1] + 1
            if (len > limit) continue
            val base = r[0] * stepAlong
            for (k in r[1]..r[2]) ink[base + k * stepAcross] = 0
            cleared += len
        }
        return cleared
    }

    /**
     * How thick the line in the band of rows j0..j1 really is: the median length of the ink runs across the
     * band that pass through a line pixel. Measured on the ink, not on the line mask, because the mask of a
     * slightly wavy stroke is only the sliver of it that stays level. 0 when the band holds no line pixel.
     * Same image layout as erase(); horizontal = true means the band is a group of rows.
     */
    fun thickness(ink: ByteArray, lines: ByteArray, w: Int, h: Int, horizontal: Boolean, j0: Int, j1: Int): Int {
        require(ink.size == w * h && lines.size == w * h)
        val alongN = if (horizontal) w else h
        val acrossN = if (horizontal) h else w
        val stepAcross = if (horizontal) w else 1
        val stepAlong = if (horizontal) 1 else w
        val lengths = ArrayList<Int>()
        for (i in 0 until alongN) {
            val base = i * stepAlong
            var j = j0
            while (j <= j1) {
                if (lines[base + j * stepAcross].toInt() == 0 || ink[base + j * stepAcross].toInt() == 0) { j++; continue }
                var a = j
                while (a > 0 && ink[base + (a - 1) * stepAcross].toInt() != 0) a--
                var b = j
                while (b < acrossN - 1 && ink[base + (b + 1) * stepAcross].toInt() != 0) b++
                lengths += b - a + 1
                j = b + 1
            }
        }
        if (lengths.isEmpty()) return 0
        lengths.sort()
        return lengths[lengths.size / 2]
    }
}
