package app.sparsh.graph.uitest

import android.view.MotionEvent
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.core.qa.Intent
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.score.DrawBackScorer
import app.sparsh.graph.trace.TraceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The trace surface itself, on a practice shape (index 0, two bumps): finger bands, draw-back,
 * leaving the screen, and surviving a recreated activity. No OpenCV is involved.
 */
class TraceSurfaceTest : SparshUiTest() {

    private val engine get() = AppGraph.engine
    private val topBand: Int get() = AppGraph.cfg.radiiMm.size

    /** What the engine reported while the finger was down, and after it was lifted. */
    private class Touch(val bandDown: Int, val xnDown: Float, val activeDown: Boolean, val bandUp: Int, val activeUp: Boolean)

    // ------------------------------------------------------------------ finger bands

    @Test
    fun fingerOnTheLine_givesTheTopBand() {
        openPracticeShape(0)
        val t = onStableSurface("a touch on the curve") { s ->
            val p = s.curvePoint(0.4f)
            s.down(p.x, p.y)
            val band = engine.lastBand
            val xn = engine.lastFingerXN
            val active = engine.presenter.value.active
            s.up()
            Touch(band, xn, active, engine.lastBand, engine.presenter.value.active)
        }
        assertFalse("The touch did not reach the engine (lastFingerXN is NaN).", t.xnDown.isNaN())
        assertEquals("A finger exactly on the line should be in the top band.", topBand, t.bandDown)
        assertTrue("The presenter state should show an active finger while it is down.", t.activeDown)
    }

    @Test
    fun fingerFarFromTheLine_givesBandZero() {
        openPracticeShape(0)
        var distanceMm = 0f
        val t = onStableSurface("a touch far from the curve") { s ->
            val p = s.farPoint()
            distanceMm = s.distanceToCurvePx(p.x, p.y) / s.prepared.pxPerMm
            s.down(p.x, p.y)
            val band = engine.lastBand
            val xn = engine.lastFingerXN
            val active = engine.presenter.value.active
            s.up()
            Touch(band, xn, active, engine.lastBand, engine.presenter.value.active)
        }
        assertFalse("The touch did not reach the engine (lastFingerXN is NaN).", t.xnDown.isNaN())
        assertEquals("A finger $distanceMm mm from the line should be in band 0.", 0, t.bandDown)
    }

    /** A finger at rest may send no touch events at all, and that is exactly the finger that needs help. */
    @Test
    fun aFingerHeldStillOffTheLine_isGuidedWithoutAnyMove() {
        openPracticeShape(0)
        val mark = lastStepNumber()
        onStableSurface("a finger held still far from the curve") { s ->
            val p = s.farPoint()
            s.down(p.x, p.y)
            try {
                // The guide stays silent while the opening sentence is spoken, so allow for that first.
                waitFor("a guidance word for a finger that does not move", 30_000) {
                    stepsSince(mark).any { it.source == "guide" && it.action.startsWith("said:") }
                }
            } finally { s.up() }
        }
    }

    /** Stop means silence for the finger that is down. The next touch is helped again. */
    @Test
    fun stop_silencesTheGuidanceForTheFingerThatIsDown() {
        openPracticeShape(0)
        fun words(mark: Int) = stepsSince(mark).count { it.source == "guide" && it.action.startsWith("said:") }
        onStableSurface("Stop while a finger rests far from the curve") { s ->
            val p = s.farPoint()
            val first = lastStepNumber()
            s.down(p.x, p.y)
            try {
                waitFor("a guidance word before Stop", 30_000) { words(first) > 0 }
                ask(Intent.STOP)
                val stopped = lastStepNumber()
                // Silence can only be shown by listening for a while: longer than the guide leaves between two words.
                SystemClock.sleep(STOP_LISTEN_MS)
                assertEquals("Stop must quiet the guidance for the finger that is still down.", 0, words(stopped))
            } finally { s.up() }
            val again = lastStepNumber()
            s.down(p.x, p.y)
            try {
                waitFor("a guidance word at the next touch", 30_000) { words(again) > 0 }
            } finally { s.up() }
        }
    }

    @Test
    fun liftingTheFinger_putsTheBandBackToZero() {
        openPracticeShape(0)
        var bandFar = -1
        val t = onStableSurface("touch, slide off and back, lift") { s ->
            val on = s.curvePoint(0.6f)
            val far = s.farPoint()
            s.down(on.x, on.y)
            val xn = engine.lastFingerXN
            s.moveTo(far.x, far.y)
            bandFar = engine.lastBand
            s.moveTo(on.x, on.y)
            val bandBack = engine.lastBand
            val active = engine.presenter.value.active
            s.up()
            Touch(bandBack, xn, active, engine.lastBand, engine.presenter.value.active)
        }
        assertFalse("The touch did not reach the engine (lastFingerXN is NaN).", t.xnDown.isNaN())
        assertEquals("Sliding far from the line should drop to band 0.", 0, bandFar)
        assertEquals("Sliding back onto the line should return to the top band.", topBand, t.bandDown)
        assertEquals("After lifting the finger the band must be 0.", 0, t.bandUp)
        assertFalse("After lifting, the presenter state must not show an active finger.", t.activeUp)
    }

    /** The phone is often held with a thumb on the glass. The tracing finger must work again after every lift. */
    @Test
    fun aRestingThumb_doesNotBlockTheFingerThatLandsAgain() {
        openPracticeShape(0)
        onStableSurface("lift and land again beside a resting thumb") { s ->
            val on = s.curvePoint(0.6f)
            val thumb = s.farPoint()
            s.fingers(MotionEvent.ACTION_DOWN, 0, 0 to on)
            assertEquals(topBand, engine.lastBand)
            s.fingers(MotionEvent.ACTION_POINTER_DOWN, 1, 0 to on, 1 to thumb)
            assertEquals("A second finger must not take the trace over.", topBand, engine.lastBand)
            s.fingers(MotionEvent.ACTION_POINTER_UP, 0, 0 to on, 1 to thumb)
            assertFalse(engine.presenter.value.active)
            s.fingers(MotionEvent.ACTION_POINTER_DOWN, 0, 0 to on, 1 to thumb)
            assertTrue("The finger that landed again must trace.", engine.presenter.value.active)
            assertEquals(topBand, engine.lastBand)
            s.fingers(MotionEvent.ACTION_POINTER_UP, 0, 0 to on, 1 to thumb)
            s.fingers(MotionEvent.ACTION_UP, 0, 1 to thumb)
            assertFalse(engine.presenter.value.active)
        }
    }

    @Test
    fun touchThroughTheComposeNode_reachesTheEngine() {
        openPracticeShape(0)
        val t = onStableSurface("a touch sent through the trace_surface node") { s ->
            val node = composeRule.onNodeWithTag("trace_surface")
            node.assertExists("Nothing on screen carries the test tag \"trace_surface\".")
            val p = s.curvePoint(0.4f)
            val at = s.inNode(node.fetchSemanticsNode(), p.x, p.y)
            node.performTouchInput { down(at) }
            val band = engine.lastBand
            val xn = engine.lastFingerXN
            val active = engine.presenter.value.active
            node.performTouchInput { up() }
            Touch(band, xn, active, engine.lastBand, engine.presenter.value.active)
        }
        assertFalse(
            "A touch on the Compose node trace_surface did not reach the trace view. Touches handed straight to " +
                "the view are covered by the other tests, so the loss would be between Compose and the view.",
            t.xnDown.isNaN())
        assertTrue("On the line the band should be at least ${topBand - 1} but was ${t.bandDown}.", t.bandDown >= topBand - 1)
        assertEquals("After lifting the finger the band must be 0.", 0, t.bandUp)
    }

    @Test
    fun realInjectedScreenTouch_reachesTheEngine() {
        openPracticeShape(0)
        val t = onStableSurface("a real touch injected through the window") { s ->
            val p = s.curvePoint(0.5f)
            s.injectDown(p.x, p.y)
            val band = engine.lastBand
            val xn = engine.lastFingerXN
            val active = engine.presenter.value.active
            s.injectUp()
            Touch(band, xn, active, engine.lastBand, engine.presenter.value.active)
        }
        assertFalse(
            "A real touch injected at the curve's screen position did not reach the trace view.",
            t.xnDown.isNaN())
        assertTrue("On the line the band should be at least ${topBand - 1} but was ${t.bandDown}.", t.bandDown >= topBand - 1)
        assertEquals("After lifting the finger the band must be 0.", 0, t.bandUp)
    }

    // ------------------------------------------------------------------ draw-back

    @Test
    fun drawBack_aStrokeAlongTheCurve_speaksAndShowsAScore() {
        openPracticeShape(0)
        var sent = 0
        onStableSurface("a draw-back stroke along the curve") { s ->
            if (!tagExists("btn_stop_drawing")) ask(Intent.DRAW_BACK)
            val points = s.curvePoints(80)
            sent = points.size
            s.stroke(points)
        }
        composeRule.waitForIdle()

        val said = vm.spoken.value
        assertNotNull("Nothing was spoken after the stroke.", said)
        val m = Regex("Match (\\d+) percent").find(said!!.en)
        assertNotNull(
            "After a stroke of $sent points along the whole curve a score sentence was expected, " +
                "but the app said \"${said.en}\".", m)
        val score = m!!.groupValues[1].toInt()
        Log.i(TAG, "draw-back score for a stroke through $sent curve vertices: $score")
        assertTrue("A stroke through the curve's own points scored only $score of 100.", score >= 80)

        val line = composeRule.onNode(hasText("Draw-back score", substring = true))
        line.assertExists("The \"Draw-back score\" text is not on screen after a complete stroke.")
        line.assertIsDisplayed()
        val shown = line.fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } ?: ""
        assertTrue("The score on screen (\"$shown\") is not the spoken score $score.", shown.contains(score.toString()))

        assertFalse("A complete stroke should leave draw mode.", tagExists("btn_stop_drawing"))
        assertTrue("The engine is still in draw mode after a complete stroke.", engine.presenter.value.mode != TraceMode.DRAW)
    }

    @Test
    fun drawBack_aTinyStroke_saysTooShort_andStaysInDrawMode() {
        openPracticeShape(0)
        onStableSurface("a tiny draw-back stroke") { s ->
            if (!tagExists("btn_stop_drawing")) ask(Intent.DRAW_BACK)
            val p = s.curvePoint(0.5f)
            s.down(p.x, p.y)
            s.moveTo(p.x + 2f, p.y)
            s.moveTo(p.x + 4f, p.y + 1f)
            s.up()
        }
        composeRule.waitForIdle()

        val said = vm.spoken.value
        assertEquals("A tiny stroke should get the too-short message.", DrawBackScorer.EN_TOO_SHORT, said?.en)
        assertEquals(DrawBackScorer.HI_TOO_SHORT, said?.hi)
        assertTrue("After a too-short stroke the screen should still be in draw mode (btn_stop_drawing).",
            tagExists("btn_stop_drawing"))
        assertEquals("The engine should still be in draw mode.", TraceMode.DRAW, engine.presenter.value.mode)
        composeRule.onNode(hasText("Draw-back score", substring = true)).assertDoesNotExist()

        clickTag("btn_stop_drawing")
        assertFalse("Stop drawing should leave draw mode.", tagExists("btn_stop_drawing"))
    }

    // ------------------------------------------------------------------ leaving the screen

    @Test
    fun oneBack_whenSighted_leavesAtOnce() {
        // "I can see the screen" (the test setup's mode): Back is one tap, back to where the graph was opened.
        openPracticeShape(0)
        Espresso.pressBackUnconditionally()
        waitFor("one Back to leave the graph for someone who can see") { vm.screen.value == vm.leaveTo() }
    }

    @Test
    fun oneBack_staysOnTheTraceScreen() {
        openPracticeShape(0)
        blindMode()
        val scene = vm.scene.value
        Espresso.pressBackUnconditionally()
        composeRule.waitForIdle()
        assertEquals("A single Back must not leave the trace screen.", Screen.TRACE, vm.screen.value)
        assertEquals("A single Back must not close the app.",
            Lifecycle.State.RESUMED, composeRule.activityRule.scenario.state)
        assertSame(scene, vm.scene.value)
        show("chip_state")
    }

    @Test
    fun secondBackWithinFourSeconds_returnsHome() {
        openPracticeShape(0)
        blindMode()
        val first = SystemClock.elapsedRealtime()
        Espresso.pressBackUnconditionally()
        assertEquals("A single Back must not leave the trace screen.", Screen.TRACE, vm.screen.value)
        Espresso.pressBackUnconditionally()
        val gap = SystemClock.elapsedRealtime() - first
        assertTrue(
            "The two Back presses were $gap ms apart, which is too slow to test the four second window.",
            gap < 3500)
        // Back returns to where the graph was opened (Practice here, Home for a photo).
        waitFor("the opening screen after a second Back $gap ms after the first") { vm.screen.value == vm.leaveTo() }
        composeRule.runOnUiThread { vm.setTapToHear(false); vm.go(Screen.HOME) }
        waitForScreen(Screen.HOME)
        // A graph left by mistake is still there, with any numbers a teacher confirmed.
        val scene = vm.scene.value
        assertNotNull(scene)
        clickTag("home_last_graph")
        waitForScreen(Screen.TRACE)
        assertSame(scene, vm.scene.value)
        Espresso.pressBackUnconditionally()
        Espresso.pressBackUnconditionally()
        waitForScreen(Screen.HOME)
        assertEquals("Back twice must return home, not close the app.",
            Lifecycle.State.RESUMED, composeRule.activityRule.scenario.state)
    }

    @Test
    fun teacherButton_aTapOpensNothing_aLongPressOpensTheDialog_cancelStays() {
        openPracticeShape(0)
        // A blind student's tap must not open it; for someone who can see, one tap opens the check (by design).
        blindMode()
        val mark = lastStepNumber()
        clickTag("btn_teacher")
        assertFalse("A plain tap on the teacher button must not open the teacher dialog.", tagExists("teacher_cancel"))
        assertFalse("A plain tap on the teacher button must not open the teacher check.", tagExists("gate_choice_0"))
        assertEquals(Screen.TRACE, vm.screen.value)
        assertTrue(
            "A plain tap on the teacher button should speak a hint. New steps: ${stepsSince(mark)}",
            stepsSince(mark).any { it.action.startsWith("spoke") })

        openTeacherDialog()
        show("teacher_close")
        // A practice shape has no photo, so there are no numbers to check and no axes to fix.
        assertFalse("teacher_numbers must not be offered without a photo.", tagExists("teacher_numbers"))
        assertFalse("teacher_fix_axes must not be offered without a photo.", tagExists("teacher_fix_axes"))

        clickTag("teacher_cancel")
        waitFor("the teacher dialog to close") { !tagExists("teacher_cancel") }
        assertEquals("Cancel must stay on the trace screen.", Screen.TRACE, vm.screen.value)
        show("chip_state")
    }

    @Test
    fun teacherCheck_oneWrongRoundKeepsTheMenuClosed() {
        openPracticeShape(0)
        failTheTeacherCheck { round -> round != 1 }
        assertFalse("A wrong first round must not open the teacher menu.", tagExists("teacher_cancel"))
        assertEquals(Screen.TRACE, vm.screen.value)
    }

    @Test
    fun teacherCheck_guessingIsSlowedDown() {
        openPracticeShape(0)
        failTheTeacherCheck()
        failTheTeacherCheck()
        val mark = lastStepNumber()
        show("btn_teacher").performTouchInput { longClick() }
        waitFor("a spoken answer to the third long press") { stepsSince(mark).any { it.action == "spoke: teacher check is waiting" } }
        assertFalse("After two failed checks the next one has to wait.", tagExists("gate_choice_0"))
    }

    @Test
    fun teacherCheck_leavingTheGraphDoesNotClearTheWait() {
        openPracticeShape(0)
        failTheTeacherCheck()
        failTheTeacherCheck()
        onMain { vm.go(Screen.HOME) }
        waitForScreen(Screen.HOME)
        openPracticeShape(0)
        val mark = lastStepNumber()
        show("btn_teacher").performTouchInput { longClick() }
        waitFor("a spoken answer to the long press") { stepsSince(mark).any { it.action == "spoke: teacher check is waiting" } }
        assertFalse("The wait must still hold after leaving the graph.", tagExists("gate_choice_0"))
    }

    @Test
    fun teacherDialogClose_returnsHome() {
        openPracticeShape(0)
        openTeacherDialog()
        clickTag("teacher_close")
        waitForScreen(Screen.HOME)
        composeRule.onNodeWithText("Sparsh").assertIsDisplayed()
        assertFalse("The teacher dialog should be gone on the home screen.", tagExists("teacher_cancel"))
    }

    // ------------------------------------------------------------------ recreation

    @Test
    fun recreatingTheActivity_keepsTheTraceScreenAndTheSameScene() {
        val before = openPracticeShape(0)
        val vmBefore = vm
        val sceneBefore = vmBefore.scene.value
        assertNotNull(sceneBefore)
        waitFor("the opening hint to be spoken") { vmBefore.spoken.value != null }
        val stepsBefore = lastStepNumber()

        composeRule.activityRule.scenario.recreate()

        val vmAfter = vm
        assertSame("The view model should survive a recreated activity.", vmBefore, vmAfter)
        assertEquals("The app should still be on the trace screen.", Screen.TRACE, vmAfter.screen.value)
        assertSame("The scene should be the very same one.", sceneBefore, vmAfter.scene.value)
        assertEquals(SceneState.SHAPE_ONLY, vmAfter.scene.value?.state)
        assertFalse("Tap to hear was switched off before and should stay off.", vmAfter.tapToHear.value)

        val after = waitForTraceSurface()
        assertNotSame("A recreated activity should have a new trace view.", before.view, after.view)
        show("chip_state")
        val hints = stepsSince(stepsBefore).count { it.detail.contains(Phrases.traceHint.en) }
        assertEquals("The opening hint must not be spoken again after recreation.", 0, hints)

        // The new surface works: a finger on the line is felt.
        val band = onStableSurface("a touch on the curve after recreation") { s ->
            val p = s.curvePoint(0.4f)
            s.down(p.x, p.y)
            val b = engine.lastBand
            s.up()
            b
        }
        assertEquals("After recreation a finger on the line should be in the top band.", topBand, band)
    }

    private companion object {
        const val STOP_LISTEN_MS = 8_000L
    }

    /** A blind user without TalkBack: Sparsh's own voice guide is on. Set after opening, as the lists are one tap. */
    private fun blindMode() {
        composeRule.runOnUiThread { vm.setTapToHear(true) }
        composeRule.waitForIdle()
    }
}
