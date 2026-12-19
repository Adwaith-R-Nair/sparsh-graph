package app.sparsh.graph.core.score

import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sparsh.curve.CurveMath
import sparsh.curve.Pt

class DrawBackScorerTest {
    private val target = FakeScenes.twoBumps().curves
    private val targetPts = target.flatMap { it.points }

    /** A finger-like copy of the target: about 120 samples, left to right. */
    private fun copy(n: Int = 120, f: (Pt) -> Pt = { it }): List<Pt> =
        CurveMath.resampleByX(targetPts, n).map(f)

    @Test fun identicalCurveScores100() {
        val r = DrawBackScorer.score(target, targetPts)
        assertTrue(r.complete)
        assertEquals(100, r.score)
        assertEquals(1f, r.coverage, 1e-4f)
        assertEquals(0f, r.offsetY, 1e-4f)
        assertEquals(0f, r.largestMiss, 1e-3f)
        assertEquals("Match 100 percent.", r.feedbackEn)
        assertEquals("मिलान 100 प्रतिशत।", r.feedbackHi)
    }

    @Test fun jitteryCopyScoresAtLeast80() {
        val rnd = Random(7)
        // Plus or minus 1.5 percent of the plot in both directions.
        val drawn = copy { Pt(it.x + (rnd.nextFloat() - 0.5f) * 0.03f, it.y + (rnd.nextFloat() - 0.5f) * 0.03f) }
        val r = DrawBackScorer.score(target, drawn)
        assertTrue(r.complete)
        assertTrue("score was ${r.score}", r.score >= 80)
    }

    @Test fun rightToLeftStrokeScoresTheSame() {
        val r = DrawBackScorer.score(target, copy().reversed())
        assertTrue(r.complete)
        assertTrue("score was ${r.score}", r.score >= 95)
        assertTrue(r.largestMiss < 0.03f)
    }

    @Test fun flatLineScoresLow() {
        val drawn = List(100) { Pt(0.04f + 0.92f * it / 99f, 0.4f) }
        val r = DrawBackScorer.score(target, drawn)
        assertTrue(r.complete)
        assertTrue("score was ${r.score}", r.score <= 30)
    }

    @Test fun parabolaAgainstSineScoresLow() {
        val sine = FakeScenes.sine().curves
        val drawn = List(100) {
            val x = 0.04f + 0.92f * it / 99f
            Pt(x, 0.1f + 3.2f * (x - 0.5f) * (x - 0.5f))
        }
        val r = DrawBackScorer.score(sine, drawn)
        assertTrue(r.complete)
        assertTrue("score was ${r.score}", r.score <= 30)
    }

    @Test fun invertedCopyScoresLow() {
        val r = DrawBackScorer.score(target, copy { Pt(it.x, 1f - it.y) })
        assertTrue(r.complete)
        assertTrue("score was ${r.score}", r.score <= 30)
    }

    @Test fun shortPartialStrokeIsIncomplete() {
        val drawn = copy().filter { it.x < 0.45f }
        assertTrue(drawn.size >= 20)
        val r = DrawBackScorer.score(target, drawn)
        assertFalse(r.complete)
        assertEquals(0, r.score)
        assertTrue(r.coverage < 0.6f)
        assertEquals("पूरे ग्राफ़ पर रेखा खींचिए।", r.feedbackHi)
        assertEquals("Draw across the whole graph.", r.feedbackEn)
    }

    @Test fun tooFewSamplesIsIncomplete() {
        val r = DrawBackScorer.score(target, copy(n = 3))
        assertFalse(r.complete)
        assertEquals(1f, r.coverage, 1e-3f)
        assertFalse(DrawBackScorer.score(target, emptyList()).complete)
        assertFalse(DrawBackScorer.score(emptyList(), copy()).complete)
    }

    @Test fun shapeShiftedUpIsScoredAfterOffsetRemoval() {
        val r = DrawBackScorer.score(target, copy { Pt(it.x, it.y + 0.1f) })
        assertTrue(r.complete)
        assertTrue("score was ${r.score}", r.score >= 90)
        assertEquals(0.1f, r.offsetY, 0.01f)
        // 0.1 is the limit, not past it: no offset sentence yet.
        val higher = DrawBackScorer.score(target, copy { Pt(it.x, it.y + 0.13f) })
        assertTrue(higher.score >= 90)
        assertEquals(0.13f, higher.offsetY, 0.01f)
        assertTrue(higher.feedbackHi.endsWith("आपकी रेखा थोड़ी ऊपर है।"))
        assertTrue(higher.feedbackEn.endsWith("Your line is a little high."))
        assertTrue(higher.feedbackEn.startsWith("Match "))
    }

    @Test fun shapeShiftedDownSaysLow() {
        val arch = listOf(PathEl("c1", PathRole.CURVE,
            List(100) { val x = 0.05f + 0.9f * it / 99f; Pt(x, 0.3f + 0.6f * sin(PI.toFloat() * x)) }))
        val drawn = arch[0].points.map { Pt(it.x, it.y - 0.15f) }
        val r = DrawBackScorer.score(arch, drawn)
        assertTrue(r.score >= 90)
        assertEquals(-0.15f, r.offsetY, 0.01f)
        assertTrue(r.feedbackHi.endsWith("आपकी रेखा थोड़ी नीचे है।"))
        assertTrue(r.feedbackEn.endsWith("Your line is a little low."))
    }

    @Test fun targetWithAGapIsJoinedInXOrder() {
        val gap = FakeScenes.withGap().curves
        assertEquals(2, gap.size)
        val drawn = List(100) { val x = 0.05f + 0.9f * it / 99f; Pt(x, 0.15f + 0.7f * sin(PI.toFloat() * x)) }
        val r = DrawBackScorer.score(gap.reversed(), drawn)   // order of the list must not matter
        assertTrue(r.complete)
        assertTrue("score was ${r.score}", r.score >= 85)
    }

    @Test fun theRightShapeFarFromItsPlaceIsNotCalledALittleLow() {
        val wave = listOf(PathEl("c1", PathRole.CURVE, List(100) { Pt(it / 99f, 0.8f + 0.05f * sin(it / 8.0).toFloat()) }))
        val drawn = wave[0].points.map { Pt(it.x, it.y - 0.6f) }
        val low = DrawBackScorer.score(wave, drawn)
        assertTrue(low.feedbackEn, low.feedbackEn.endsWith(DrawBackScorer.EN_MUCH_LOW))
        assertTrue(low.feedbackHi, low.feedbackHi.endsWith(DrawBackScorer.HI_MUCH_LOW))
        val high = DrawBackScorer.score(listOf(PathEl("c1", PathRole.CURVE, drawn)), wave[0].points)
        assertTrue(high.feedbackEn, high.feedbackEn.endsWith(DrawBackScorer.EN_MUCH_HIGH))
    }

    /** A fast stroke across the whole graph is a dozen touch points. It must be scored, not called too short. */
    @Test fun aQuickStrokeWithFewPointsIsScored() {
        val r = DrawBackScorer.score(target, copy(12))
        assertTrue(r.feedbackEn, r.complete)
        assertTrue("score was ${r.score}", r.score >= 60)
    }

    /** The shape is judged apart from the place, so neither language may call a badly placed line a match. */
    @Test fun theMuchTooHighSentenceNeverClaimsTheShapeIsRight() {
        for (s in listOf(DrawBackScorer.HI_MUCH_HIGH, DrawBackScorer.HI_MUCH_LOW)) {
            assertTrue(s, s.startsWith("यह मिलान केवल आकार का है।"))
        }
        val line = listOf(PathEl("c1", PathRole.CURVE, List(100) { Pt(it / 99f, 0.2f + 0.08f * sin(it / 8.0).toFloat()) }))
        val other = List(100) { Pt(it / 99f, 0.95f - 0.4f * it / 99f) }
        val r = DrawBackScorer.score(line, other)
        assertTrue("score was ${r.score}", r.score < 60)
        assertTrue(r.feedbackHi, r.feedbackHi.endsWith(DrawBackScorer.HI_MUCH_HIGH))
    }
}
