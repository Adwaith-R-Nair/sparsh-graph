package app.sparsh.graph.core.extract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LineEraserTest {
    private val w = 200
    private val h = 120

    private fun blank() = ByteArray(w * h)
    private fun ByteArray.hLine(row: Int, thick: Int, x0: Int = 0, x1: Int = w - 1) {
        for (y in row until row + thick) for (x in x0..x1) this[y * w + x] = 1
    }
    private fun ByteArray.vLine(col: Int, thick: Int, y0: Int = 0, y1: Int = h - 1) {
        for (y in y0..y1) for (x in col until col + thick) this[y * w + x] = 1
    }
    /** A steep 7 px wide stroke from the top to the bottom, like a curve crossing the rulings. */
    private fun ByteArray.stroke() {
        for (y in 0 until h) { val c = 60 + y / 2; for (x in c until c + 7) this[y * w + x] = 1 }
    }

    @Test
    fun rulingsGoAndTheStrokeThatCrossesThemStaysWhole() {
        val ink = blank()
        val lines = blank()
        for (row in listOf(20, 50, 80)) {
            ink.hLine(row, 2)
            // the long-line detector only saw the right-hand part of each ruling
            lines.hLine(row, 2, 140, w - 1)
        }
        ink.stroke()
        val before = blank().also { it.stroke() }
        LineEraser.erase(ink, lines, w, h, horizontal = true, minLinePx = 30)
        // nothing of a ruling is left away from the stroke, including the part the detector missed
        for (row in listOf(20, 21, 50, 51, 80, 81)) {
            assertEquals(0, ink[row * w + 5].toInt())
            assertEquals(0, ink[row * w + 190].toInt())
        }
        // every pixel of the stroke is still there
        for (i in before.indices) if (before[i].toInt() != 0) assertEquals(1, ink[i].toInt())
    }

    @Test
    fun rowsWithoutALongLineAreLeftAlone() {
        val ink = blank()
        ink.hLine(30, 2, 10, 60)                    // a short flat bit of something, not a ruling
        val copy = ink.copyOf()
        assertEquals(0, LineEraser.erase(ink, blank(), w, h, horizontal = true, minLinePx = 30))
        assertTrue(ink.contentEquals(copy))
    }

    @Test
    fun verticalLinesWorkTheSameWay() {
        val ink = blank()
        val lines = blank()
        ink.vLine(100, 3)
        lines.vLine(100, 3)
        ink.hLine(60, 8, 40, 160)                   // a thick flat stroke crossing the axis
        val cleared = LineEraser.erase(ink, lines, w, h, horizontal = false, minLinePx = 30)
        assertTrue(cleared > 0)
        assertEquals(0, ink[10 * w + 101].toInt())
        for (x in 40..160) assertEquals(1, ink[63 * w + x].toInt())
    }

    @Test
    fun aFlatStretchOfTheCurveLyingOnARulingIsNotErasedWithIt() {
        val ink = blank()
        val lines = blank()
        ink.hLine(50, 2)                            // the ruling, 2 px thick, across the whole width
        lines.hLine(50, 2)
        ink.hLine(47, 8, 60, 140)                   // a plateau of the curve drawn along it for 40 percent of the width
        LineEraser.erase(ink, lines, w, h, horizontal = true, minLinePx = 30)
        assertEquals(0, ink[50 * w + 10].toInt())
        assertEquals(0, ink[51 * w + 190].toInt())
        for (x in 60..140) for (y in 47..54) assertEquals("$x,$y", 1, ink[y * w + x].toInt())
    }

    @Test
    fun thicknessIsMeasuredOnTheInkNotOnTheLineMask() {
        val ink = blank()
        val lines = blank()
        ink.hLine(40, 6, 20, 180)                   // a 6 px stroke
        lines.hLine(42, 1, 60, 120)                 // of which the detector kept a one-pixel sliver
        assertEquals(6, LineEraser.thickness(ink, lines, w, h, horizontal = true, j0 = 42, j1 = 42))
        assertEquals(0, LineEraser.thickness(ink, lines, w, h, horizontal = true, j0 = 80, j1 = 82))
        val inkV = blank().also { it.vLine(100, 3) }
        val linesV = blank().also { it.vLine(101, 1, 10, 100) }
        assertEquals(3, LineEraser.thickness(inkV, linesV, w, h, horizontal = false, j0 = 101, j1 = 101))
    }
}
