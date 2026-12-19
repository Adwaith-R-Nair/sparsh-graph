package app.sparsh.graph.core.extract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColumnsTest {
    @Test
    fun shortGapsAreFilledAndLongGapsSplit() {
        val rows = floatArrayOf(-1f, 10f, 12f, -1f, -1f, 18f, -1f, -1f, -1f, -1f, 30f, 31f)
        val runs = Columns.fillGaps(rows, maxGap = 2)
        assertEquals(listOf(Columns.Run(1, 5), Columns.Run(10, 11)), runs)
        assertEquals(14f, rows[3], 1e-4f)
        assertEquals(16f, rows[4], 1e-4f)
        assertEquals(-1f, rows[7], 0f)
    }

    @Test
    fun percentileAndWeightedMedian() {
        val hist = IntArray(256)
        hist[10] = 50; hist[200] = 49; hist[250] = 1
        assertEquals(10, Columns.percentile(hist, 0.5))
        assertEquals(200, Columns.percentile(hist, 0.9))
        assertEquals(250, Columns.percentile(hist, 0.995))
        assertNull(Columns.weightedMedian(DoubleArray(0), DoubleArray(0)))
        // one long segment outweighs two short ones
        assertEquals(5.0, Columns.weightedMedian(doubleArrayOf(-2.0, 5.0, 9.0), doubleArrayOf(1.0, 10.0, 1.0))!!, 0.0)
    }

    @Test
    fun aGapWithBothEndsOnTheAxisIsFilledAlongIt() {
        val gone = -1f
        val rows = floatArrayOf(4f, 9.5f, gone, gone, gone, 10.4f, 3f, gone, gone, 10f, 10f, gone, gone, gone, gone, gone, gone, 10f)
        val filled = Columns.fillAlongAxis(rows, axisRow = 10f, tol = 1f, maxGap = 5)
        assertEquals(3, filled)
        for (x in 2..4) assertEquals(10f, rows[x], 0f)
        assertEquals(gone, rows[7], 0f)              // one neighbour is far from the axis
        assertEquals(gone, rows[12], 0f)             // six columns is more than the allowed gap
        assertEquals(0, Columns.fillAlongAxis(floatArrayOf(gone, gone, 10f), 10f, 1f, 5))
    }

    @Test
    fun otsuSplitsTwoGroupsAndCanBeAskedForPartOfTheRange() {
        val hist = IntArray(256)
        hist[10] = 300; hist[12] = 200; hist[60] = 400; hist[64] = 100; hist[200] = 500; hist[210] = 500
        val high = Columns.otsu(hist)
        assertTrue("$high", high in 64 until 200)
        val low = Columns.otsu(hist, 0, high)
        assertTrue("$low", low in 12 until 60)
        // fewer than two different values: nothing to split
        val flat = IntArray(256).also { it[90] = 1000 }
        assertEquals(0, Columns.otsu(flat))
        assertEquals(0, Columns.otsu(IntArray(256)))
        assertEquals(40, Columns.otsu(IntArray(256), 40, 80))
    }

    @Test
    fun doubleShareTellsTwoLinesFromOne() {
        val w = 100
        val h = 60
        fun img(vararg rows: (Int) -> Int) = ByteArray(w * h).also { a -> for (f in rows) for (x in 0 until w) a[f(x) * w + x] = 1 }
        assertEquals(0.0, Columns.doubleShare(img({ 30 }), w, h, 5), 1e-9)
        assertEquals(0.0, Columns.doubleShare(ByteArray(w * h), w, h, 5), 1e-9)
        // two lines that cross in the middle: apart by more than 5 empty rows in most columns
        val cross = Columns.doubleShare(img({ 5 + it / 2 }, { 54 - it / 2 }), w, h, 5)
        assertTrue("$cross", cross > 0.8)
        // one steep stroke fills many rows of a column without a gap
        val steep = ByteArray(w * h).also { a -> for (y in 0 until h) a[y * w + 50] = 1 }
        assertEquals(0.0, Columns.doubleShare(steep, w, h, 5), 1e-9)
    }
}
