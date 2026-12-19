package app.sparsh.graph.uitest

import android.graphics.PointF
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToLog
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.sparsh.graph.ui.GateTargetKey
import app.sparsh.graph.AppGraph
import app.sparsh.graph.MainActivity
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.SparshApp
import app.sparsh.graph.Spoken
import app.sparsh.graph.capture.PhotoLoader
import app.sparsh.graph.core.log.Step
import app.sparsh.graph.core.qa.Intent
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.trace.PreparedScene
import app.sparsh.graph.trace.TraceView
import kotlin.math.roundToInt
import kotlin.math.sqrt
import org.junit.AssumptionViolatedException
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** Logcat tag of everything these tests write: adb logcat -s SparshUiTest */
const val TAG = "SparshUiTest"

/** Used only when the asset folder cannot be listed while the parameterised classes are being set up. */
private val KNOWN_SAMPLES = listOf(
    "1_wave_on_plain_paper.jpg", "2_two_bumps_on_ruled_paper.jpg",
    "3_wave_in_chalk_on_a_board.jpg", "4_wave_on_a_tilted_page.jpg")

/** File names of the bundled test drawings (assets/samples), in the order the home screen lists them. */
fun bundledSampleNames(): List<String> = try {
    PhotoLoader.samples(InstrumentationRegistry.getInstrumentation().targetContext).ifEmpty { KNOWN_SAMPLES }
} catch (t: Throwable) {
    Log.w(TAG, "could not list assets/samples, using the known names", t)
    KNOWN_SAMPLES
}

/** More rounds than the teacher check will ever have: a check still open after this many is stuck. */
const val TEACHER_CHECK_MAX_ROUNDS = 6

/**
 * True when the status chip says the graph is shape only and numbers are not spoken. The wording has
 * been "Shape only. Numbers not spoken: ..." and "Shape only, no numbers: ...".
 */
fun chipSaysShapeOnly(chip: String): Boolean {
    val c = chip.lowercase()
    return "shape only" in c && ("not spoken" in c || "no numbers" in c) && "confirmed" !in c
}

/** Every digit in the text: ASCII, Devanagari, and any other script's decimal digits. Empty means none. */
fun digitsIn(text: String): String =
    text.filter { it in '0'..'9' || it in '\u0966'..'\u096F' || it.isDigit() }

/**
 * Adds the app's state to every failure, so a failure can be understood from the test report alone.
 * It must run inside the compose rule (a higher order), while the activity is still alive.
 */
class FailureContextRule(private val describe: () -> String) : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            try {
                base.evaluate()
            } catch (e: AssumptionViolatedException) {
                throw e
            } catch (t: Throwable) {
                val context = try { describe() } catch (x: Throwable) { "The app state could not be read: $x" }
                Log.e(TAG, "FAILED ${description.displayName}\n$context", t)
                val wrapped = AssertionError("${t.message ?: t.javaClass.name}\n$context", t)
                wrapped.stackTrace = t.stackTrace      // keep the report pointing at the failing line
                throw wrapped
            }
        }
    }
}

/**
 * Shared base of the on-device tests. Each test starts a fresh MainActivity (and so a fresh
 * SessionViewModel) on the home screen, with tap to hear switched off.
 *
 * Timeouts can be stretched on a slow emulator:
 *   -Pandroid.testInstrumentationRunnerArguments.timeoutScale=3
 */
abstract class SparshUiTest {

    @get:Rule(order = 0)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule(order = 1)
    val failureContext = FailureContextRule { appState() }

    private val timeoutScale: Float =
        InstrumentationRegistry.getArguments().getString("timeoutScale")?.toFloatOrNull()?.takeIf { it >= 1f } ?: 1f

    /** For things that happen at once or within a few frames. */
    protected val shortWait: Long get() = (10_000 * timeoutScale).toLong()

    /** For OpenCV extraction. */
    protected val longWait: Long get() = (30_000 * timeoutScale).toLong()

    /** For reading the axis numbers. Longer than the app's own limit for that reading (40 s), so the app gives up first. */
    protected val tickWait: Long get() = (50_000 * timeoutScale).toLong()

    private var cachedVm: SessionViewModel? = null
    private var cachedFor: MainActivity? = null

    /** The view model of the activity that is on screen now. Looked up again after the activity is recreated. */
    protected val vm: SessionViewModel
        get() {
            val activity = composeRule.activity
            if (cachedFor !== activity || cachedVm == null) {
                cachedVm = composeRule.runOnUiThread<SessionViewModel> {
                    ViewModelProvider(activity)[SessionViewModel::class.java]
                }
                cachedFor = activity
            }
            return cachedVm!!
        }

    @Before
    fun startOnHomeWithTapToHearOff() {
        if (vm.screen.value == Screen.WELCOME) composeRule.runOnUiThread { vm.finishWelcome() }
        waitFor("the home screen at the start of the test") { vm.screen.value == Screen.HOME }
        // With tap to hear on, the first tap on a student button only speaks its name.
        vm.tapToHear.value = false
        composeRule.waitForIdle()
    }

    // ---------------------------------------------------------------- waiting

    /** Waits on app state, not on a fixed sleep. A timeout says what was being waited for. */
    protected fun waitFor(what: String, timeoutMs: Long = shortWait, condition: () -> Boolean) {
        val start = SystemClock.elapsedRealtime()
        try {
            composeRule.waitUntil(timeoutMs, condition)
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("Timed out after ${SystemClock.elapsedRealtime() - start} ms waiting for: $what", e)
        }
    }

    protected fun waitForScreen(screen: Screen, timeoutMs: Long = shortWait) =
        waitFor("screen $screen with busy false", timeoutMs) { vm.screen.value == screen && !vm.busy.value }

    // ---------------------------------------------------------------- step log

    protected fun lastStepNumber(): Int = AppGraph.steps.all().lastOrNull()?.n ?: 0

    protected fun stepsSince(mark: Int): List<Step> = AppGraph.steps.all().filter { it.n > mark }

    /** What the step log says was spoken after the mark: answers (the detail of a "spoke" step) and guidance words. */
    protected fun spokenTextsSince(mark: Int): List<String> = stepsSince(mark).mapNotNull {
        when {
            it.action.startsWith("spoke") -> it.detail
            it.source == "guide" -> it.action
            else -> null
        }
    }

    // ---------------------------------------------------------------- finding and pressing

    protected fun tagExists(tag: String): Boolean =
        composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    protected fun tagShown(tag: String): Boolean {
        if (!tagExists(tag)) return false
        return try { composeRule.onNodeWithTag(tag).assertIsDisplayed(); true } catch (e: AssertionError) { false }
    }

    protected fun tagEnabled(tag: String): Boolean {
        val nodes = composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes()
        return nodes.size == 1 && !nodes[0].config.contains(SemanticsProperties.Disabled)
    }

    /**
     * The spoken name and all text of the node with this tag, joined, for assertions and messages.
     * Null when there is no such node. The app's two-line buttons carry their name as a content
     * description and hide their text lines from the semantics tree.
     */
    protected fun textOf(tag: String): String? {
        val node = composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().firstOrNull() ?: return null
        val parts = ArrayList<String>()
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.forEach { parts += it }
        node.config.getOrNull(SemanticsProperties.Text)?.forEach { parts += it.text }
        node.config.getOrNull(SemanticsProperties.EditableText)?.let { parts += it.text }
        return parts.joinToString(" | ")
    }

    /** Brings a node into view when it sits inside a scrolling column. A node outside any scroller is left alone. */
    protected fun scrollIntoView(matcher: SemanticsMatcher, node: SemanticsNodeInteraction) {
        val scrollable = composeRule.onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes()
        if (scrollable.isNotEmpty()) node.performScrollTo()
    }

    /** The node with this tag, scrolled into view and checked to be on screen. */
    protected fun show(tag: String): SemanticsNodeInteraction {
        val node = composeRule.onNodeWithTag(tag)
        node.assertExists("Nothing on screen carries the test tag \"$tag\".")
        scrollIntoView(hasTestTag(tag), node)
        return node.assertIsDisplayed()
    }

    /** One tap on the node with this tag. Fails with a clear message when it is missing or disabled. */
    protected fun clickTag(tag: String) {
        show(tag).assertIsEnabled().performClick()
        composeRule.waitForIdle()
    }

    /**
     * Five buttons are always on the dock; the rest are in the "More questions" sheet that "btn_more" opens.
     * With tap to hear on, the first tap on "btn_more" only names it, so a second tap may be needed.
     */
    protected fun showPanelButton(tag: String) {
        if (tagShown(tag)) return
        repeat(2) { if (!tagExists(tag) && tagShown("btn_more")) clickTag("btn_more") }
        // The sheet scrolls; a button below its fold exists but is not yet on screen.
        if (tagExists(tag)) { show(tag); return }
        if (!tagShown(tag)) {
            throw AssertionError("The button \"$tag\" is neither on the dock nor in the More questions sheet (looked before and after btn_more).")
        }
    }

    /**
     * Presses one question button and returns what the app then says it spoke.
     * Guards against an empty pass: the press must have produced an answer, not only the button's name.
     */
    protected fun ask(intent: Intent): Spoken? {
        val tag = "btn_" + intent.name
        val label = Phrases.label(intent)
        showPanelButton(tag)
        val mark = lastStepNumber()
        clickTag(tag)
        val said = vm.spoken.value
        if (intent != Intent.STOP) {
            if (said == null) throw AssertionError("Nothing was spoken after pressing \"${label.en}\" ($tag).")
            if (said.en.trim().equals(label.en, ignoreCase = true)) {
                throw AssertionError(
                    "Pressing \"${label.en}\" ($tag) only spoke the button's name. Tap to hear seems to be on " +
                        "(vm.tapToHear is ${vm.tapToHear.value}).")
            }
            if (stepsSince(mark).none { it.detail == said.en }) {
                throw AssertionError(
                    "After pressing \"${label.en}\" ($tag) the step log has no new entry for what was spoken " +
                        "(\"${said.en}\"), so the press may not have been answered. New steps: ${stepsSince(mark)}")
            }
        }
        return said
    }

    /**
     * The number the teacher check asks for. The check hides its numbers from screen readers on purpose and
     * carries them in a custom semantics key that only a test can read.
     */
    private fun teacherCheckTarget(): Int? =
        composeRule.onAllNodes(hasTestTag("gate_prompt"), useUnmergedTree = true).fetchSemanticsNodes()
            .firstOrNull()?.config?.getOrNull(GateTargetKey)

    /** Which of the three choices shows this number. */
    private fun teacherCheckChoiceShowing(number: Int): Int? = (0..2).firstOrNull { i ->
        composeRule.onAllNodes(hasTestTag("gate_choice_$i"), useUnmergedTree = true).fetchSemanticsNodes()
            .firstOrNull()?.config?.getOrNull(GateTargetKey) == number
    }

    /**
     * Presses one choice in every round of the teacher check, the right one or a wrong one. The check never says
     * which round was wrong, so it always has to be played to its end.
     */
    private fun playTeacherCheck(right: (round: Int) -> Boolean) {
        var rounds = 0
        while (tagExists("gate_choice_0")) {
            if (++rounds > TEACHER_CHECK_MAX_ROUNDS) throw AssertionError("The teacher check did not end after $TEACHER_CHECK_MAX_ROUNDS rounds.")
            val target = teacherCheckTarget() ?: throw AssertionError("The test could not read the number the teacher check asks for.")
            val shown = teacherCheckChoiceShowing(target) ?: throw AssertionError("No choice shows the number $target the teacher check asks for.")
            clickTag("gate_choice_${if (right(rounds)) shown else (shown + 1) % 3}")
            composeRule.waitForIdle()
        }
    }

    private fun openTeacherCheck() {
        show("btn_teacher").performTouchInput { longClick() }
        waitFor("the teacher check (tag gate_choice_0) after a long press on btn_teacher") { tagExists("gate_choice_0") }
    }

    /** Opens the teacher check and plays it with a wrong number in the rounds where [right] is false. */
    protected fun failTheTeacherCheck(right: (round: Int) -> Boolean = { false }) {
        openTeacherCheck()
        playTeacherCheck(right)
    }

    /** Opens the teacher dialog with a long press on the teacher button and the right number in every round. */
    protected fun openTeacherDialog() {
        openTeacherCheck()
        playTeacherCheck { true }
        waitFor("the teacher dialog (tag teacher_cancel) after the teacher check") { tagExists("teacher_cancel") }
    }

    // ---------------------------------------------------------------- opening a graph

    /** Opens a practice shape by its index in FakeScenes.all() and returns the ready trace surface. */
    /** Practice graphs and test photos are on the Practice screen, one tap from home. */
    protected fun openPracticeList() {
        if (!tagExists("home_practice")) return
        clickTag("home_practice")
        waitForScreen(Screen.PRACTICE)
    }

    protected fun openPracticeShape(index: Int): TraceSurface {
        if (!tagExists("fake_$index")) openPracticeList()
        clickTag("fake_$index")
        return waitForTraceSurface()
    }

    /**
     * Opens a bundled drawing and waits for the real extraction to end. Returns the screen reached:
     * TRACE, RETAKE, or HOME when the image could not be opened (vm.notice then says why).
     */
    protected fun openSample(assetName: String): Screen {
        val start = SystemClock.elapsedRealtime()
        if (!tagExists("sample_$assetName")) openPracticeList()
        clickTag("sample_$assetName")
        waitFor("the extraction of $assetName to end (screen TRACE or RETAKE, or a notice, and busy false)", longWait) {
            val v = vm
            !v.busy.value && (v.screen.value == Screen.TRACE || v.screen.value == Screen.RETAKE || v.notice.value != null)
        }
        Log.i(TAG, "opened $assetName in ${SystemClock.elapsedRealtime() - start} ms, reached ${vm.screen.value}, " +
            "stage times (ms) ${vm.stageMillis}")
        return vm.screen.value
    }

    /** Opens a bundled drawing and insists on the trace screen. */
    protected fun openSampleOnTrace(assetName: String): TraceSurface {
        val reached = openSample(assetName)
        if (reached != Screen.TRACE) {
            throw AssertionError(
                "Opening $assetName ended on $reached, not TRACE. Retake reason: ${vm.retake.value}, " +
                    "notice: ${vm.notice.value}, stage times (ms): ${vm.stageMillis}")
        }
        return waitForTraceSurface()
    }

    // ---------------------------------------------------------------- the trace surface

    private fun findTraceView(root: View): TraceView? {
        if (root is TraceView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) findTraceView(root.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun keyboardVisible(): Boolean {
        val activity = composeRule.activity
        return composeRule.runOnUiThread<Boolean> {
            activity.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
        }
    }

    /** The surface, or null while the view is missing, not laid out, or the engine is laid out for another scene or size. */
    private fun surfaceIfReady(): TraceSurface? {
        val v = vm
        if (v.screen.value != Screen.TRACE) return null
        val scene = v.scene.value ?: return null
        val activity = composeRule.activity
        return composeRule.runOnUiThread<TraceSurface?> {
            val view = findTraceView(activity.window.decorView)
            val p = AppGraph.engine.prepared
            if (view == null || p == null || p.scene !== scene) null
            else if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) null
            else {
                val r = FloatArray(4)
                PreparedScene.plotRect(view.width, view.height, view.resources.displayMetrics.density, AppGraph.cfg, r)
                if (r[0] == p.plotLeft && r[1] == p.plotTop && r[2] == p.plotW && r[3] == p.plotH) TraceSurface(this, view, p)
                else null
            }
        }
    }

    /**
     * Waits until the trace screen is up and the engine has laid the current scene out for the view's
     * present size. Touch positions computed before that would be wrong.
     */
    protected fun waitForTraceSurface(): TraceSurface {
        waitForScreen(Screen.TRACE)
        // A closing keyboard resizes the surface for a few hundred ms, and each resize lays the scene out again.
        try {
            composeRule.waitUntil(5_000) { !keyboardVisible() }
        } catch (e: ComposeTimeoutException) {
            Log.w(TAG, "the soft keyboard is still visible on the trace screen; carrying on")
        }
        var found: TraceSurface? = null
        waitFor("the trace surface to be laid out and attached to the engine for the current scene") {
            found = surfaceIfReady()
            found != null
        }
        return found!!
    }

    /**
     * Runs a step that touches the surface, and repeats it when the engine laid the scene out again
     * while the step ran (a late resize forgets the finger position). Assert on the result afterwards,
     * not inside the block.
     */
    protected fun <T> onStableSurface(what: String, block: (TraceSurface) -> T): T {
        repeat(3) { attempt ->
            val surface = waitForTraceSurface()
            val result = block(surface)
            if (AppGraph.engine.prepared === surface.prepared) return result
            Log.w(TAG, "$what: the surface was laid out again during the step, repeating (attempt ${attempt + 1})")
            SystemClock.sleep(300)
        }
        throw AssertionError("$what: the trace surface was laid out again on each of 3 attempts, so its size is not settling.")
    }

    /** Result of asking a question while a finger rests on the curve. fingerXN is NaN when the touch never reached the engine. */
    protected class Asked(val said: Spoken?, val fingerXN: Float, val band: Int)

    /** Puts a finger on the curve, presses the question button while it rests there, then lifts. */
    protected fun askWithFingerOnCurve(intent: Intent, fraction: Float = 0.4f): Asked {
        val asked = onStableSurface("asking ${intent.name} with a finger on the curve") { s ->
            val pt = s.curvePoint(fraction)
            s.down(pt.x, pt.y)
            // A question is answered for where the finger rested, so rest it there for real.
            SystemClock.sleep(AppGraph.cfg.answerDwellMs + 100)
            val xn = AppGraph.engine.lastFingerXN
            val band = AppGraph.engine.lastBand
            // Questions about the finger are in the "More questions" sheet, which covers the graph, so a student
            // lifts the finger first; a lift inside the plot keeps the place the finger rested on.
            val dock = intent in setOf(Intent.STOP, Intent.DESCRIBE)
            val said = if (dock) try { ask(intent) } finally { s.up() } else { s.up(); ask(intent) }
            Asked(said, xn, band)
        }
        if (asked.fingerXN.isNaN()) {
            throw AssertionError("The touch on the curve did not reach the trace engine (lastFingerXN is NaN).")
        }
        return asked
    }

    // ---------------------------------------------------------------- failure report

    private fun appState(): String {
        val sb = StringBuilder("--- app state when the test failed ---\n")
        val v = cachedVm
        if (v == null) {
            sb.append("view model: not reached\n")
        } else {
            sb.append("screen: ${v.screen.value}, busy: ${v.busy.value}, tap to hear: ${v.tapToHear.value}\n")
            val sp = v.spoken.value
            sb.append("last spoken (en): ${sp?.en ?: "nothing yet"}\n")
            sb.append("last spoken (hi): ${sp?.hi ?: "nothing yet"}\n")
            val s = v.scene.value
            sb.append(
                if (s == null) "scene: none\n"
                else "scene: \"${s.title?.text ?: "from a photo"}\", state ${s.state}, ${s.curves.size} curve(s), " +
                    "${s.curvePoints.size} point(s), ${s.landmarks.size} landmark(s)\n")
            sb.append("gate reason: ${v.gateReason.value}, retake: ${v.retake.value}, notice: ${v.notice.value}, ")
            sb.append("photo: ${v.photo.value?.let { "${it.width} x ${it.height}" } ?: "none"}\n")
            sb.append("stage times (ms): ${v.stageMillis}\n")
        }
        sb.append("OpenCV loaded: ${SparshApp.openCvLoaded}\n")
        try {
            val e = AppGraph.engine
            sb.append("trace engine: band ${e.lastBand}, finger (${e.lastFingerXN}, ${e.lastFingerYN}), ")
            sb.append("mode ${e.presenter.value.mode}, laid out ${e.prepared != null}\n")
        } catch (x: Throwable) {
            sb.append("trace engine: not readable ($x)\n")
        }
        sb.append("last step-log lines:\n")
        val lines = AppGraph.steps.lines().takeLast(12)
        if (lines.isEmpty()) sb.append("  (none)\n") else lines.forEach { sb.append("  ").append(it).append('\n') }
        // The full semantics tree goes to logcat: too long for a message, but it shows what was on screen.
        try {
            composeRule.onAllNodes(isRoot()).printToLog(TAG)
            sb.append("(the semantics tree of the screen is in logcat under the tag $TAG)\n")
        } catch (x: Throwable) {
            sb.append("(the semantics tree could not be printed: ${x.javaClass.simpleName})\n")
        }
        return sb.toString()
    }

    /** For TraceSurface: runs a block on the main thread and waits for it. */
    internal fun <T> onMain(block: () -> T): T = composeRule.runOnUiThread(block)
}

/**
 * The plain Android view the student traces on, together with the layout the engine is using for it.
 * Coordinates are view pixels, as in MotionEvent.getX and getY.
 *
 * down, moveTo, up and stroke hand MotionEvents straight to the view on the main thread, which is
 * deterministic. injectDown and injectUp send real pointer events through the window instead.
 */
class TraceSurface internal constructor(
    private val test: SparshUiTest, val view: TraceView, val prepared: PreparedScene) {

    private var downTime = 0L
    private var eventTime = 0L
    private var lastX = 0f
    private var lastY = 0f

    /** A vertex of the curve, so exactly on the line. fraction 0 is the left end, 1 the right end. */
    fun curvePoint(fraction: Float): PointF {
        val n = prepared.vx.size
        if (n == 0) throw AssertionError("The scene has no curve vertices to touch.")
        val i = (fraction.coerceIn(0f, 1f) * (n - 1)).roundToInt()
        return PointF(prepared.vx[i], prepared.vy[i])
    }

    /** count vertices spread evenly from the left end to the right end. */
    fun curvePoints(count: Int): List<PointF> = List(count) { curvePoint(it / (count - 1).toFloat()) }

    /** Distance in view pixels from a point to the nearest curve vertex. */
    fun distanceToCurvePx(x: Float, y: Float): Float {
        var best = Float.MAX_VALUE
        for (i in prepared.vx.indices) {
            val dx = prepared.vx[i] - x
            val dy = prepared.vy[i] - y
            val d = dx * dx + dy * dy
            if (d < best) best = d
        }
        return sqrt(best)
    }

    /** The point inside the plot that is farthest from the curve. Fails when even that is inside the outer band. */
    fun farPoint(): PointF {
        val p = prepared
        val cfg = AppGraph.cfg
        val needPx = (cfg.radiiMm.last() * cfg.hysteresis + 2f) * p.pxPerMm
        var best = PointF(p.plotLeft, p.plotTop)
        var bestD = -1f
        for (ix in 0..16) for (iy in 0..10) {
            val x = p.plotLeft + p.plotW * ix / 16f
            val y = p.plotTop + p.plotH * iy / 10f
            val d = distanceToCurvePx(x, y)
            if (d > bestD) { bestD = d; best = PointF(x, y) }
        }
        if (bestD < needPx) {
            throw AssertionError(
                "No point of the plot is far enough from the curve for band 0: the farthest is " +
                    "${bestD / p.pxPerMm} mm away and ${needPx / p.pxPerMm} mm is needed " +
                    "(view ${view.width} x ${view.height} px, ${p.pxPerMm} px per mm).")
        }
        return best
    }

    private fun send(action: Int, x: Float, y: Float) {
        val ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        try { view.dispatchTouchEvent(ev) } finally { ev.recycle() }
        lastX = x
        lastY = y
    }

    fun down(x: Float, y: Float) = test.onMain {
        downTime = SystemClock.uptimeMillis()
        eventTime = downTime
        send(MotionEvent.ACTION_DOWN, x, y)
    }

    fun moveTo(x: Float, y: Float) = test.onMain {
        eventTime += 10
        send(MotionEvent.ACTION_MOVE, x, y)
    }

    fun up() = test.onMain {
        eventTime = maxOf(eventTime + 10, SystemClock.uptimeMillis())     // the finger was down for as long as it really was
        send(MotionEvent.ACTION_UP, lastX, lastY)
    }

    /** One event with several fingers on the surface. changed is the index of the finger the action is about. */
    fun fingers(action: Int, changed: Int, vararg at: Pair<Int, PointF>) = test.onMain {
        if (action == MotionEvent.ACTION_DOWN) { downTime = SystemClock.uptimeMillis(); eventTime = downTime } else eventTime += 10
        val ids = Array(at.size) { i -> MotionEvent.PointerProperties().apply { id = at[i].first; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val places = Array(at.size) { i -> MotionEvent.PointerCoords().apply { x = at[i].second.x; y = at[i].second.y; pressure = 1f; size = 1f } }
        val ev = MotionEvent.obtain(downTime, eventTime, action or (changed shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), at.size, ids, places,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        try { view.dispatchTouchEvent(ev) } finally { ev.recycle() }
    }

    /** One stroke, down at the first point and up at the last, delivered in one go on the main thread. */
    fun stroke(points: List<PointF>) = test.onMain {
        require(points.isNotEmpty())
        downTime = SystemClock.uptimeMillis()
        eventTime = downTime
        send(MotionEvent.ACTION_DOWN, points[0].x, points[0].y)
        for (i in 1 until points.size) {
            eventTime += 10
            send(MotionEvent.ACTION_MOVE, points[i].x, points[i].y)
        }
        eventTime += 10
        send(MotionEvent.ACTION_UP, lastX, lastY)
    }

    private fun inject(action: Int, x: Float, y: Float) {
        val loc = IntArray(2)
        test.onMain { view.getLocationOnScreen(loc) }
        val ev = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, loc[0] + x, loc[1] + y, 0)
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        try {
            // Not on the main thread: this call waits until the app has handled the event.
            InstrumentationRegistry.getInstrumentation().sendPointerSync(ev)
        } catch (e: SecurityException) {
            throw AssertionError(
                "A real touch at screen (${loc[0] + x}, ${loc[1] + y}) landed on a window that is not the app's. " +
                    "Is the emulator locked, or is a system dialog or the keyboard covering the surface?", e)
        } finally {
            ev.recycle()
        }
        lastX = x
        lastY = y
    }

    /** A real finger-down sent through the window, so it passes the system and the Compose host on its way to the view. */
    fun injectDown(x: Float, y: Float) {
        downTime = SystemClock.uptimeMillis()
        inject(MotionEvent.ACTION_DOWN, x, y)
    }

    fun injectUp() = inject(MotionEvent.ACTION_UP, lastX, lastY)

    /** A view position expressed in the coordinates of a Compose node, for performTouchInput on that node. */
    fun inNode(node: SemanticsNode, x: Float, y: Float): Offset {
        val loc = IntArray(2)
        test.onMain { view.getLocationInWindow(loc) }
        val origin = node.positionInWindow
        return Offset(loc[0] - origin.x + x, loc[1] - origin.y + y)
    }
}
