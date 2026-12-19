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
}
