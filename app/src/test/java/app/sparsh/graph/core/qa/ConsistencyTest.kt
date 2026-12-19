package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneInvariants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sparsh.curve.Pt

/** Two buttons must never give two different answers about the same line. */
class ConsistencyTest {
    private val anyDigit = Regex("[0-9\u0966-\u096F]")

    /** The count word in "How many peaks": "no", "one" .. "ten" or "more than ten". */
    private fun peaksInHowMany(s: Scene): String {
        val en = Resolvers.answer(Intent.HOW_MANY_PEAKS, s, null).en
        return when (en) {
            "There are no peaks." -> "no"
            "There is one peak." -> "one"
            else -> Regex("^There are (.+) peaks\\.$").find(en)?.groupValues?.get(1) ?: error("unexpected: $en")
        }
    }

    /** The count word in "Describe graph"; the overview leaves the sentence out when there is no peak. */
    private fun peaksInDescribe(s: Scene): String {
        val en = Resolvers.answer(Intent.DESCRIBE, s, null).en
        Regex("About (.+?) peaks?\\.").find(en)?.let { return it.groupValues[1] }
        if ("More than ten peaks." in en) return "more than ten"
        assertFalse(en, "peak" in en)
        return "no"
    }

    /** "up", "down" or "level" from each of the two buttons, for a line that is one straight stretch. */
    private fun describeWord(s: Scene): String = when (val en = Resolvers.answer(Intent.DESCRIBE, s, null).en) {
        "From the left, the line goes up." -> "up"
        "From the left, the line comes down." -> "down"
        "From the left, the line stays about level." -> "level"
        else -> error("unexpected: $en")
    }

    private fun upOrDownWord(s: Scene, fingerXN: Float): String = when (val en = Resolvers.answer(Intent.SLOPE_HERE, s, fingerXN).en) {
        "At your finger, moving right, the line goes up." -> "up"
        "At your finger, moving right, the line goes down." -> "down"
        "At your finger the line is about level." -> "level"
        else -> error("unexpected: $en")
    }

    @Test
    fun everyPracticeShapeHasOnePeakCount() {
        for (scene in FakeScenes.all()) {
            val name = scene.title?.text
            val marks = scene.landmarks.count { it.role == PointRole.PEAK }
            assertEquals(name, marks, Describe.summarise(scene).peaks)
            assertEquals(name, Phrases.countEn(marks).replace("zero", "no"), peaksInHowMany(scene))
            assertEquals(name, peaksInHowMany(scene), peaksInDescribe(scene))
            assertEquals(name, scene.landmarks.count { it.role == PointRole.TROUGH }, Describe.summarise(scene).troughs)
        }
        // and the counts themselves, so the loop cannot pass on four empty answers
        assertEquals("two", peaksInDescribe(FakeScenes.twoBumps()))
        assertEquals("two", peaksInDescribe(FakeScenes.sine()))
        assertEquals("no", peaksInDescribe(FakeScenes.lineThroughZero()))
        assertEquals("one", peaksInDescribe(FakeScenes.withGap()))
    }

    @Test
    fun aSmallSecondBumpIsCountedByBothButtonsOrByNeither() {
        // the second bump stands out by 0.06 of the plot height: a landmark, so both buttons count it
        val s = TestGraphs.graph(TestGraphs.pts(
            0.05f, 0.10f, 0.30f, 0.80f, 0.60f, 0.30f, 0.70f, 0.36f, 0.80f, 0.30f, 0.95f, 0.10f))
        assertTrue(SceneInvariants.validate(s).isEmpty())
        assertEquals("two", peaksInHowMany(s))
        assertEquals("two", peaksInDescribe(s))
        assertEquals(
            "From the left, the line goes up, then comes down, then goes up, then comes down. About two peaks. One dip.",
            Resolvers.answer(Intent.DESCRIBE, s, null).en)
        // a bump that stands out by only 0.03 is no landmark: neither button counts it
        val t = TestGraphs.graph(TestGraphs.pts(
            0.05f, 0.10f, 0.30f, 0.80f, 0.60f, 0.30f, 0.70f, 0.33f, 0.80f, 0.30f, 0.95f, 0.10f))
        assertEquals("one", peaksInHowMany(t))
        assertEquals("one", peaksInDescribe(t))
    }

    @Test
    fun aGentleStraightLineGoesUpForBothButtons() {
        val s = TestGraphs.graph(TestGraphs.pts(0.05f, 0.4f, 0.95f, 0.6f))
        assertEquals("From the left, the line goes up.", Resolvers.answer(Intent.DESCRIBE, s, null).en)
        assertEquals("At your finger, moving right, the line goes up.", Resolvers.answer(Intent.SLOPE_HERE, s, 0.5f).en)
        assertEquals("रेखा बाएँ से शुरू होकर ऊपर जाती है।", Resolvers.answer(Intent.DESCRIBE, s, null).hi)
        assertEquals("आपकी उँगली के पास, दाएँ चलने पर रेखा ऊपर जाती है।", Resolvers.answer(Intent.SLOPE_HERE, s, 0.5f).hi)
    }

    @Test
    fun describeAndUpOrDownAgreeOnEveryStraightLine() {
        // total rise from -0.8 to 0.8 of the plot height, across the whole plot and across short pieces of it
        val rises = listOf(-0.8f, -0.5f, -0.2f, -0.12f, -0.07f, -0.03f, 0f, 0.03f, 0.07f, 0.12f, 0.2f, 0.5f, 0.8f)
        val spans = listOf(0.05f to 0.95f, 0.2f to 0.7f, 0.4f to 0.55f, 0.45f to 0.5f)
        val seen = HashSet<String>()
        for ((x0, x1) in spans) for (rise in rises) {
            val s = TestGraphs.graph(listOf(Pt(x0, 0.5f - rise / 2), Pt(x1, 0.5f + rise / 2)))
            val overview = describeWord(s)
            seen += overview
            for (i in 0..10) {
                val finger = x0 + (x1 - x0) * i / 10f
                assertEquals("rise $rise from $x0 to $x1, finger at $finger", overview, upOrDownWord(s, finger))
            }
        }
        assertEquals(setOf("up", "down", "level"), seen)
    }

    @Test
    fun levelMeansLessThanATenthOfTheWidth() {
        assertEquals(1, Describe.trend(0.10f, 0.9f))
        assertEquals(0, Describe.trend(0.08f, 0.9f))
        assertEquals(-1, Describe.trend(-0.10f, 0.9f))
        assertEquals(0, Describe.trend(-0.08f, 0.9f))
        // a short stretch is judged as if it were as wide as the window, so pen wobble is not a direction
        assertEquals(0, Describe.trend(0.015f, 0.01f))
        assertEquals(1, Describe.trend(0.03f, 0.01f))
    }

    @Test
    fun aLevelStretchWithPenWobbleIsLevel() {
        // a line at half height that wanders by one percent of the plot height
        val wobble = List(91) { i -> Pt(0.05f + i * 0.01f, 0.5f + if (i % 2 == 0) 0.005f else -0.005f) }
        val s = TestGraphs.graph(wobble)
        assertEquals("level", describeWord(s))
        for (i in 0..18) assertEquals("level", upOrDownWord(s, 0.05f + i * 0.05f))
    }

    @Test
    fun upOrDownStillFollowsTheLineAroundAPeak() {
        val s = FakeScenes.twoBumps()
        assertEquals("up", upOrDownWord(s, 0.20f))
        assertEquals("level", upOrDownWord(s, 0.30f))            // on top of the tall bump
        assertEquals("down", upOrDownWord(s, 0.40f))
        assertEquals("up", upOrDownWord(s, 0.63f))
        assertEquals("down", upOrDownWord(s, 0.80f))
    }

    @Test
    fun countsAboveTenAreWordsNotDigits() {
        assertEquals("ten", Phrases.countEn(10))
        assertEquals("more than ten", Phrases.countEn(11))
        assertEquals("more than ten", Phrases.countEn(250))
        assertEquals("दस", Phrases.countHi(10))
        assertEquals("दस से अधिक", Phrases.countHi(11))
        assertEquals("zero", Phrases.countEn(0))

        // a shaky zigzag: twelve peaks, eleven dips, twenty four crossings of the x axis
        val zigzag = TestGraphs.graph(List(25) { i -> Pt(0.02f + i * 0.04f, if (i % 2 == 0) 0.3f else 0.7f) }, xAxisYN = 0.5f)
        assertTrue(SceneInvariants.validate(zigzag).isEmpty())
        assertEquals(12, zigzag.landmarks.count { it.role == PointRole.PEAK })
        assertEquals("There are more than ten peaks.", Resolvers.answer(Intent.HOW_MANY_PEAKS, zigzag, null).en)
        assertEquals("दस से अधिक शिखर हैं।", Resolvers.answer(Intent.HOW_MANY_PEAKS, zigzag, null).hi)
        assertEquals("more than ten", peaksInDescribe(zigzag))
        assertEquals(
            "From the left, the line goes up and down several times. More than ten peaks. More than ten dips. " +
                "It crosses the x axis more than ten times.",
            Resolvers.answer(Intent.DESCRIBE, zigzag, null).en)
        assertEquals(
            "रेखा बाएँ से शुरू होकर कई बार ऊपर नीचे होती है। दस से अधिक शिखर। दस से अधिक घाटियाँ। " +
                "x अक्ष को दस से अधिक बार काटती है।",
            Resolvers.answer(Intent.DESCRIBE, zigzag, null).hi)
        val cross = Resolvers.answer(Intent.WHERE_CROSS_X, zigzag, null).en
        assertTrue(cross, cross.startsWith("The line crosses the x axis more than ten times: "))
        for (intent in Intent.values()) {
            val a = Resolvers.answer(intent, zigzag, 0.4f, 0.5f)
            assertFalse("$intent: ${a.en}", anyDigit.containsMatchIn(a.en))
            assertFalse("$intent: ${a.hi}", anyDigit.containsMatchIn(a.hi))
        }
    }
}
