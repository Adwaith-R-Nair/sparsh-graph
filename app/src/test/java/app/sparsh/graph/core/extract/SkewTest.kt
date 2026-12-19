package app.sparsh.graph.core.extract

import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SkewTest {
    private val near = 20.0
    private val gap = 1.5
    private val share = 0.25
    private val tol = 24.0

    /** A segment from (x, y), len pixels long, at deg degrees (rows grow downwards: positive drops to the right). */
    private fun seg(x: Int, y: Int, len: Int, deg: Double): IntArray {
        val r = Math.toRadians(deg)
        return intArrayOf(x, y, (x + len * cos(r)).roundToInt(), (y + len * sin(r)).roundToInt())
    }
    private fun tilt(vararg s: IntArray) = Skew.pageTilt(s.flatMap { it.asIterable() }.toIntArray(), near, gap, share, tol)

    @Test
    fun aLongGentlySlopedStrokeDoesNotLevelThePage() {
        // level x axis, upright y axis, and a straight drawn line at 6 degrees that is longer than the x axis
        val t = tilt(seg(100, 800, 800, 0.0), seg(100, 800, 700, -90.0), seg(180, 700, 950, -6.0))!!
        assertEquals(0.0, t.level, 0.2)
        assertEquals(0.0, t.upright!!, 0.2)
    }

    @Test
    fun aTurnedPageIsMeasuredFromItsAxes() {
        // the whole page turned by 4 degrees: the x axis drops to the right, the y axis leans with it
        val t = tilt(seg(100, 700, 800, 4.0), seg(100, 700, 600, -86.0), seg(200, 600, 900, -8.0))!!
        assertEquals(4.0, t.level, 0.3)
        assertEquals(4.0, t.upright!!, 0.3)
    }

    @Test
    fun theLineThatMeetsTheUprightBeatsOneThatIsMoreSquareToIt() {
        // the upright line is exactly upright. One level-ish line starts on it at 2 degrees, another lies
        // well away from it at 0.2 degrees and is longer.
        val t = tilt(seg(100, 800, 700, -90.0), seg(100, 800, 600, 2.0), seg(350, 400, 700, 0.2))!!
        assertEquals(2.0, t.level, 0.3)
    }

    @Test
    fun withoutAnyUprightLineTheHeaviestGroupWins() {
        val t = tilt(seg(100, 800, 900, 3.0), seg(100, 600, 300, -5.0), seg(100, 400, 320, -5.2))!!
        assertEquals(3.0, t.level, 0.3)
        assertNull(t.upright)
        // a group under the minimum share of the heaviest is not even considered
        val light = tilt(seg(100, 800, 700, -90.0), seg(300, 300, 900, 5.0), seg(100, 800, 150, 0.0))!!
        assertEquals(5.0, light.level, 0.3)
    }

    @Test
    fun aPhotoTakenAtAnAngleReportsTheLeanOfTheUprightLines() {
        // x axis level, y axis leaning by 5 degrees
        val t = tilt(seg(100, 800, 800, 0.0), seg(100, 800, 700, -85.0))!!
        assertEquals(0.0, t.level, 0.2)
        assertEquals(5.0, t.upright!!, 0.3)
    }

    @Test
    fun nothingLevelGivesNothing() {
        assertNull(tilt(seg(100, 800, 700, -90.0), seg(300, 800, 700, -60.0)))
        assertNull(Skew.pageTilt(IntArray(0), near, gap, share, tol))
    }

    @Test
    fun rowShiftsStandALeaningLineUpAndCanBeUndone() {
        val w = 9
        val h = 5
        val shifts = Skew.rowShifts(h, 45.0)                // one pixel per row, the middle row stays
        assertArrayEquals(intArrayOf(-2, -1, 0, 1, 2), shifts)
        // a line leaning by 45 degrees: column 6 in the top row down to column 2 in the bottom row
        val src = ByteArray(w * h)
        for (y in 0 until h) src[y * w + (6 - y)] = 1
        val stood = Skew.shiftRows(src, w, h, shifts, 1)
        for (y in 0 until h) for (x in 0 until w) assertEquals(if (x == 4) 1 else 0, stood[y * w + x].toInt())
        assertArrayEquals(src, Skew.shiftRows(stood, w, h, shifts, -1))
        // what is pushed out of the image is lost, never wrapped round
        val edge = ByteArray(w * h).also { it[0] = 1; it[(h - 1) * w + w - 1] = 1 }
        assertArrayEquals(ByteArray(w * h), Skew.shiftRows(edge, w, h, shifts, 1))
        assertArrayEquals(IntArray(h), Skew.rowShifts(h, 0.0))
    }
}
