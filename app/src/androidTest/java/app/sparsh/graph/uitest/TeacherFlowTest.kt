package app.sparsh.graph.uitest

import android.graphics.PointF
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import app.sparsh.graph.Screen
import app.sparsh.graph.core.qa.Intent
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.scene.FrameMath
import app.sparsh.graph.core.scene.SceneInvariants
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import kotlin.math.abs
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What only a teacher may do, on a bundled test drawing: confirm the axis numbers, keep the graph as
 * shape only, and fix the axes by tapping. All of it sits behind a long press on the teacher button.
 */
class TeacherFlowTest : SparshUiTest() {

    private val drawing: String get() = bundledSampleNames().first()

    /** Teacher dialog, then the numbers screen, then the end of the axis-number reading. */
    private fun openNumbersAndWaitForTheProposal() {
        openTeacherDialog()
        clickTag("teacher_numbers")
        waitFor("the numbers screen") { vm.screen.value == Screen.NUMBERS }
        // The reading starts a moment after the screen appears, so wait for its result, not only for busy false.
        waitFor("the axis numbers to be read as a proposal (proposal set, busy false)", tickWait) {
            vm.proposal.value != null && !vm.busy.value
        }
        composeRule.waitForIdle()
        val sp = vm.spoken.value
        assertEquals(
            "A proposal must never be spoken, but vm.spoken now has digits: \"${sp?.en}\" / \"${sp?.hi}\"",
            "", digitsIn((sp?.en ?: "") + (sp?.hi ?: "")))
        assertEquals("Reading a proposal must not verify the scene.", SceneState.SHAPE_ONLY, vm.scene.value?.state)
    }

    private fun typeInto(tag: String, value: String) {
        // The tag may sit on the text field itself or on a wrapper around it.
        val matcher = hasSetTextAction() and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag)))
        val field = composeRule.onNode(matcher)
        field.assertExists("There is no text field with the test tag \"$tag\" on the numbers screen.")
        scrollIntoView(matcher, field)
        field.performTextReplacement(value)
        field.assertTextContains(value)
    }

    private fun hideKeyboard() {
        try { Espresso.closeSoftKeyboard() } catch (t: Throwable) { Log.w(TAG, "could not close the soft keyboard", t) }
        composeRule.waitForIdle()
    }

    private fun assertValueHereStillRefuses(after: String) {
        val scene = vm.scene.value
        assertNotNull(scene)
        assertEquals("After $after the scene must be SHAPE_ONLY.", SceneState.SHAPE_ONLY, scene!!.state)
        assertFalse(
            "After $after no axis may be marked as confirmed by a teacher.",
            scene.frame.xAxis?.confirmedBy == Source.TEACHER || scene.frame.yAxis?.confirmedBy == Source.TEACHER)
        val chip = textOf("chip_state") ?: ""
        assertTrue("After $after the chip should say shape only and that numbers are not spoken, but reads \"$chip\".",
            chipSaysShapeOnly(chip))

        val said = askWithFingerOnCurve(Intent.VALUE_HERE).said
        assertNotNull(said)
        assertTrue(
            "After $after \"Value here\" should start with the refusal sentence but said \"${said!!.en}\".",
            said.en.startsWith(Phrases.refusal.en) && said.hi.startsWith(Phrases.refusal.hi))
        assertEquals(
            "After $after \"Value here\" spoke digits: \"${said.en}\" / \"${said.hi}\"",
            "", digitsIn(said.en + said.hi))
    }

    /**
     * Opens the first bundled drawing on which both axes were found. Numbers can only be set against
     * axes, so a drawing without them cannot be used for the confirm test.
     */
    private fun openADrawingWithBothAxes(): String {
        val tried = ArrayList<String>()
        for (name in bundledSampleNames()) {
            val reached = openSample(name)
            val f = vm.scene.value?.frame
            if (reached == Screen.TRACE && f?.xAxisYN != null && f.yAxisXN != null) {
                waitForTraceSurface()
                return name
            }
            tried += "$name: reached $reached, x axis ${f?.xAxisYN}, y axis ${f?.yAxisXN}, retake ${vm.retake.value}"
            // Back to the home screen for the next drawing.
            if (reached == Screen.TRACE) {
                waitForTraceSurface()
                openTeacherDialog()
                clickTag("teacher_close")
            } else if (reached == Screen.RETAKE) {
                clickTag("retake_try_another")
            }
            waitForScreen(Screen.HOME)
        }
        throw AssertionError("No bundled drawing opened with both axes found, so numbers cannot be confirmed. Tried: $tried")
    }

    /** Puts the four marks a fifth of the way in from each end of the plot: Move, then a tap on the photo. */
    private fun spreadTheMarks() {
        val f = vm.scene.value!!.frame
        val box = f.plotPx
        val w = box.right - box.left
        val h = box.bottom - box.top
        val midX = FrameMath.photoX(f, box.left + 0.5f * w)
        val midY = FrameMath.photoY(f, box.top + 0.5f * h)
        val moves = listOf(
            "move_x1" to PointF(FrameMath.photoX(f, box.left + 0.2f * w), midY),
            "move_x2" to PointF(FrameMath.photoX(f, box.right - 0.2f * w), midY),
            "move_y1" to PointF(midX, FrameMath.photoY(f, box.bottom - 0.2f * h)),     // y1 is the lower mark
            "move_y2" to PointF(midX, FrameMath.photoY(f, box.top + 0.2f * h)))
        for ((tag, at) in moves) {
            clickTag(tag)
            Log.i(TAG, "$tag: ${tapPhoto(at, "numbers_canvas")}")
        }
        hideKeyboard()
    }

    @Test
    fun confirmNumbers_verifiesTheScene_andValueHereThenSpeaksNumbers() {
        val name = openADrawingWithBothAxes()
        openNumbersAndWaitForTheProposal()

        // Lower value first on each axis: x grows to the right and y grows upwards.
        typeInto("field_x0", "0")
        typeInto("field_x1", "10")
        typeInto("field_y0", "0")
        typeInto("field_y1", "5")
        hideKeyboard()
        show("numbers_confirm")
        if (!tagEnabled("numbers_confirm")) {
            // The reader may have put two marks on numbers that sit close together. Do what a teacher
            // would: move each mark with its Move button and a tap on the photo.
            val first = textOf("numbers_summary")
            Log.i(TAG, "numbers_confirm is disabled on $name (\"$first\"); moving the four marks apart")
            spreadTheMarks()
            show("numbers_confirm")
            if (!tagEnabled("numbers_confirm")) {
                throw AssertionError(
                    "numbers_confirm is disabled after typing 0, 10, 0 and 5 into the four fields on $name, " +
                        "also after moving the marks apart. The screen said \"$first\" and now says " +
                        "\"${textOf("numbers_summary") ?: "(no numbers_summary text)"}\"")
            }
        }
        // Values that disagree with the numbers the app read need a second, separate press.
        val warned = tagExists("numbers_warning")
        clickTag("numbers_confirm")
        if (warned) {
            composeRule.waitForIdle()
            assertEquals("One press must not confirm a scale the app has warned about.", Screen.NUMBERS, vm.screen.value)
            assertTrue("A warned scale must not be verified by one press.", vm.scene.value?.state != SceneState.VERIFIED)
            clickTag("numbers_confirm")
        }

        waitForScreen(Screen.TRACE)
        val scene = vm.scene.value
        assertNotNull(scene)
        scene!!
        assertEquals("Confirming four valid values should verify the scene.", SceneState.VERIFIED, scene.state)
        val xAxis = scene.frame.xAxis
        val yAxis = scene.frame.yAxis
        assertNotNull("A verified scene must have x axis values.", xAxis)
        assertNotNull("A verified scene must have y axis values.", yAxis)
        assertSame(Source.TEACHER, xAxis!!.confirmedBy)
        assertSame(Source.TEACHER, yAxis!!.confirmedBy)
        // The values belong to the plot edges or to marks inside the plot. Either way the confirmed scale
        // across the plot must contain what the teacher typed, and run the usual way.
        assertTrue(
            "The confirmed x scale ${xAxis.valueAt0} to ${xAxis.valueAt1} does not contain the typed 0 to 10.",
            xAxis.valueAt0 <= 1e-6 && xAxis.valueAt1 >= 10.0 - 1e-6)
        assertTrue(
            "The confirmed y scale ${yAxis.valueAt0} to ${yAxis.valueAt1} does not contain the typed 0 to 5.",
            yAxis.valueAt0 <= 1e-6 && yAxis.valueAt1 >= 5.0 - 1e-6)
        assertEquals("Scene invariants broken after confirming.", emptyList<String>(), SceneInvariants.validate(scene))
        waitForTraceSurface()
        show("chip_state")
        val chip = textOf("chip_state") ?: ""
        assertTrue("After confirming, the chip should say the numbers are confirmed, but reads \"$chip\".",
            chip.contains("confirmed", ignoreCase = true))

        val asked = askWithFingerOnCurve(Intent.VALUE_HERE)
        val said = asked.said
        assertNotNull(said)
        assertTrue(
            "After a teacher confirmed both axes, \"${Phrases.label(Intent.VALUE_HERE).en}\" should speak numbers " +
                "but said \"${said!!.en}\".",
            digitsIn(said.en).isNotEmpty())
        assertTrue("The Hindi answer has no number: \"${said.hi}\".", digitsIn(said.hi).isNotEmpty())
        assertFalse("A verified scene must not get the refusal sentence.", said.en.contains(Phrases.refusal.en))

        // The spoken numbers must lie on the confirmed scale and belong to the finger's position.
        val m = Regex("x equals (-?[0-9]+(?:\\.[0-9]+)?), y equals (-?[0-9]+(?:\\.[0-9]+)?)").find(said.en)
        assertNotNull("Could not find \"x equals N, y equals N\" in \"${said.en}\".", m)
        val x = m!!.groupValues[1].toDouble()
        val y = m.groupValues[2].toDouble()
        val xSlack = 0.06 * (xAxis.valueAt1 - xAxis.valueAt0)
        val ySlack = 0.06 * (yAxis.valueAt1 - yAxis.valueAt0)
        assertTrue(
            "x $x is outside the confirmed scale ${xAxis.valueAt0} to ${xAxis.valueAt1} (\"${said.en}\").",
            x >= xAxis.valueAt0 - xSlack && x <= xAxis.valueAt1 + xSlack)
        assertTrue(
            "y $y is outside the confirmed scale ${yAxis.valueAt0} to ${yAxis.valueAt1} (\"${said.en}\").",
            y >= yAxis.valueAt0 - ySlack && y <= yAxis.valueAt1 + ySlack)
        val expectedX = FrameMath.valueX(scene.frame, asked.fingerXN)!!
        // Speech rounds to suit the size of the axis range (Phrases.number), so allow half of the last
        // spoken place, plus one percent of the range for the finger position itself.
        val xRange = abs(xAxis.valueAt1 - xAxis.valueAt0)
        val halfPlace = when { xRange >= 20.0 -> 0.5; xRange >= 2.0 -> 0.05; else -> 0.005 }
        val allowed = halfPlace + 0.01 * xRange
        assertTrue(
            "The spoken x $x does not match the finger position (expected about $expectedX, allowed $allowed).",
            abs(x - expectedX) <= allowed)

        // Opened again, the screen must show what the teacher confirmed, not the app's own reading of the paper.
        openTeacherDialog()
        clickTag("teacher_numbers")
        waitForScreen(Screen.NUMBERS)
        composeRule.waitForIdle()
        for ((tag, value) in listOf("field_x0" to "0", "field_x1" to "10", "field_y0" to "0", "field_y1" to "5")) {
            val matcher = hasSetTextAction() and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag)))
            composeRule.onNode(matcher).assertTextContains(value)
        }
    }

    @Test
    fun shapeOnly_keepsTheSceneUnverified_andValueHereStillRefuses() {
        openSampleOnTrace(drawing)
        openNumbersAndWaitForTheProposal()
        clickTag("numbers_shape_only")
        waitForScreen(Screen.TRACE)
        val scene = vm.scene.value!!
        assertNull("Shape only must clear the x axis values.", scene.frame.xAxis)
        assertNull("Shape only must clear the y axis values.", scene.frame.yAxis)
        assertValueHereStillRefuses("\"Shape only, no numbers\"")
    }

    @Test
    fun leavingTheNumbersScreenWithoutConfirming_stillRefuses() {
        openSampleOnTrace(drawing)
        openNumbersAndWaitForTheProposal()
        clickTag("numbers_back")
        waitForScreen(Screen.TRACE)
        assertValueHereStillRefuses("leaving the numbers screen with Back")
    }

    // ------------------------------------------------------------------ fix axes

    private fun openFixAxes() {
        openTeacherDialog()
        clickTag("teacher_fix_axes")
        waitFor("the fix-axes screen") { vm.screen.value == Screen.FIX_AXES }
        show("fix_canvas")
    }

    /** One tap on a photo canvas, given in display-photo pixels. The canvas shows the photo fitted and centred. */
    private fun tapPhoto(p: PointF, canvasTag: String = "fix_canvas"): String {
        val bmp = vm.photo.value ?: throw AssertionError("There is no photo to tap on.")
        val canvas = show(canvasTag)
        val size = canvas.fetchSemanticsNode().size
        val scale = min(size.width / bmp.width.toFloat(), size.height / bmp.height.toFloat())
        val dx = (size.width - bmp.width * scale) / 2f
        val dy = (size.height - bmp.height * scale) / 2f
        val at = Offset(dx + p.x * scale, dy + p.y * scale)
        canvas.performTouchInput { click(at) }
        composeRule.waitForIdle()
        return "photo (${p.x}, ${p.y}) -> canvas (${at.x}, ${at.y}) of ${size.width} x ${size.height}"
    }

    @Test
    fun fixAxes_threeSensibleTapsThenUsePoints_endsOnTraceOrRetake() {
        openSampleOnTrace(drawing)
        val before = vm.scene.value!!
        val bmp = vm.photo.value!!
        val f = before.frame

        // Corner, right end and top end from the frame the first extraction found (display-photo pixels).
        var corner = PointF(
            FrameMath.photoX(f, FrameMath.col(f, f.yAxisXN ?: 0f)),
            FrameMath.photoY(f, FrameMath.row(f, f.xAxisYN ?: 0f)))
        var rightEnd = PointF(FrameMath.photoX(f, f.plotPx.right), corner.y)
        var topEnd = PointF(corner.x, FrameMath.photoY(f, f.plotPx.top))
        if (rightEnd.x - corner.x < 0.2f * bmp.width || corner.y - topEnd.y < 0.2f * bmp.height) {
            // An axis near the far edge leaves no arm to tap: use the corners of the plot rectangle instead.
            corner = PointF(FrameMath.photoX(f, f.plotPx.left), FrameMath.photoY(f, f.plotPx.bottom))
            rightEnd = PointF(FrameMath.photoX(f, f.plotPx.right), corner.y)
            topEnd = PointF(corner.x, FrameMath.photoY(f, f.plotPx.top))
        }
        fun inside(p: PointF) = PointF(p.x.coerceIn(2f, bmp.width - 2f), p.y.coerceIn(2f, bmp.height - 2f))

        openFixAxes()
        val taps = listOf(inside(corner), inside(rightEnd), inside(topEnd)).map { tapPhoto(it) }
        waitFor("fix_use_points to become enabled after three taps: $taps") { tagEnabled("fix_use_points") }

        val mark = lastStepNumber()
        clickTag("fix_use_points")
        // The read ends by leaving the screen, or by staying on it with the old graph kept (a result is logged).
        waitFor("the second extraction to end (busy false, and the screen left or a vision result logged)", longWait) {
            !vm.busy.value && (vm.screen.value != Screen.FIX_AXES || stepsSince(mark).any { it.source == "vision" })
        }
        val reached = vm.screen.value
        Log.i(TAG, "fix axes on $drawing reached $reached; taps $taps; stage times (ms) ${vm.stageMillis}; " +
            "steps ${stepsSince(mark).map { it.action }}")
        assertFalse("busy must be false once the extraction has ended.", vm.busy.value)

        when (reached) {
            Screen.TRACE -> {
                val scene = vm.scene.value
                assertNotNull("On the trace screen after fix axes there must be a scene.", scene)
                assertTrue("After fix axes the scene has no curve.", scene!!.curves.isNotEmpty())
                assertEquals("Scene invariants broken after fix axes.", emptyList<String>(), SceneInvariants.validate(scene))
                assertEquals("Fixing the axes must not verify the numbers.", SceneState.SHAPE_ONLY, scene.state)
                waitForTraceSurface()
            }
            Screen.RETAKE -> {
                assertNotNull("On the retake screen a reason must be set.", vm.retake.value)
                assertNull("After a retake result the old scene must be cleared.", vm.scene.value)
                show("retake_try_another")
            }
            Screen.FIX_AXES -> {
                // The second read failed and the app kept the graph that already worked.
                Log.i(TAG, "fix axes on $drawing changed nothing: the app stayed on the fix-axes screen")
                assertSame("A failed second read must leave the graph that was open untouched.", before, vm.scene.value)
                waitFor("the reason for the failed read to be shown (tag fix_problem)") { tagExists("fix_problem") }
                clickTag("fix_cancel")
                waitForScreen(Screen.TRACE)
                assertSame("Cancel after a failed second read must return to the same graph.", before, vm.scene.value)
                waitForTraceSurface()
            }
            else -> throw AssertionError(
                "Fix axes should end on TRACE or RETAKE (or stay on FIX_AXES with the graph kept), " +
                    "but the screen is $reached. Taps: $taps")
        }
    }

    @Test
    fun fixAxes_tapsThatAreNotCornerRightEndTopEnd_keepUsePointsDisabled() {
        openSampleOnTrace(drawing)
        val before = vm.scene.value
        val bmp = vm.photo.value!!
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()

        openFixAxes()
        // "Corner" at the top right, "right end" to its left, "top end" below it: wrong on both arms.
        val taps = listOf(PointF(0.8f * w, 0.2f * h), PointF(0.2f * w, 0.2f * h), PointF(0.8f * w, 0.8f * h))
            .map { tapPhoto(it) }

        show("fix_use_points")
        assertFalse(
            "fix_use_points must stay disabled for taps that are not a corner, a right end and a top end. Taps: $taps",
            tagEnabled("fix_use_points"))
        assertEquals(Screen.FIX_AXES, vm.screen.value)
        assertFalse("Nonsense taps must not start an extraction.", vm.busy.value)
        val warnings = composeRule.onAllNodes(hasText("must be", substring = true)).fetchSemanticsNodes()
        assertTrue(
            "After three taps that cannot be a pair of axes the screen should say what is wrong " +
                "(a line containing \"must be\" was looked for). Taps: $taps",
            warnings.isNotEmpty())

        // Guard against an empty pass: all three taps were taken, so each can be undone, and then no more.
        repeat(3) { i ->
            assertTrue("Only $i of the three taps reached the photo. Taps: $taps", tagEnabled("fix_undo"))
            clickTag("fix_undo")
        }
        assertFalse("More than three taps were recorded. Taps: $taps", tagEnabled("fix_undo"))

        clickTag("fix_cancel")
        waitForScreen(Screen.TRACE)
        assertSame("Cancelling fix axes must keep the graph that was open.", before, vm.scene.value)
    }
}
