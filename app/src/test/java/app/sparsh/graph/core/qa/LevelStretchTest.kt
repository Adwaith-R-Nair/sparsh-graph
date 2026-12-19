package app.sparsh.graph.core.qa

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import sparsh.curve.Pt

/** "Describe graph" must name the level parts of a line. A distance-time graph is mostly made of them. */
class LevelStretchTest {
    /** Straight stretches between the given corners, with a point every hundredth of the width, as the app stores them. */
    private fun corners(vararg xy: Float): List<Pt> {
        val c = TestGraphs.pts(*xy)
        val out = ArrayList<Pt>()
        for (i in 1 until c.size) {
            val n = ((c[i].x - c[i - 1].x) * 100).toInt().coerceAtLeast(1)
            for (k in 0 until n) out += Pt(c[i - 1].x + (c[i].x - c[i - 1].x) * k / n, c[i - 1].y + (c[i].y - c[i - 1].y) * k / n)
        }
        return out + c.last()
    }

    private fun first(vararg paths: List<Pt>): String =
        Resolvers.answer(Intent.DESCRIBE, TestGraphs.graph(*paths), null).en.substringBefore(".")

    @Test
    fun aLineThatRisesAndThenStandsStill() {
        assertEquals("From the left, the line goes up, then stays about level",
            first(corners(0.05f, 0.1f, 0.5f, 0.8f, 0.95f, 0.8f)))
        assertEquals("From the left, the line stays about level, then comes down",
            first(corners(0.05f, 0.8f, 0.5f, 0.8f, 0.95f, 0.1f)))
    }

    @Test
    fun aRestInTheMiddleOfAJourney() {
        assertEquals("From the left, the line goes up, then stays about level, then goes up",
            first(corners(0.05f, 0.1f, 0.35f, 0.5f, 0.65f, 0.5f, 0.95f, 0.9f)))
    }

    @Test
    fun aTrapeziumHasALevelTop() {
        assertEquals("From the left, the line goes up, then stays about level, then comes down",
            first(corners(0.05f, 0.1f, 0.3f, 0.8f, 0.7f, 0.8f, 0.95f, 0.1f)))
    }

    @Test
    fun aHandDrawnLevelPartWobblesALittle() {
        val drawn = corners(0.05f, 0.1f, 0.5f, 0.8f, 0.95f, 0.81f).map { Pt(it.x, it.y + 0.005f * sin(it.x * 60).toFloat()) }
        assertEquals("From the left, the line goes up, then stays about level", first(drawn))
    }

    @Test
    fun aRoundedTopIsNotALevelPart() {
        for (height in listOf(0.25f, 0.3f, 0.6f)) {
            val arch = List(181) { Pt(0.05f + it * 0.005f, 0.1f + height * sin(PI * it / 180).toFloat()) }
            assertEquals("From the left, the line goes up, then comes down", first(arch))
        }
    }

    @Test
    fun aStaircaseDoesNotGoUpAndDown() {
        val stairs = corners(0f, 0.1f, 0.26f, 0.1f, 0.30f, 0.4f, 0.57f, 0.4f, 0.61f, 0.7f, 0.88f, 0.7f, 0.92f, 0.9f, 1f, 0.95f)
        assertEquals("From the left, the line goes up in steps", first(stairs))
        assertFalse("ऊपर नीचे" in Resolvers.answer(Intent.DESCRIBE, TestGraphs.graph(stairs), null).hi)
    }

    @Test
    fun aLevelPartIsNotCarriedAcrossAGap() {
        assertEquals("From the left, the line goes up, then comes down",
            first(corners(0.05f, 0.1f, 0.4f, 0.8f), corners(0.6f, 0.8f, 0.95f, 0.1f)))
    }

    @Test
    fun aJourneyWithThreeRestsTurnsOnlyOnce() {
        val trip = corners(0.04f, 0.10f, 0.09f, 0.45f, 0.35f, 0.45f, 0.40f, 0.85f, 0.66f, 0.85f, 0.70f, 0.10f, 0.96f, 0.10f)
        assertEquals("From the left, the line goes up, then comes down, with level parts in between", first(trip))
    }

    @Test
    fun aSmallHumpOnALevelLineIsNamedBothWays() {
        val hump = corners(0.04f, 0.3f, 0.715f, 0.3f, 0.75f, 0.38f, 0.785f, 0.3f, 0.96f, 0.3f)
        val said = first(hump)
        assertEquals("From the left, the line stays about level, then goes up, then comes down", said)
    }

    @Test
    fun aStepAndAShallowArchAreNotCalledLevelOnly() {
        assertEquals("From the left, the line stays about level, then goes up, then stays about level",
            first(corners(0.04f, 0.3f, 0.5f, 0.3f, 0.52f, 0.39f, 0.96f, 0.39f)))
        val arch = List(181) { Pt(0.05f + it * 0.005f, 0.3f + 0.08f * sin(PI * it / 180).toFloat()) }
        assertEquals("From the left, the line goes up, then stays about level, then comes down", first(arch))
    }

    @Test
    fun aLevelTopIsAPartAndNotOnePoint() {
        val s = TestGraphs.graph(corners(0.05f, 0.1f, 0.55f, 0.7f, 0.95f, 0.7f))
        val top = Resolvers.answer(Intent.WHERE_PEAK, s, null)
        assertEquals("The highest part of the line is level. It starts about halfway across and ends at the right edge, about two thirds of the way up.", top.en)
        assertEquals("The lowest point is at the left edge, near the bottom.", Resolvers.answer(Intent.WHERE_TROUGH, s, null).en)
        val v = Resolvers.answer(Intent.WHERE_PEAK, TestGraphs.verified(s, 0.0, 20.0, 0.0, 50.0), null)
        assertEquals("The highest part of the line is level. It starts at x equals 11 and ends at x equals 19, y equals 35.", v.en)
        assertEquals("रेखा का सबसे ऊँचा हिस्सा समतल है। वह x बराबर 11 पर शुरू होता है और x बराबर 19 पर खत्म होता है, y बराबर 35।", v.hi)
        // anywhere on the level part is the highest point
        assertEquals("Your finger is at the highest point.", Resolvers.answer(Intent.GUIDE_PEAK, s, 0.9f, 0.7f).en)
        assertEquals("The highest point is up and to the right of your finger.", Resolvers.answer(Intent.GUIDE_PEAK, s, 0.2f, 0.3f).en)
    }
}
