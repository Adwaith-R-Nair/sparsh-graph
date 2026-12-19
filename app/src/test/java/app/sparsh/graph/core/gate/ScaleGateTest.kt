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

    // Ticks every 200 px from column 100, as in xTicks, but for any values.
    private fun candidate(vararg values: Float) = ScaleGate.fitAxis(xTicks(values.toList()), isX = true)!!.candidate

    @Test
    fun threeTicksWithOneMisreadAreNotACandidate() {
        assertTrue(candidate(2f, 4f, 6f))
        assertFalse("6 read as 8", candidate(2f, 4f, 8f))
        assertFalse("30 read as 38", candidate(10f, 20f, 38f))
        assertFalse("30 read as 36", candidate(10f, 20f, 36f))
        assertFalse("300 read as 308", candidate(100f, 200f, 308f))
        assertFalse("4 read as 1", candidate(2f, 1f, 6f))
        assertFalse("2 read as 3", candidate(3f, 4f, 6f))
        // the fit alone would have let the first of these through: its scatter is small
        val fit = ScaleGate.fitAxis(xTicks(listOf(2f, 4f, 8f)), isX = true)!!
        assertTrue("rms ${fit.rms}", fit.rms < 0.15 * 4.0)
        assertEquals(0.015, fit.a, 1e-6)                                   // half as steep again as the true 0.010
    }

    @Test
    fun fourTicksWithOneMisreadAreNotACandidate() {
        assertTrue(candidate(0f, 5f, 10f, 15f))
        assertFalse("15 read as 16", candidate(0f, 5f, 10f, 16f))
        assertFalse("8 read as 9", candidate(2f, 4f, 6f, 9f))
        assertFalse("4 read as 1", candidate(2f, 1f, 6f, 8f))
        assertFalse("0 read as 8", candidate(8f, 5f, 10f, 15f))
        assertFalse("20 read as 28", candidate(0f, 10f, 28f, 30f))
    }

    @Test
    fun noSingleMisreadOfThreeOrFourEvenTicksPasses() {
        // Every tick in turn is replaced by every whole and half number from -20 to 60.
        for (truth in listOf(listOf(0f, 2f, 4f), listOf(10f, 20f, 30f), listOf(0f, 5f, 10f, 15f), listOf(-4f, -2f, 0f, 2f))) {
            assertTrue("$truth", ScaleGate.fitAxis(xTicks(truth), isX = true)!!.candidate)
            for (i in truth.indices) {
                for (half in -40..120) {
                    val wrong = half / 2f
                    if (wrong == truth[i]) continue
                    val read = truth.toMutableList().also { it[i] = wrong }
                    assertFalse("$truth read as $read", ScaleGate.fitAxis(xTicks(read), isX = true)!!.candidate)
                }
            }
        }
    }

    @Test
    fun cleanAxesAreStillCandidates() {
        assertTrue("five ticks", candidate(0f, 2f, 4f, 6f, 8f))
        assertTrue("decimals", candidate(0.1f, 0.2f, 0.3f))
        assertTrue("decimals from zero", candidate(0f, 0.25f, 0.5f, 0.75f, 1f))
        assertTrue("negative to positive", candidate(-10f, -5f, 0f, 5f, 10f))
        assertTrue("large numbers", candidate(1000f, 1500f, 2000f, 2500f))
        // a y axis written 0.5, 1.0, 1.5 going up
        val y = listOf(Tick(0.5f, 60f, 700f), Tick(1.0f, 60f, 500f), Tick(1.5f, 60f, 300f))
        assertTrue(ScaleGate.fitAxis(y, isX = false)!!.candidate)
        assertFalse("1.5 read as 7.5", ScaleGate.fitAxis(y.dropLast(1) + Tick(7.5f, 60f, 300f), isX = false)!!.candidate)
        assertFalse("1.5 read as 1.6", ScaleGate.fitAxis(y.dropLast(1) + Tick(1.6f, 60f, 300f), isX = false)!!.candidate)
    }

    @Test
    fun aSkippedTickIsFineWhenItsPlaceIsLeftEmpty() {
        // 0, 2, 6, 8 with the 4 not read: the gap around it is twice as wide
        val skipped = listOf(Tick(0f, 100f, 860f), Tick(2f, 300f, 860f), Tick(6f, 700f, 860f), Tick(8f, 900f, 860f))
        assertTrue(ScaleGate.fitAxis(skipped, isX = true)!!.candidate)
        // the same numbers at even spacing are a misread, not a skipped tick
        assertFalse(candidate(0f, 2f, 6f, 8f))
        // 1, 10, 100, 1000 at even spacing is not a straight scale
        assertFalse(candidate(1f, 10f, 100f, 1000f))
    }

    @Test
    fun threeTicksAllowOnlySmallUnevenness() {
        fun at(c0: Float, c1: Float, c2: Float) =
            ScaleGate.fitAxis(listOf(Tick(2f, c0, 860f), Tick(4f, c1, 860f), Tick(6f, c2, 860f)), isX = true)!!.candidate
        assertTrue(at(100f, 296f, 503f))                 // a few pixels off on a spacing of 200
        assertFalse(at(100f, 300f, 560f))                // the last number 60 px off on a spacing of 200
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

    // The teacher's scale against the numbers the app read. plot: columns 100 to 1100, rows 80 (top) to 820 (bottom).
    private val x0to10 = AxisCal(0.0, 10.0, Source.TEACHER)
    private val y0to50 = AxisCal(0.0, 50.0, Source.TEACHER)

    @Test fun aScaleThatAgreesWithEveryReadTickHasNoMismatch() {
        assertTrue(ScaleGate.mismatchedTicks(x0to10, xTicks(), plot, isX = true).isEmpty())
        assertTrue(ScaleGate.mismatchedTicks(y0to50, yTicks(), plot, isX = false).isEmpty())
        // also for the app's own proposal, and for ticks slightly off their places
        val fit = ScaleGate.fitAxis(xTicks(), isX = true)!!
        assertTrue(ScaleGate.mismatchedTicks(ScaleGate.propose(fit, plot, isX = true), fit.ticks, plot, isX = true).isEmpty())
        val uneven = xTicks().mapIndexed { i, t -> t.copy(cx = t.cx + if (i % 2 == 0) 9f else -9f) }
        assertTrue(ScaleGate.mismatchedTicks(x0to10, uneven, plot, isX = true).isEmpty())
    }

    @Test fun oneMisreadTickIsTheOnlyMismatch() {
        val ticks = xTicks(listOf(0f, 2f, 9f, 6f, 8f, 10f))                 // 4 read as 9
        assertEquals(listOf(ticks[2]), ScaleGate.mismatchedTicks(x0to10, ticks, plot, isX = true))
    }

    @Test fun aTypedScaleThatIsOffIsCaughtTickByTick() {
        // The axis line runs on past the last number: the ticks 0 to 10 sit every 85 px, the teacher typed 0 and 10
        // for the two ends of the box. The scale is 15 percent off, which passes half a step from the 4 onwards.
        val ticks = List(11) { Tick(it.toFloat(), 100f + 85f * it, 860f) }
        val off = ScaleGate.mismatchedTicks(x0to10, ticks, plot, isX = true)
        assertEquals(listOf(4f, 5f, 6f, 7f, 8f, 9f, 10f), off.map { it.value })
        // the right scale for those ticks: 10 is at column 950, so the right edge is 1000 / 85
        assertTrue(ScaleGate.mismatchedTicks(AxisCal(0.0, 1000.0 / 85.0, Source.TEACHER), ticks, plot, isX = true).isEmpty())
    }

    @Test fun ticksDoNotHaveToBeACandidateFit() {
        // 1, 10, 100, 1000 at even spacing, and a teacher who typed 1 and 1000 at the first and last number
        val ticks = listOf(1f, 10f, 100f, 1000f).mapIndexed { i, v -> Tick(v, 200f + 250f * i, 860f) }
        assertFalse(ScaleGate.fitAxis(ticks, isX = true)!!.candidate)
        val typed = ScaleGate.fromMarks(200f, 1.0, 950f, 1000.0, plot.left, plot.right)!!
        assertEquals(listOf(10f, 100f), ScaleGate.mismatchedTicks(typed, ticks, plot, isX = true).map { it.value })
    }

    @Test fun theYAxisRunsFromTheBottomEdgeToTheTopEdge() {
        // values typed upside down: 50 at the bottom, 0 at the top
        val upsideDown = AxisCal(50.0, 0.0, Source.TEACHER)
        assertEquals(yTicks(), ScaleGate.mismatchedTicks(upsideDown, yTicks(), plot, isX = false))
        // 30 read as 80
        val ticks = yTicks().map { if (it.value == 30f) it.copy(value = 80f) else it }
        assertEquals(listOf(80f), ScaleGate.mismatchedTicks(y0to50, ticks, plot, isX = false).map { it.value })
        // x positions play no part for y, and the other way round
        val moved = yTicks().map { it.copy(cx = 5000f) }
        assertTrue(ScaleGate.mismatchedTicks(y0to50, moved, plot, isX = false).isEmpty())
    }

    @Test fun halfASmallestStepIsTheLimit() {
        // steps of 2: a tick may be up to 1 away from the scale
        val near = listOf(Tick(0f, 100f, 860f), Tick(2f, 300f, 860f), Tick(4.9f, 500f, 860f))
        assertTrue(ScaleGate.mismatchedTicks(x0to10, near, plot, isX = true).isEmpty())
        val far = listOf(Tick(0f, 100f, 860f), Tick(2f, 300f, 860f), Tick(5.1f, 500f, 860f))
        assertEquals(listOf(5.1f), ScaleGate.mismatchedTicks(x0to10, far, plot, isX = true).map { it.value })
    }

    @Test fun fewerThanTwoTicksSayNothing() {
        assertTrue(ScaleGate.mismatchedTicks(x0to10, emptyList(), plot, isX = true).isEmpty())
        assertTrue(ScaleGate.mismatchedTicks(x0to10, listOf(Tick(7f, 100f, 860f)), plot, isX = true).isEmpty())
        // a reading that is not a number does not count as a tick
        val one = listOf(Tick(7f, 100f, 860f), Tick(Float.NaN, 300f, 860f))
        assertTrue(ScaleGate.mismatchedTicks(x0to10, one, plot, isX = true).isEmpty())
        // two ticks are enough
        val two = listOf(Tick(7f, 100f, 860f), Tick(2f, 300f, 860f))
        assertEquals(listOf(7f), ScaleGate.mismatchedTicks(x0to10, two, plot, isX = true).map { it.value })
    }

    @Test fun oddInputsGiveNoMismatchListNotACrash() {
        val flat = RectPx(100f, 80f, 100f, 820f)                            // no width
        assertTrue(ScaleGate.mismatchedTicks(x0to10, xTicks(), flat, isX = true).isEmpty())
        assertTrue(ScaleGate.mismatchedTicks(AxisCal(0.0, Double.NaN, null), xTicks(), plot, isX = true).isEmpty())
        // the same number read at two places: the one the scale does not put there is named
        val twice = listOf(Tick(2f, 300f, 860f), Tick(2f, 700f, 860f))
        assertEquals(listOf(twice[1]), ScaleGate.mismatchedTicks(x0to10, twice, plot, isX = true))
    }

    @Test fun oneTypingSlipAtAMarkIsEnoughForASecondLook() {
        // two y numbers were read, 10 and 20, and both marks sit on them; the teacher types 10 and 200
        val read = listOf(Tick(10f, 60f, 600f), Tick(20f, 60f, 300f))
        val typed = ScaleGate.fromMarks(600f, 10.0, 300f, 200.0, plot.bottom, plot.top)!!
        val odd = ScaleGate.mismatchedTicks(typed, read, plot, isX = false)
        assertEquals(listOf(20f), odd.map { it.value })
        assertTrue(ScaleGate.needsSecondLook(odd, listOf(600f, 300f), plot, isX = false))
        // a single misread number away from both marks is not worth stopping for
        assertFalse(ScaleGate.needsSecondLook(odd, listOf(600f, 450f), plot, isX = false))
        assertFalse(ScaleGate.needsSecondLook(emptyList(), listOf(600f, 300f), plot, isX = false))
    }

    @Test fun theZeroWrittenInTheCornerStandsForTheCrossing() {
        val row = 820f; val col = 100f
        // one 0 for both axes, below the x axis and left of the y axis
        assertEquals(row, ScaleGate.atCrossing(0.0, 850f, row, 100f, isX = false), 0f)
        assertEquals(col, ScaleGate.atCrossing(0.0, 70f, col, 100f, isX = true), 0f)
        // a 0 inside the plot, another number, a 0 too far away, and no axis: left where they are
        assertEquals(790f, ScaleGate.atCrossing(0.0, 790f, row, 100f, isX = false), 0f)
        assertEquals(130f, ScaleGate.atCrossing(0.0, 130f, col, 100f, isX = true), 0f)
        assertEquals(850f, ScaleGate.atCrossing(5.0, 850f, row, 100f, isX = false), 0f)
        assertEquals(950f, ScaleGate.atCrossing(0.0, 950f, row, 100f, isX = false), 0f)
        assertEquals(850f, ScaleGate.atCrossing(0.0, 850f, null, 100f, isX = false), 0f)
        assertEquals(850f, ScaleGate.atCrossing(null, 850f, row, 100f, isX = false), 0f)
    }

    @Test fun aCornerZeroNoLongerShiftsTheScale() {
        // y numbers every 148 rows, with the 0 written 30 rows under the axis
        val read = listOf(Tick(0f, 70f, 850f)) + (1..5).map { Tick(10f * it, 60f, 820f - 148f * it) }
        val fit = ScaleGate.fitAxis(ScaleGate.cornerZero(read, 820f, 108f, isX = false), isX = false)!!
        assertTrue(fit.candidate)
        val scale = ScaleGate.fromMarks(820f, 0.0, 80f, 50.0, 820f, 80f)!!
        assertEquals(0.0, scale.valueAt0, 1e-6)
        assertEquals(50.0, scale.valueAt1, 1e-6)
    }
}
