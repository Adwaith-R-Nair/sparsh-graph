package app.sparsh.graph.core.extract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
