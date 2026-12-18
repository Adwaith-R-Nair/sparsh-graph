package app.sparsh.graph.core.gate

import app.sparsh.graph.core.scene.AxisCal
import app.sparsh.graph.core.scene.RectPx
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleGateTest {
    private val plot = RectPx(100f, 80f, 1100f, 820f)

    // x ticks 0, 2, .. 10 every 200 px from the plot's left edge, written 40 px under the axis
    private fun xTicks(values: List<Float> = listOf(0f, 2f, 4f, 6f, 8f, 10f)) =
        values.mapIndexed { i, v -> Tick(v, 100f + 200f * i, 860f) }

    // y ticks 0, 10, .. 50 going up: rows shrink as values grow
    private fun yTicks() = List(6) { i -> Tick(10f * i, 60f, 820f - 148f * i) }

    @Test
    fun cleanTicksGiveACandidateAndTheRightRange() {
        val fx = ScaleGate.fitAxis(xTicks(), isX = true)!!
        assertTrue(fx.candidate)
        assertEquals(0.0, fx.rms, 1e-4)
        assertEquals(0.01, fx.a, 1e-6)
        val cx = ScaleGate.propose(fx, plot, isX = true)
        assertEquals(0.0, cx.valueAt0, 1e-3)
        assertEquals(10.0, cx.valueAt1, 1e-3)
        assertNull(cx.confirmedBy)

        val fy = ScaleGate.fitAxis(yTicks(), isX = false)!!
        assertTrue(fy.candidate)
        assertTrue(fy.a < 0.0)
        val cy = ScaleGate.propose(fy, plot, isX = false)
        assertEquals(0.0, cy.valueAt0, 1e-3)
        assertEquals(50.0, cy.valueAt1, 1e-3)
        assertNull(cy.confirmedBy)
    }

    @Test
    fun oneMisreadTickIsRejectedAndNamed() {
        // 4 read as 9, given in a shuffled order
        val ticks = xTicks(listOf(0f, 2f, 9f, 6f, 8f, 10f))
        val shuffled = listOf(ticks[3], ticks[0], ticks[5], ticks[2], ticks[1], ticks[4])
        val fit = ScaleGate.fitAxis(shuffled, isX = true)!!
        assertFalse(fit.candidate)
        assertTrue("rms ${fit.rms}", fit.rms > 1.5)
        assertEquals(9f, fit.ticks[fit.worstTick].value, 0f)
        assertEquals(500f, fit.ticks[fit.worstTick].cx, 0f)
    }

    @Test
    fun slightlyUnevenHandwritingStillPasses() {
        val jitter = floatArrayOf(3f, -4f, 5f, -2f, 4f, -5f)
        val ticks = xTicks().mapIndexed { i, t -> t.copy(cx = t.cx + jitter[i]) }
        assertTrue(ScaleGate.fitAxis(ticks, isX = true)!!.candidate)
    }

    @Test
    fun tooFewTicksOrTheWrongDirectionAreNotCandidates() {
        assertNull(ScaleGate.fitAxis(emptyList(), true))
        assertNull(ScaleGate.fitAxis(listOf(Tick(1f, 10f, 10f)), true))
        // two readings of the same spot are one tick
        assertNull(ScaleGate.fitAxis(listOf(Tick(1f, 10f, 10f), Tick(7f, 10f, 10f)), true))
        val two = ScaleGate.fitAxis(xTicks().take(2), true)
        assertNotNull(two)
        assertFalse(two!!.candidate)
        // values that fall to the right are not an x axis; values that grow downwards are not a y axis
        assertFalse(ScaleGate.fitAxis(xTicks(listOf(10f, 8f, 6f, 4f, 2f, 0f)), true)!!.candidate)
        assertFalse(ScaleGate.fitAxis(yTicks().map { it.copy(cy = 900f - it.cy) }, false)!!.candidate)
        // the same number read three times is no scale
        assertFalse(ScaleGate.fitAxis(xTicks(listOf(5f, 5f, 5f)), true)!!.candidate)
    }

    @Test
    fun decideRules() {
        val teacher = AxisCal(0.0, 10.0, Source.TEACHER)
        val ocr = AxisCal(0.0, 10.0, Source.OCR)
        val proposal = AxisCal(0.0, 10.0, null)
        assertEquals(SceneState.RETAKE, ScaleGate.decide(false, teacher, teacher))
        assertEquals(SceneState.RETAKE, ScaleGate.decide(false, null, null))
        assertEquals(SceneState.VERIFIED, ScaleGate.decide(true, teacher, teacher))
        assertEquals(SceneState.SHAPE_ONLY, ScaleGate.decide(true, teacher, null))
        assertEquals(SceneState.SHAPE_ONLY, ScaleGate.decide(true, null, teacher))
        assertEquals(SceneState.SHAPE_ONLY, ScaleGate.decide(true, teacher, proposal))
        assertEquals(SceneState.SHAPE_ONLY, ScaleGate.decide(true, ocr, ocr))
        assertEquals(SceneState.SHAPE_ONLY, ScaleGate.decide(true, null, null))
    }

    @Test
    fun tickTextKeepsOnlyPlainNumbers() {
        assertEquals(12f, TickText.parse("12")!!, 0f)
        assertEquals(-3.5f, TickText.parse(" -3.5 ")!!, 0f)
        assertEquals(-4f, TickText.parse("\u22124")!!, 0f)                 // minus sign character
        assertEquals(25f, TickText.parse("\u0968\u096B")!!, 0f)            // Devanagari 25
        assertNull(TickText.parse("x"))
        assertNull(TickText.parse("1O"))
        assertNull(TickText.parse("3."))
        assertNull(TickText.parse("1,5"))
        assertNull(TickText.parse(""))
    }

    // Two marks the teacher gave values to: x marks at columns 300 and 900 read 2 and 12, plot from 180 to 1020.
    @Test fun twoMarksGiveTheScaleAtThePlotEdges() {
        val cal = ScaleGate.fromMarks(300f, 2.0, 900f, 12.0, 180f, 1020f)!!
        assertEquals(0.0, cal.valueAt0, 1e-9)
        assertEquals(14.0, cal.valueAt1, 1e-9)
        assertNull("a proposal is not a confirmation", cal.confirmedBy)
        assertTrue(ScaleGate.growsTheUsualWay(cal))
    }

    @Test fun marksOnTheYAxisRunBottomToTop() {
        // rows grow downwards: the lower mark (row 800) is 10, the upper mark (row 200) is 40; plot bottom 900, top 100
        val cal = ScaleGate.fromMarks(800f, 10.0, 200f, 40.0, 900f, 100f)!!
        assertEquals(5.0, cal.valueAt0, 1e-9)
        assertEquals(45.0, cal.valueAt1, 1e-9)
        assertTrue(ScaleGate.growsTheUsualWay(cal))
    }

    @Test fun theOrderOfTheTwoMarksDoesNotMatter() {
        val a = ScaleGate.fromMarks(300f, 2.0, 900f, 12.0, 180f, 1020f)!!
        val b = ScaleGate.fromMarks(900f, 12.0, 300f, 2.0, 180f, 1020f)!!
        assertEquals(a.valueAt0, b.valueAt0, 1e-9)
        assertEquals(a.valueAt1, b.valueAt1, 1e-9)
    }

    @Test fun marksTooCloseOrWithOneValueCarryNoScale() {
        assertNull("marks 5 percent of the plot apart", ScaleGate.fromMarks(500f, 2.0, 542f, 4.0, 180f, 1020f))
        assertNull("same value twice", ScaleGate.fromMarks(300f, 5.0, 900f, 5.0, 180f, 1020f))
        assertNull(ScaleGate.fromMarks(300f, Double.NaN, 900f, 5.0, 180f, 1020f))
        assertNull(ScaleGate.fromMarks(300f, 1.0, 900f, 5.0, 180f, 180f))
    }

    @Test fun swappedValuesAreSeenAsAReversedAxis() {
        val cal = ScaleGate.fromMarks(300f, 12.0, 900f, 2.0, 180f, 1020f)!!
        assertFalse(ScaleGate.growsTheUsualWay(cal))
    }
}
