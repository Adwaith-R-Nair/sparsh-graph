package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.SceneInvariants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sparsh.curve.Pt

/** "Highest point" and "Lowest point" must look at the whole line, its two ends included. */
class ExtremePointTest {
    // A rising line with one small bump on the way up. The bump is a peak landmark; the top is the right end.
    private val risingWithBump = TestGraphs.graph(
        TestGraphs.pts(0.05f, 0.10f, 0.40f, 0.45f, 0.45f, 0.52f, 0.50f, 0.44f, 0.95f, 0.90f))

    // Up to a hump, down, then up past the hump: the review's S shaped example.
    private val sShape = TestGraphs.graph(TestGraphs.pts(0.05f, 0.10f, 0.30f, 0.50f, 0.60f, 0.30f, 0.95f, 0.90f))

    @Test
    fun twoBumpsLowestPointIsAtAnEnd() {
        val s = FakeScenes.twoBumps()
        // the dip between the bumps is a trough landmark, but both ends of the line are lower
        val dip = s.landmarks.single { it.role == PointRole.TROUGH }.at
        val a = Resolvers.answer(Intent.WHERE_TROUGH, s, null)
        assertEquals(0.96f, a.target!!.x, 1e-4f)
        assertTrue("end ${a.target!!.y} dip ${dip.y}", a.target!!.y < dip.y - 0.05f)
        assertEquals("The lowest point is at the right edge, near the bottom.", a.en)
        assertEquals("सबसे नीचा बिंदु दाएँ किनारे पर, निचले किनारे के पास है।", a.hi)
    }

    @Test
    fun twoBumpsHighestPointIsStillTheTallBump() {
        val s = FakeScenes.twoBumps()
        val a = Resolvers.answer(Intent.WHERE_PEAK, s, null)
        val tall = s.landmarks.filter { it.role == PointRole.PEAK }.maxByOrNull { it.at.y }!!.at
        assertEquals(tall, a.target)
    }

    @Test
    fun risingLineWithASmallBumpHasItsHighestPointAtTheRightEnd() {
        assertTrue(SceneInvariants.validate(risingWithBump).isEmpty())
        assertEquals(Pt(0.45f, 0.52f), risingWithBump.landmarks.single { it.role == PointRole.PEAK }.at)
        val top = Resolvers.answer(Intent.WHERE_PEAK, risingWithBump, null)
        assertEquals(Pt(0.95f, 0.90f), top.target)
        assertEquals("The highest point is at the right edge, near the top.", top.en)
        assertEquals("सबसे ऊँचा बिंदु दाएँ किनारे पर, ऊपरी किनारे के पास है।", top.hi)
        val low = Resolvers.answer(Intent.WHERE_TROUGH, risingWithBump, null)
        assertEquals(Pt(0.05f, 0.10f), low.target)
        assertEquals("The lowest point is at the left edge, near the bottom.", low.en)
    }

    @Test
    fun sShapeNamesTheEndsNotTheInnerTurns() {
        assertEquals(Pt(0.30f, 0.50f), sShape.landmarks.single { it.role == PointRole.PEAK }.at)
        assertEquals(Pt(0.60f, 0.30f), sShape.landmarks.single { it.role == PointRole.TROUGH }.at)
        val top = Resolvers.answer(Intent.WHERE_PEAK, sShape, null)
        assertEquals(Pt(0.95f, 0.90f), top.target)
        assertEquals("The highest point is at the right edge, near the top.", top.en)
        val low = Resolvers.answer(Intent.WHERE_TROUGH, sShape, null)
        assertEquals(Pt(0.05f, 0.10f), low.target)
        assertEquals("The lowest point is at the left edge, near the bottom.", low.en)
    }

    @Test
    fun verifiedNumbersAreThoseOfTheEndNotOfTheBump() {
        val v = TestGraphs.verified(risingWithBump, 0.0, 10.0, 0.0, 50.0)
        assertEquals("The highest point is at x equals 9.5, y equals 45.", Resolvers.answer(Intent.WHERE_PEAK, v, null).en)
        assertEquals("The lowest point is at x equals 0.5, y equals 5.", Resolvers.answer(Intent.WHERE_TROUGH, v, null).en)
    }

    @Test
    fun wayToThePeakLeadsToTheSamePoint() {
        // finger on the small bump: the highest point is further on, at the right end
        val fromBump = Resolvers.answer(Intent.GUIDE_PEAK, risingWithBump, 0.45f, 0.52f)
        assertEquals("The highest point is up and to the right of your finger.", fromBump.en)
        assertEquals(Pt(0.95f, 0.90f), fromBump.target)
        val there = Resolvers.answer(Intent.GUIDE_PEAK, risingWithBump, 0.94f, 0.89f)
        assertEquals("Your finger is at the highest point.", there.en)
    }

    @Test
    fun aFlatTopIsNamedAtItsLandmark() {
        // the top is level from 0.4 to 0.6; the peak landmark sits in the middle of it, where the cue is felt
        val hump = TestGraphs.graph(TestGraphs.pts(0.1f, 0.2f, 0.4f, 0.8f, 0.5f, 0.8f, 0.6f, 0.8f, 0.9f, 0.2f))
        val mark = hump.landmarks.single { it.role == PointRole.PEAK }.at
        assertEquals(Pt(0.5f, 0.8f), mark)
        assertEquals(mark, Resolvers.extremePoint(hump, highest = true))
    }

    @Test
    fun noLineGivesNoPoint() {
        val empty = TestGraphs.graph()
        assertNull(Resolvers.extremePoint(empty, highest = true))
        assertNull(Resolvers.extremePoint(empty, highest = false))
        assertEquals("No line was found on this graph.", Resolvers.answer(Intent.WHERE_PEAK, empty, null).en)
    }

    @Test
    fun aTurnThatIsOnlyAlmostTheExtremeDoesNotStandInForIt() {
        // a peak at 0.30 that is a hair lower than the right end: the two are different places
        val s = TestGraphs.graph(TestGraphs.pts(0.05f, 0.1f, 0.30f, 0.79f, 0.60f, 0.3f, 0.95f, 0.80f))
        assertEquals(Pt(0.95f, 0.80f), Resolvers.extremePoint(s, highest = true))
        val low = TestGraphs.graph(TestGraphs.pts(0.05f, 0.9f, 0.30f, 0.21f, 0.60f, 0.7f, 0.95f, 0.20f))
        assertEquals(Pt(0.95f, 0.20f), Resolvers.extremePoint(low, highest = false))
    }
}
