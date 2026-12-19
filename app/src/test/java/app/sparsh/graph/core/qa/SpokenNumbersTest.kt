package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.AxisCal
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneInvariants
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The numbers the app speaks on a graph a teacher has confirmed, checked value by value against graphs
 * whose axis values are known. A swap of the two ends of an axis, a y axis read upside down or a lost
 * minus sign fails here.
 */
class SpokenNumbersTest {
    private val anyDigit = Regex("[0-9\u0966-\u096F]")

    private fun en(intent: Intent, s: Scene, fingerXN: Float? = null) = Resolvers.answer(intent, s, fingerXN, 0.5f).en
    private fun hi(intent: Intent, s: Scene, fingerXN: Float? = null) = Resolvers.answer(intent, s, fingerXN, 0.5f).hi

    // A straight line from the bottom left corner of the plot to the top right corner.
    // x runs from -10 to 10 and y from -1 to 3, so the x axis (y = 0) is a quarter of the way up.
    private val lineShape = TestGraphs.graph(TestGraphs.pts(0f, 0f, 0.5f, 0.5f, 1f, 1f), xAxisYN = 0.25f)
    private val line = TestGraphs.verified(lineShape, -10.0, 10.0, -1.0, 3.0)

    // Up, down, up, down. x runs from -2 to 2 and y from -0.025 to 0.025, so the x axis is halfway up.
    private val waveShape = TestGraphs.graph(
        TestGraphs.pts(0f, 0.2f, 0.3f, 0.8f, 0.5f, 0.4f, 0.75f, 0.6f, 1f, 0.1f), xAxisYN = 0.5f)
    private val wave = TestGraphs.verified(waveShape, -2.0, 2.0, -0.025, 0.025)

    // The same straight line on small decimal axes: x from 0 to 0.5, y from -0.2 to 0.2.
    private val smallShape = TestGraphs.graph(TestGraphs.pts(0f, 0f, 0.5f, 0.5f, 1f, 1f), xAxisYN = 0.5f)
    private val small = TestGraphs.verified(smallShape, 0.0, 0.5, -0.2, 0.2)

    @Test
    fun theTestGraphsAreValidScenes() {
        for (s in listOf(line, wave, small)) {
            assertTrue(SceneInvariants.validate(s).toString(), SceneInvariants.validate(s).isEmpty())
            assertTrue(Resolvers.numbersAllowed(s))
        }
        assertEquals(1, line.landmarks.count { it.role == PointRole.X_CROSSING })
        assertEquals(4, wave.landmarks.count { it.role == PointRole.X_CROSSING })
        assertEquals(2, wave.landmarks.count { it.role == PointRole.PEAK })
    }

    @Test
    fun highestAndLowestPointSpeakBothValues() {
        assertEquals("The highest point is at x equals 10, y equals 3.", en(Intent.WHERE_PEAK, line))
        assertEquals("The lowest point is at x equals -10, y equals -1.", en(Intent.WHERE_TROUGH, line))
        assertEquals("सबसे ऊँचा बिंदु x बराबर 10, y बराबर 3 पर है।", hi(Intent.WHERE_PEAK, line))
        assertEquals("सबसे नीचा बिंदु x बराबर -10, y बराबर -1 पर है।", hi(Intent.WHERE_TROUGH, line))

        assertEquals("The highest point is at x equals -0.8, y equals 0.015.", en(Intent.WHERE_PEAK, wave))
        assertEquals("The lowest point is at x equals 2, y equals -0.02.", en(Intent.WHERE_TROUGH, wave))

        assertEquals("The highest point is at x equals 0.5, y equals 0.2.", en(Intent.WHERE_PEAK, small))
        assertEquals("The lowest point is at x equals 0, y equals -0.2.", en(Intent.WHERE_TROUGH, small))
    }

    @Test
    fun everyCrossingOfTheXAxisIsSpokenWithItsValue() {
        assertEquals("The line crosses the x axis one time: x equals -5.", en(Intent.WHERE_CROSS_X, line))
        assertEquals("रेखा x अक्ष को एक बार काटती है: x बराबर -5।", hi(Intent.WHERE_CROSS_X, line))
        assertEquals(
            "The line crosses the x axis four times: x equals -1.4; x equals -0.2; x equals 0.5; x equals 1.2.",
            en(Intent.WHERE_CROSS_X, wave))
        assertEquals(
            "रेखा x अक्ष को चार बार काटती है: x बराबर -1.4; x बराबर -0.2; x बराबर 0.5; x बराबर 1.2।",
            hi(Intent.WHERE_CROSS_X, wave))
        assertEquals("The line crosses the x axis one time: x equals 0.25.", en(Intent.WHERE_CROSS_X, small))
    }

    @Test
    fun valueAtTheFingerIsTheValueOfTheLineThere() {
        assertEquals("At your finger the line is at x equals 5, y equals 2.", en(Intent.VALUE_HERE, line, 0.75f))
        assertEquals("आपकी उँगली के पास रेखा x बराबर 5, y बराबर 2 पर है।", hi(Intent.VALUE_HERE, line, 0.75f))
        assertEquals("At your finger the line is at x equals 0, y equals 1.", en(Intent.VALUE_HERE, line, 0.5f))
        assertEquals("At your finger the line is at x equals -8, y equals -0.6.", en(Intent.VALUE_HERE, line, 0.1f))
        assertEquals("At your finger the line is at x equals -10, y equals -1.", en(Intent.VALUE_HERE, line, 0f))
        assertEquals("At your finger the line is at x equals 10, y equals 3.", en(Intent.VALUE_HERE, line, 1f))

        assertEquals("At your finger the line is at x equals 0.4, y equals -0.001.", en(Intent.VALUE_HERE, wave, 0.6f))
        assertEquals("At your finger the line is at x equals -2, y equals -0.015.", en(Intent.VALUE_HERE, wave, 0f))
        assertEquals("At your finger the line is at x equals -0.8, y equals 0.015.", en(Intent.VALUE_HERE, wave, 0.3f))

        assertEquals("At your finger the line is at x equals 0.15, y equals -0.08.", en(Intent.VALUE_HERE, small, 0.3f))
    }

    @Test
    fun theSameQuestionsWithoutConfirmationSpeakNoDigit() {
        val fingers = listOf(null, 0f, 0.1f, 0.3f, 0.5f, 0.6f, 0.75f, 1f)
        for (verified in listOf(line, wave, small)) {
            val teacher = verified.frame.xAxis!!
            val unconfirmed = listOf(
                // the axis values are still in the scene, but the state says they were not confirmed
                verified.copy(state = SceneState.SHAPE_ONLY),
                // a state of VERIFIED alone is not enough: both axes must carry the teacher's confirmation
                verified.copy(frame = verified.frame.copy(xAxis = teacher.copy(confirmedBy = Source.OCR))),
                verified.copy(frame = verified.frame.copy(yAxis = verified.frame.yAxis!!.copy(confirmedBy = null))),
                verified.copy(frame = verified.frame.copy(xAxis = AxisCal(teacher.valueAt0, teacher.valueAt1, Source.MODEL))),
                verified.copy(frame = verified.frame.copy(yAxis = null)))
            for (s in unconfirmed) {
                assertFalse(Resolvers.numbersAllowed(s))
                for (intent in Intent.values()) for (f in fingers) {
                    val a = Resolvers.answer(intent, s, f, 0.5f)
                    assertFalse("$intent at $f: ${a.en}", anyDigit.containsMatchIn(a.en))
                    assertFalse("$intent at $f: ${a.hi}", anyDigit.containsMatchIn(a.hi))
                }
            }
            // and the confirmed graph does speak digits for the same three questions
            for (intent in listOf(Intent.WHERE_PEAK, Intent.WHERE_TROUGH, Intent.WHERE_CROSS_X)) {
                assertTrue(anyDigit.containsMatchIn(Resolvers.answer(intent, verified, null).en))
            }
            assertTrue(anyDigit.containsMatchIn(Resolvers.answer(Intent.VALUE_HERE, verified, 0.3f).en))
        }
    }

    @Test
    fun withoutConfirmationTheValueQuestionSaysWhy() {
        val s = line.copy(state = SceneState.SHAPE_ONLY)
        val a = en(Intent.VALUE_HERE, s, 0.75f)
        assertEquals(Phrases.refusal.en + " At your finger the line is about three quarters of the way up.", a)
        assertEquals("The highest point is at the right edge, at the top.", en(Intent.WHERE_PEAK, s))
        assertEquals("The line crosses the x axis one time: about a quarter of the way across.", en(Intent.WHERE_CROSS_X, s))
    }
}
