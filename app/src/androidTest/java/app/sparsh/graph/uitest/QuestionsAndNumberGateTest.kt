package app.sparsh.graph.uitest

import android.view.accessibility.AccessibilityManager
import app.sparsh.graph.Spoken
import app.sparsh.graph.core.qa.Intent
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.qa.Resolvers
import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.SceneState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test

/**
 * The question buttons, and the rule the whole app rests on: no axis number is spoken until a teacher
 * has confirmed both axes. What was spoken is read from the view model and the step log, never from audio.
 */
class QuestionsAndNumberGateTest : SparshUiTest() {

    private val twoBumpsIndex: Int
        get() {
            val title = FakeScenes.twoBumps().title?.text
            val i = FakeScenes.all().indexOfFirst { it.title?.text == title }
            assertTrue("The two-bumps practice shape is not in FakeScenes.all().", i >= 0)
            return i
        }

    /** Questions whose answer depends on where the finger is. */
    private val positional = setOf(Intent.SLOPE_HERE, Intent.VALUE_HERE, Intent.WHERE_AM_I, Intent.GUIDE_PEAK)

    private fun assertNoDigits(where: String, said: Spoken?) {
        if (said == null) return
        val digits = digitsIn(said.en) + digitsIn(said.hi)
        if (digits.isNotEmpty()) {
            throw AssertionError(
                "A digit ($digits) was spoken $where although the numbers are not confirmed. " +
                    "English: \"${said.en}\" Hindi: \"${said.hi}\"")
        }
    }

    /**
     * Presses every question button and "Guide me" in turn with a finger position known, and checks each
     * answer for digits. Draw-back is only started, never finished: its score sentence is a number by design.
     */
    private fun pressEveryQuestionAndCheckNoDigits(mark: Int, what: String) {
        assertNoDigits("in the opening hint of $what", vm.spoken.value)

        val calm = Intent.entries.filter { it != Intent.PLAY_SWEEP && it != Intent.STOP && it != Intent.DRAW_BACK }
        var answered = 0
        for (intent in calm + listOf(Intent.PLAY_SWEEP, Intent.STOP)) {
            val said = if (intent in positional) askWithFingerOnCurve(intent).said else ask(intent)
            assertNoDigits("after \"${Phrases.label(intent).en}\" on $what", said)
            if (intent == Intent.VALUE_HERE) {
                assertTrue(
                    "\"Value here\" on $what should start with the refusal sentence but said \"${said?.en}\".",
                    said != null && said.en.startsWith(Phrases.refusal.en) && said.hi.startsWith(Phrases.refusal.hi))
            }
            if (intent != Intent.STOP) answered++
        }

        showPanelButton("btn_guide_me")
        val beforeGuide = lastStepNumber()
        clickTag("btn_guide_me")
        assertTrue(
            "Pressing btn_guide_me spoke nothing new. New steps: ${stepsSince(beforeGuide)}",
            stepsSince(beforeGuide).any { it.action.startsWith("spoke") })
        assertNoDigits("after \"Guide me\" on $what", vm.spoken.value)
        answered++

        val turn = ask(Intent.DRAW_BACK)
        assertNoDigits("after \"${Phrases.label(Intent.DRAW_BACK).en}\" on $what", turn)
        answered++
        waitFor("draw mode to show btn_stop_drawing") { tagExists("btn_stop_drawing") }
        clickTag("btn_stop_drawing")

        // The same check on the app's own record of everything it said, including guidance words.
        val texts = spokenTextsSince(mark)
        assertTrue(
            "The step log records only ${texts.size} spoken lines for $answered answered presses, so the " +
                "check of the log would be empty. Lines: $texts",
            texts.size >= answered)
        val leaked = texts.filter { digitsIn(it).isNotEmpty() }
        assertTrue("The step log shows spoken text with digits on $what: $leaked", leaked.isEmpty())
    }

    @Test
    fun practiceShape_everyQuestionIsAnsweredWithoutADigit_andValueHereRefuses() {
        val mark = lastStepNumber()
        openPracticeShape(twoBumpsIndex)
        waitFor("the opening hint to be spoken") { vm.spoken.value != null }
        assertEquals(SceneState.SHAPE_ONLY, vm.scene.value?.state)
        pressEveryQuestionAndCheckNoDigits(mark, "the two-bumps practice shape")
        assertEquals("Asking questions must not change the scene state.", SceneState.SHAPE_ONLY, vm.scene.value?.state)
    }

    @Test
    fun testDrawing_beforeATeacherConfirms_everyQuestionIsAnsweredWithoutADigit() {
        val name = bundledSampleNames().first()
        val mark = lastStepNumber()
        openSampleOnTrace(name)
        waitFor("the opening hint to be spoken") { vm.spoken.value != null }
        val hint = vm.spoken.value!!
        assertTrue(
            "For an unconfirmed photo the opening hint should carry the refusal sentence, but it was \"${hint.en}\".",
            hint.en.contains(Phrases.refusal.en))
        assertEquals(SceneState.SHAPE_ONLY, vm.scene.value?.state)
        pressEveryQuestionAndCheckNoDigits(mark, "the unconfirmed test drawing $name")
        assertEquals("Asking questions must not change the scene state.", SceneState.SHAPE_ONLY, vm.scene.value?.state)
    }

    @Test
    fun twoBumps_describeHighestLowestAndPeakCount_matchTheScene() {
        openPracticeShape(twoBumpsIndex)
        val scene = vm.scene.value!!

        val answers = LinkedHashMap<Intent, Spoken>()
        for (intent in listOf(Intent.DESCRIBE, Intent.WHERE_PEAK, Intent.WHERE_TROUGH, Intent.HOW_MANY_PEAKS)) {
            val said = ask(intent)
            val label = Phrases.label(intent).en
            assertNotNull("No answer to \"$label\".", said)
            assertTrue("The English answer to \"$label\" is blank.", said!!.en.isNotBlank())
            assertTrue("The Hindi answer to \"$label\" is blank.", said.hi.isNotBlank())
            answers[intent] = said
        }
        assertNotEquals(
            "Highest and lowest point got the same answer.",
            answers[Intent.WHERE_PEAK]!!.en, answers[Intent.WHERE_TROUGH]!!.en)

        val peaks = scene.landmarks.count { it.role == PointRole.PEAK }
        assertEquals("The two-bumps practice shape should carry two peak landmarks.", 2, peaks)
        val count = answers[Intent.HOW_MANY_PEAKS]!!
        assertTrue(
            "The scene has $peaks peak landmarks but the answer was \"${count.en}\".",
            count.en.contains(Phrases.countEn(peaks) + " peaks"))
        assertTrue(
            "The scene has $peaks peak landmarks but the Hindi answer was \"${count.hi}\".",
            count.hi.contains(Phrases.countHi(peaks)))
        assertEquals(
            "The peak count answer differs from the resolver's answer for this scene.",
            Resolvers.answer(Intent.HOW_MANY_PEAKS, scene, null).en, count.en)
    }

    @Test
    fun tapToHear_firstTapSpeaksTheButtonName_secondTapAnswers() {
        // With TalkBack on, its own double tap is the confirmation and the app acts on the first tap.
        val access = composeRule.activity.getSystemService(AccessibilityManager::class.java)
        assumeFalse("Touch exploration (TalkBack) is on, so tap to hear does not apply.",
            access?.isTouchExplorationEnabled == true)

        openPracticeShape(twoBumpsIndex)
        val scene = vm.scene.value!!
        waitFor("the opening hint to be spoken") { vm.spoken.value != null }
        val label = Phrases.label(Intent.WHERE_PEAK)
        val answer = Resolvers.answer(Intent.WHERE_PEAK, scene, null)

        vm.tapToHear.value = true
        composeRule.waitForIdle()
        showPanelButton("btn_WHERE_PEAK")

        clickTag("btn_WHERE_PEAK")
        val first = vm.spoken.value
        assertNotNull("Nothing was spoken on the first tap.", first)
        assertTrue(
            "With tap to hear on, the first tap should speak the button's name (\"${label.en}\" / \"${label.hi}\") " +
                "but vm.spoken is \"${first!!.en}\" / \"${first.hi}\".",
            first.en.contains(label.en, ignoreCase = true) || first.hi.contains(label.hi))
        assertNotEquals("With tap to hear on, the first tap must not answer the question.", answer.en, first.en)

        clickTag("btn_WHERE_PEAK")
        val second = vm.spoken.value
        assertEquals(
            "The second tap on the same button should answer the question.",
            answer.en, second?.en)
        assertEquals(answer.hi, second?.hi)
    }

    @Test
    fun stop_actsOnTheFirstTap_evenWithTapToHearOn() {
        val access = composeRule.activity.getSystemService(AccessibilityManager::class.java)
        assumeFalse("Touch exploration (TalkBack) is on, so tap to hear does not apply.",
            access?.isTouchExplorationEnabled == true)

        openPracticeShape(twoBumpsIndex)
        waitFor("the opening hint to be spoken") { vm.spoken.value != null }
        vm.tapToHear.value = true
        composeRule.waitForIdle()

        // Another button on the dock, for contrast: its first tap is only named, so nothing is logged as pressed.
        val peakName = Phrases.label(Intent.DESCRIBE)
        var mark = lastStepNumber()
        clickTag("btn_DESCRIBE")
        assertFalse(
            "With tap to hear on, the first tap on \"${peakName.en}\" must not act. New steps: ${stepsSince(mark)}",
            stepsSince(mark).any { it.action == "pressed: ${peakName.en}" })

        val stopName = Phrases.label(Intent.STOP)
        mark = lastStepNumber()
        clickTag("btn_STOP")
        val steps = stepsSince(mark)
        assertTrue(
            "One tap on Stop should act at once even with tap to hear on, but the step log has no " +
                "\"pressed: ${stopName.en}\". New steps: $steps",
            steps.any { it.action == "pressed: ${stopName.en}" })
        assertFalse(
            "Stop must not be named first like the other buttons. New steps: $steps",
            steps.any { it.action.startsWith("spoke") && it.detail.equals(stopName.en, ignoreCase = true) })
    }
}
