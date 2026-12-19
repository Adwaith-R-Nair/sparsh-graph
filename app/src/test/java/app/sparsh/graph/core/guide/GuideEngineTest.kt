package app.sparsh.graph.core.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideEngineTest {
    private val cues = ArrayList<Pair<GuideCue, Dir4?>>()
    private val out = GuideOut { c, d -> cues += c to d }

    // A flat line at y = 30 mm from x = 10 mm to x = 110 mm.
    private fun follow() = GuideEngine().apply { follow(10f, 30f, 110f) }

    @Test
    fun silentOnOrNearTheLine() {
        val g = follow()
        for (t in 0..5000L step 16) g.onFinger(50f, 31f, 30f, band = 3, tMs = t, active = true, out = out)
        for (t in 5000..9000L step 16) g.onFinger(50f, 40f, 30f, band = 1, tMs = t, active = true, out = out)
        assertTrue(cues.toString(), cues.isEmpty())
    }

    @Test
    fun aboveTheLineSaysDownAfterTheWaitAndNotTooOften() {
        val g = follow()
        for (t in 0..700L step 16) g.onFinger(50f, 60f, 30f, 0, t, true, out)
        assertTrue("no word before 800 ms", cues.isEmpty())
        for (t in 700..4900L step 16) g.onFinger(50f, 60f, 30f, 0, t, true, out)
        assertEquals(listOf(GuideCue.DIRECTION to Dir4.DOWN, GuideCue.DIRECTION to Dir4.DOWN, GuideCue.DIRECTION to Dir4.DOWN), cues)
    }

    @Test
    fun directionsForEachSide() {
        fun first(x: Float, y: Float, curveY: Float): Dir4? {
            cues.clear()
            val g = follow()
            for (t in 0..1000L step 16) g.onFinger(x, y, curveY, 0, t, true, out)
            return cues.first().second
        }
        assertEquals(Dir4.UP, first(50f, 5f, 30f))
        assertEquals(Dir4.DOWN, first(50f, 60f, 30f))
        assertEquals(Dir4.RIGHT, first(1f, 30f, Float.NaN))
        assertEquals(Dir4.LEFT, first(125f, 30f, Float.NaN))
        assertEquals("just past the end the line is behind the finger", Dir4.LEFT, first(112f, 60f, Float.NaN))
        assertEquals("a gap in the line sends the finger right", Dir4.RIGHT, first(60f, 30f, Float.NaN))
    }

    @Test
    fun liftingTheFingerRestartsTheWait() {
        val g = follow()
        for (t in 0..700L step 16) g.onFinger(50f, 60f, 30f, 0, t, true, out)
        g.onFinger(50f, 60f, 30f, 0, 716, false, out)
        for (t in 732..1400L step 16) g.onFinger(50f, 60f, 30f, 0, t, true, out)
        assertTrue(cues.isEmpty())
    }

    @Test
    fun backOnTheLineGivesOneCueThenTheEndIsAnnouncedOnce() {
        val g = follow()
        for (t in 0..1000L step 16) g.onFinger(50f, 60f, 30f, 0, t, true, out)
        for (t in 1000..1500L step 16) g.onFinger(50f, 30f, 30f, 4, t, true, out)
        assertEquals(listOf(GuideCue.DIRECTION to Dir4.DOWN, GuideCue.ON_LINE to null), cues)
        for (t in 1500..2500L step 16) g.onFinger(108f, 30f, 30f, 4, t, true, out)
        assertEquals(GuideCue.LINE_END to null, cues.last())
        assertEquals(3, cues.size)
    }

    @Test
    fun findStartGuidesThenAnnouncesTheStart() {
        val g = GuideEngine().apply { findStart(10f, 30f, 110f) }
        g.onFinger(90f, 35f, 30f, 2, 0, true, out)
        assertEquals("first word comes at once", GuideCue.DIRECTION to Dir4.LEFT, cues.single())
        for (t in 16..1900L step 16) g.onFinger(90f, 35f, 30f, 2, t, true, out)
        assertEquals(1, cues.size)
        g.onFinger(12f, 60f, 30f, 0, 2100, true, out)
        assertEquals(GuideCue.DIRECTION to Dir4.DOWN, cues.last())
        for (t in 2200..2700L step 16) g.onFinger(11f, 31f, 30f, 4, t, true, out)
        assertEquals(GuideCue.AT_START to Dir4.RIGHT, cues.last())
        assertEquals(GuidePhase.FOLLOW, g.phase)
    }

    @Test
    fun offMeansSilent() {
        val g = GuideEngine()
        for (t in 0..5000L step 16) g.onFinger(50f, 60f, 30f, 0, t, true, out)
        assertTrue(cues.isEmpty())
    }
}
