package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.AxisCal
import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sparsh.curve.Pt

class ResolversTest {
    private val digits = Regex("[0-9]")

    private fun verified(s: Scene): Scene = s.copy(
        state = SceneState.VERIFIED,
        frame = s.frame.copy(
            xAxis = AxisCal(0.0, 10.0, Source.TEACHER), yAxis = AxisCal(0.0, 50.0, Source.TEACHER)))

    @Test
    fun shapeOnlyNeverSpeaksADigit() {
        for (scene in FakeScenes.all()) {
            for (intent in Intent.values()) {
                val a = Resolvers.answer(intent, scene, 0.4f, 0.5f)
                assertFalse("$intent on ${scene.title?.text}: ${a.en}", digits.containsMatchIn(a.en))
                assertFalse("$intent on ${scene.title?.text}: ${a.hi}", digits.containsMatchIn(a.hi))
            }
        }
    }

    @Test
    fun ocrProposalAloneDoesNotUnlockNumbers() {
        val s = FakeScenes.twoBumps()
        val proposed = s.copy(frame = s.frame.copy(
            xAxis = AxisCal(0.0, 10.0, null), yAxis = AxisCal(0.0, 50.0, Source.OCR)))
        assertFalse(digits.containsMatchIn(Resolvers.answer(Intent.WHERE_PEAK, proposed, null).en))
        assertTrue(Resolvers.answer(Intent.VALUE_HERE, proposed, 0.3f).en.startsWith(Phrases.refusal.en))
    }

    @Test
    fun verifiedSpeaksNumbers() {
        val a = Resolvers.answer(Intent.WHERE_PEAK, verified(FakeScenes.twoBumps()), null)
        assertTrue(a.en, a.en.startsWith("The highest point is at x equals 3"))
        assertNotNull(a.target)
    }

    @Test
    fun twoBumpsAnswers() {
        val s = FakeScenes.twoBumps()
        assertEquals("There are two peaks.", Resolvers.answer(Intent.HOW_MANY_PEAKS, s, null).en)
        val peak = Resolvers.answer(Intent.WHERE_PEAK, s, null)
        assertEquals(0.30f, peak.target!!.x, 0.02f)
        assertTrue(peak.en, "third" in peak.en || "quarter" in peak.en)
        val d = Resolvers.answer(Intent.DESCRIBE, s, null).en
        assertTrue(d, d.startsWith("From the left, the line goes up, then comes down, then goes up, then comes down."))
        assertTrue(d, "About two peaks." in d)
    }

    @Test
    fun fingerQuestions() {
        val s = FakeScenes.lineThroughZero()
        assertEquals(Phrases.placeFinger.en, Resolvers.answer(Intent.SLOPE_HERE, s, null).en)
        assertEquals(Phrases.placeFinger.en, Resolvers.answer(Intent.SLOPE_HERE, s, Float.NaN).en)
        assertEquals("At your finger, moving right, the line goes up.", Resolvers.answer(Intent.SLOPE_HERE, s, 0.5f).en)
        val on = Resolvers.answer(Intent.WHERE_AM_I, s, 0.5f, Resolvers.curveYAt(s, 0.5f))
        assertTrue(on.en, on.en.startsWith("Your finger is on the line"))
        val below = Resolvers.answer(Intent.WHERE_AM_I, s, 0.5f, 0.05f)
        assertTrue(below.en, "above your finger" in below.en)
        val guide = Resolvers.answer(Intent.GUIDE_PEAK, FakeScenes.twoBumps(), 0.8f, 0.2f)
        assertEquals("The highest point is up and to the left of your finger.", guide.en)
    }

    @Test
    fun valueAtFinger_withoutAFinger_saysTheRefusalFirstUntilATeacherConfirms() {
        val said = Resolvers.answer(Intent.VALUE_HERE, FakeScenes.twoBumps(), null)
        assertEquals("${Phrases.refusal.en} ${Phrases.placeFinger.en}", said.en)
        assertEquals("${Phrases.refusal.hi} ${Phrases.placeFinger.hi}", said.hi)
        assertTrue(said.en, said.en.none { it.isDigit() })
    }

    @Test
    fun gapAndCrossings() {
        val gap = FakeScenes.withGap()
        assertEquals(Phrases.noLineHere.en, Resolvers.answer(Intent.VALUE_HERE, gap, 0.5f).en)
        assertNull(Resolvers.curveYAt(gap, 0.5f))
        assertTrue("break" in Resolvers.answer(Intent.DESCRIBE, gap, null).en)
        val c = Resolvers.answer(Intent.WHERE_CROSS_X, FakeScenes.sine(), null).en
        assertTrue(c, c.startsWith("The line crosses the x axis"))
    }

    @Test
    fun matcherFollowsTheFixedOrder() {
        assertEquals(Intent.GUIDE_PEAK, IntentMatcher.match("सबसे ऊँचे बिंदु तक ले चलो"))
        assertEquals(Intent.WHERE_PEAK, IntentMatcher.match("सबसे ऊंचा बिंदु कहां है"))
        assertEquals(Intent.WHERE_TROUGH, IntentMatcher.match("सबसे नीचा बिंदु कहाँ है"))
        assertEquals(Intent.WHERE_CROSS_X, IntentMatcher.match("ग्राफ कहाँ काटता है"))
        assertEquals(Intent.DRAW_BACK, IntentMatcher.match("अब मेरी बारी"))
        assertNull(IntentMatcher.match("[unk]"))
        assertNull(IntentMatcher.match(""))
        for (i in Intent.values()) assertEquals(i, IntentMatcher.match(Phrases.label(i).hi))
    }

    @Test
    fun numbersAreRoundedToTheAxisRange() {
        assertEquals("3", Phrases.number(3.04, 50.0))
        assertEquals("2.5", Phrases.number(2.49, 10.0))
        assertEquals("0.25", Phrases.number(0.251, 1.0))
        assertEquals("0", Phrases.number(-0.001, 10.0))
    }

    /** A wave of several cycles is steep and narrow: the window around the finger must not reach over a crest. */
    @Test
    fun upOrDown_onANarrowWave_isTheDirectionUnderTheFinger() {
        val wave = List(400) { i -> val x = 0.055f + 0.9f * i / 399f; Pt(x, 0.5f + 0.3f * kotlin.math.sin(2 * Math.PI * (x - 0.055) / 0.26 + 0.6).toFloat()) }
        val s = TestGraphs.graph(wave)
        val turns = s.landmarks.filter { it.role == PointRole.PEAK || it.role == PointRole.TROUGH }.map { it.at.x }
        assertTrue("the wave should have several turns: $turns", turns.size >= 5)
        for (i in 2 until wave.size - 2) {
            val x = wave[i].x
            if (turns.any { kotlin.math.abs(it - x) < 0.02f }) continue
            val want = if (wave[i + 1].y > wave[i - 1].y) "goes up" else "goes down"
            val said = Resolvers.answer(Intent.SLOPE_HERE, s, x).en
            assertTrue("at x $x: $said, expected $want", want in said)
        }
        val first = Resolvers.answer(Intent.SLOPE_HERE, s, wave.first().x).en
        assertTrue(first, "goes up" in first)
    }

    @Test
    fun aLevelStretchIsCalledLevelInHindiToo() {
        val said = Resolvers.answer(Intent.DESCRIBE, TestGraphs.graph(TestGraphs.pts(0f, 0.1f, 0.5f, 0.6f, 1f, 0.6f)), null)
        val flat = Resolvers.answer(Intent.DESCRIBE, TestGraphs.graph(TestGraphs.pts(0f, 0.5f, 1f, 0.5f)), null)
        assertTrue(flat.en, "stays about level" in flat.en)
        assertTrue(flat.hi, "समतल" in flat.hi)
        assertTrue(said.hi, "सीधी" !in said.hi)
    }

    @Test
    fun aFingerTouchingASteepPartIsOnTheLine() {
        // the line climbs almost the whole height over a twentieth of the width
        val s = TestGraphs.graph(TestGraphs.pts(0.05f, 0.1f, 0.475f, 0.1f, 0.525f, 0.9f, 0.95f, 0.9f))
        val glass = Resolvers.Glass(120f, 60f, 2.5f)
        // 1.2 mm to the right of the line, but a fifth of the height below it
        val touching = Resolvers.answer(Intent.WHERE_AM_I, s, 0.51f, 0.5f, glass)
        assertTrue(touching.en, "on the line" in touching.en)
        val beside = Resolvers.answer(Intent.WHERE_AM_I, s, 0.56f, 0.5f, glass)
        assertFalse(beside.en, "on the line" in beside.en)
        // the size of the plot is not known yet: the older rule, by height alone
        assertFalse("on the line" in Resolvers.answer(Intent.WHERE_AM_I, s, 0.51f, 0.5f).en)
    }
}
