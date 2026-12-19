package app.sparsh.graph.core.extract

import app.sparsh.graph.core.scene.RectPx
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChainingTest {
    private val w = 1200
    private val h = 900
    private val p = ExtractParams()
    private val axesBox = RectPx(150f, 100f, 1100f, 800f)

    private fun sineRow(x: Int, mid: Int = 450, amp: Int = 250) = (mid - amp * sin(2 * PI * (x - 180) / 450.0)).toFloat()

    /** A stretch of a 6 px thick stroke from x0 to x1 following row(x). */
    private fun piece(id: Int, x0: Int, x1: Int, row: (Int) -> Float): Piece {
        val rows = (x0..x1).map(row)
        return Piece(id, x0, rows.min().toInt() - 3, x1, rows.max().toInt() + 3, 6 * (x1 - x0 + 1) + 600, row(x0), row(x1))
    }

    @Test
    fun aSineCutIntoFourPiecesChainsIntoOne() {
        // the dilated x axis removes about 10 px at each of the three crossings
        val cuts = listOf(180 to 400, 410 to 625, 635 to 850, 860 to 1050)
        val pieces = cuts.mapIndexed { i, c -> piece(i + 1, c.first, c.second) { sineRow(it) } }.shuffled(java.util.Random(3))
        val out = Chaining.pick(pieces, w, h, axesBox, p)
        assertTrue(out is ChainOutcome.Curve)
        out as ChainOutcome.Curve
        assertEquals(listOf(1, 2, 3, 4), out.pieces.map { it.id })
        assertEquals(180, out.left)
        assertEquals(1050, out.right)
    }

    @Test
    fun twoStackedCurvesGiveTheTwoCurveResult() {
        val upper = piece(1, 200, 1050) { 300f + 60f * sin(it / 90.0).toFloat() }
        val lower = piece(2, 220, 1040) { 600f + 60f * sin(it / 70.0).toFloat() }
        assertEquals(ChainOutcome.TwoSimilarCurves, Chaining.pick(listOf(upper, lower), w, h, axesBox, p))
    }

    @Test
    fun aShortSecondStrokeDoesNotBlockTheCurve() {
        val curve = piece(1, 200, 1050) { 300f + 60f * sin(it / 90.0).toFloat() }
        val scribble = piece(2, 500, 800) { 650f }
        val out = Chaining.pick(listOf(curve, scribble), w, h, axesBox, p)
        assertTrue(out is ChainOutcome.Curve)
        assertEquals(listOf(1), (out as ChainOutcome.Curve).pieces.map { it.id })
    }

    @Test
    fun aTitleAboveTheBoxIsIgnored() {
        // the title's underline is wider than the curve but its centre is above the axes box
        val title = piece(1, 150, 1150) { 40f }
        val curve = piece(2, 250, 1000) { sineRow(it) }
        val out = Chaining.pick(listOf(title, curve), w, h, axesBox, p)
        assertTrue(out is ChainOutcome.Curve)
        assertEquals(listOf(2), (out as ChainOutcome.Curve).pieces.map { it.id })
        // with no axes found the title is a candidate too, and being wider it would win: the box is what stops it
        val noBox = Chaining.pick(listOf(title, curve), w, h, null, p)
        assertEquals(listOf(1), (noBox as ChainOutcome.Curve).pieces.map { it.id })
    }

    @Test
    fun aBreakInASteepStrokeChainsWhenTheSlopeIsKnown() {
        // rising 3 rows per column, broken for 25 columns: the end rows are 75 px apart
        val a = Piece(1, 200, 300, 500, 700, 4000, 700f, 400f, leftSlope = -1f, rightSlope = -3f)
        val b = Piece(2, 525, 100, 900, 325, 4000, 325f, 100f, leftSlope = -3f, rightSlope = 0f)
        assertEquals(1, Chaining.chains(listOf(a, b), w, h, p).size)
        // without slopes the same two pieces stay apart
        assertEquals(2, Chaining.chains(listOf(a.copy(rightSlope = 0f), b.copy(leftSlope = 0f)), w, h, p).size)
        // and a blob that is simply somewhere else is not pulled in by a slope
        val stray = Piece(3, 525, 600, 900, 640, 4000, 620f, 620f)
        assertEquals(2, Chaining.chains(listOf(a, stray), w, h, p).size)
    }

    @Test
    fun smallBlobsAndNarrowChainsAreNotACurve() {
        val digit = Piece(1, 300, 820, 318, 850, 150, 830f, 835f)                 // under the minimum area
        val stub = piece(2, 300, 500) { 400f }                                    // 200 px wide, under 40 percent
        assertEquals(ChainOutcome.NoCurveWideEnough, Chaining.pick(listOf(digit), w, h, axesBox, p))
        assertEquals(ChainOutcome.NoCurveWideEnough, Chaining.pick(listOf(digit, stub), w, h, axesBox, p))
        assertEquals(ChainOutcome.NoCurveWideEnough, Chaining.pick(emptyList(), w, h, axesBox, p))
    }

    @Test
    fun piecesFarApartInHeightOrInXDoNotChain() {
        val a = piece(1, 200, 500) { 300f }
        val jump = piece(2, 510, 800) { 300f + 0.2f * h }                         // end rows 180 px apart
        val far = piece(3, 500 + (0.1 * w).toInt(), 900) { 300f }                 // gap of 10 percent of the width
        assertEquals(2, Chaining.chains(listOf(a, jump), w, h, p).size)
        assertEquals(2, Chaining.chains(listOf(a, far), w, h, p).size)
        assertEquals(1, Chaining.chains(listOf(a, piece(4, 512, 800) { 310f }), w, h, p).size)
    }

    @Test
    fun aSecondStretchBesideTheCurveMeansTheCurveIsBroken() {
        // the right-hand third of the curve could not be joined (washed out by glare): do not return the rest as if whole
        val curve = piece(1, 200, 750) { 300f }
        val rest = piece(2, 900, 1100) { 520f }
        assertEquals(ChainOutcome.BrokenCurve, Chaining.pick(listOf(curve, rest), w, h, axesBox, p))
        // the check can be switched off, and a small blob beside the curve is no reason to ask again
        assertTrue(Chaining.pick(listOf(curve, rest), w, h, axesBox, p.copy(strayWidthFrac = 0.0)) is ChainOutcome.Curve)
        assertTrue(Chaining.pick(listOf(curve, piece(3, 900, 960) { 520f }), w, h, axesBox, p) is ChainOutcome.Curve)
    }

    @Test
    fun aShortPieceWhereTheCurveWasHeadingMeansTheCurveIsBroken() {
        val curve = piece(1, 200, 750) { 300f }
        // 61 px wide, 150 px further on, on the same row: too far to chain, too well placed to be a stray mark
        assertEquals(ChainOutcome.BrokenCurve, Chaining.pick(listOf(curve, piece(2, 900, 960) { 305f }), w, h, axesBox, p))
        // the same before the curve starts
        val late = piece(3, 400, 1000) { 300f }
        assertEquals(ChainOutcome.BrokenCurve, Chaining.pick(listOf(late, piece(4, 200, 260) { 295f }), w, h, axesBox, p))
    }

    @Test
    fun piecesTouchingThePhotoBorderAreNotTheCurve() {
        // a thumb in the corner or the edge of the table: wide, but it runs off the photo
        val table = Piece(1, 0, 400, 900, 440, 30000, 420f, 420f)
        assertEquals(ChainOutcome.NoCurveWideEnough, Chaining.pick(listOf(table), w, h, null, p))
        assertTrue(Chaining.pick(listOf(table), w, h, null, p.copy(dropBorderPieces = false)) is ChainOutcome.Curve)
        val bottom = Piece(2, 100, 860, 900, h - 1, 30000, 880f, 880f)
        assertEquals(0, Chaining.candidates(listOf(bottom), w, h, null, p).size)
    }

    @Test
    fun twoPiecesThatBothEndOnTheXAxisJoinAcrossIt() {
        // a parabola that touches the x axis: the stretch lying on the axis was erased with it
        val axis = AxisLine(800f, 150, 1090)
        val down = Piece(1, 200, 300, 450, 803, 4000, 300f, 799f, 0f, 1.5f)
        val up = Piece(2, 650, 300, 900, 803, 4000, 801f, 300f, -1.5f, 0f)
        assertEquals(2, Chaining.chains(listOf(down, up), w, h, p).size)
        assertEquals(1, Chaining.chains(listOf(down, up), w, h, p, axis).size)
        val out = Chaining.pick(listOf(down, up), w, h, axesBox, p, axis = axis)
        assertEquals(listOf(1, 2), (out as ChainOutcome.Curve).pieces.map { it.id })
        // not when the ends are away from the axis, and not across more than the allowed gap
        assertEquals(2, Chaining.chains(listOf(down, up), w, h, p, axis.copy(row = 700f)).size)
        assertEquals(2, Chaining.chains(listOf(down, up.copy(left = 800, right = 1050)), w, h, p, axis).size)
        assertEquals(2, Chaining.chains(listOf(down, up), w, h, p.copy(axisJoinGapFrac = 0.0), axis).size)
    }

    @Test
    fun anArrowheadOnTheAxisIsNotJoinedToACurveThatLandsThere() {
        val axis = 800f
        val hill = piece(1, 200, 800) { axis - 4f * 600f * ((it - 200) / 600f) * (1 - (it - 200) / 600f) }
        val head = Piece(2, 1040, 780, 1080, 820, 900, axis, axis)
        val out = Chaining.pick(listOf(hill, head), w, h, axesBox, p, refWidth = 950, axis = AxisLine(axis, 150, 1090))
        assertTrue(out.toString(), out is ChainOutcome.Curve)
        assertEquals(listOf(1), (out as ChainOutcome.Curve).pieces.map { it.id })
        // a second hill that also starts on the axis is still the same curve
        val next = piece(3, 900, 1090) { axis - 4f * 300f * ((it - 900) / 190f) * (1 - (it - 900) / 190f) }
        val both = Chaining.pick(listOf(hill, next), w, h, axesBox, p, refWidth = 950, axis = AxisLine(axis, 150, 1090))
        assertEquals(listOf(1, 3), (both as ChainOutcome.Curve).pieces.map { it.id })
    }

    @Test
    fun aPieceLeftOutThatCarriesTheCurveOnMeansItIsBroken() {
        val left = piece(1, 200, 800) { 600f - 0.3f * (it - 200) }
        val cutOff = piece(2, 812, w - 1) { 600f - 0.3f * (it - 200) }       // runs into the edge of the photo
        assertEquals(ChainOutcome.BrokenCurve, Chaining.pick(listOf(left, cutOff), w, h, axesBox, p))
        val thumb = piece(3, 812, w - 1) { 250f }                                // at the edge too, but not on the way
        assertTrue(Chaining.pick(listOf(left, thumb), w, h, axesBox, p) is ChainOutcome.Curve)
    }

    @Test
    fun aWordBesideTheCurveIsNotJoinedAndDoesNotBreakIt() {
        val line = piece(1, 200, 900) { 700f - 0.6f * (it - 200) }
        val ink = piece(2, 915, 1020) { 280f }
        val inline = Chaining.pick(listOf(line, ink), w, h, axesBox, p)
        assertEquals("a plain stroke there carries the curve on", listOf(1, 2), (inline as ChainOutcome.Curve).pieces.map { it.id })
        for (word in listOf(ink.copy(swings = 8), ink.copy(split = 0.5f))) {
            val out = Chaining.pick(listOf(line, word), w, h, axesBox, p)
            assertTrue(out.toString(), out is ChainOutcome.Curve)
            assertEquals(listOf(1), (out as ChainOutcome.Curve).pieces.map { it.id })
        }
    }

    @Test
    fun theTailOfADyingWaveIsKept() {
        // each half wave is shorter than the last; the final ones hardly leave the x axis on row 450
        val axis = AxisLine(450f, 150, 1100)
        val first = piece(1, 200, 440) { 450f - 250f * sin(PI * (it - 200) / 240.0).toFloat() }
        val second = piece(2, 452, 690) { 450f + 90f * sin(PI * (it - 452) / 238.0).toFloat() }
        val third = piece(3, 702, 900) { 450f - 24f * sin(PI * (it - 702) / 198.0).toFloat() }
        val out = Chaining.pick(listOf(first, second, third), w, h, axesBox, p, refWidth = 950, axis = axis)
        assertEquals(listOf(1, 2, 3), (out as ChainOutcome.Curve).pieces.map { it.id })
    }

    @Test
    fun theArrowedEndOfALineCutAtTheAxisIsNotTakenForWriting() {
        val axis = AxisLine(525f, 150, 1100)
        val line = piece(1, 260, 748) { 525f + 0.4f * (it - 750) }.copy(leftSlope = 0.4f, rightSlope = 0.4f)
        val end = piece(2, 757, 840) { 525f + 0.4f * (it - 750) }.copy(leftSlope = 0.4f, rightSlope = 0.4f, swings = 6, split = 0.1f)
        val out = Chaining.pick(listOf(line, end), w, h, axesBox, p, refWidth = 950, axis = axis)
        assertEquals(listOf(1, 2), (out as ChainOutcome.Curve).pieces.map { it.id })
    }
}
