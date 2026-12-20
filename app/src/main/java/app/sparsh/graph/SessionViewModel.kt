package app.sparsh.graph

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.sparsh.graph.capture.PhotoLoader
import app.sparsh.graph.core.gate.GateReason
import app.sparsh.graph.core.gate.ScaleGate
import app.sparsh.graph.core.qa.Answer
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.scene.AxisCal
import app.sparsh.graph.core.scene.RectPx
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import app.sparsh.graph.vision.AxesHint
import app.sparsh.graph.vision.AxisProposal
import app.sparsh.graph.vision.ExtractResult
import app.sparsh.graph.vision.RetakeReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Screen { HOME, TRACE, FIX_AXES, NUMBERS, RETAKE, DIAGNOSTICS, SETTINGS, LENS, DIAGRAM, PRACTICE, PROGRESS, WELCOME, AI_LOG, PHONE_CHECK, CAMERA, LIVE }

/** What the app last said, kept so a sighted person can read it with the sound off. */
data class Spoken(val hi: String, val en: String)

class SessionViewModel(app: Application) : AndroidViewModel(app) {
    private companion object {
        /** Reading axis numbers takes a second or two on a phone; the first run on a slow device took about 20 s. */
        const val TICK_READ_LIMIT_MS = 40_000L
    }

    private val welcomePrefs = app.getSharedPreferences("welcome", android.content.Context.MODE_PRIVATE)
    // The first launch opens the audio tour; after that, home.
    private val _screen = MutableStateFlow(if (welcomePrefs.getBoolean("done", false)) Screen.HOME else Screen.WELCOME)

    /** Ends the first-launch tour for good. */
    fun finishWelcome() { welcomePrefs.edit().putBoolean("done", true).apply(); _screen.value = Screen.HOME }
    val screen: StateFlow<Screen> = _screen
    private val _scene = MutableStateFlow<Scene?>(null)
    val scene: StateFlow<Scene?> = _scene
    /** The upright photo every screen shows. Null for practice shapes. */
    private val _photo = MutableStateFlow<Bitmap?>(null)
    val photo: StateFlow<Bitmap?> = _photo
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val _retake = MutableStateFlow<RetakeReason?>(null)
    val retake: StateFlow<RetakeReason?> = _retake
    private val _proposal = MutableStateFlow<AxisProposal?>(null)
    val proposal: StateFlow<AxisProposal?> = _proposal
    private val _gateReason = MutableStateFlow(GateReason.NOT_CONFIRMED)
    val gateReason: StateFlow<GateReason> = _gateReason
    private val _spoken = MutableStateFlow<Spoken?>(null)
    val spoken: StateFlow<Spoken?> = _spoken
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice
    /** True while the axis numbers are being read. Separate from [busy]: the teacher can type meanwhile. */
    private val _readingTicks = MutableStateFlow(false)
    val readingTicks: StateFlow<Boolean> = _readingTicks
    /** Why the last Fix axes attempt changed nothing, shown on that screen. */
    private val _fixProblem = MutableStateFlow<String?>(null)
    val fixProblem: StateFlow<String?> = _fixProblem

    @Volatile var stageMillis: Map<String, Long> = emptyMap()
        private set

    /**
     * Student buttons speak their name on the first tap and act on the second, for a student who cannot
     * see them and has no screen reader running. A sighted presenter can switch it off on the home screen.
     */
    val tapToHear = MutableStateFlow(welcomePrefs.getBoolean("tapToHear", true))
    fun setTapToHear(on: Boolean) { tapToHear.value = on; welcomePrefs.edit().putBoolean("tapToHear", on).apply() }

    /** Show the first-launch introduction again ("How Sparsh works" on the home screen). */
    fun replayWelcome() { welcomeStep = 0; _screen.value = Screen.WELCOME }

    /** "How Sparsh works": straight to the explanation (the vibration lesson for a blind user, the intro page
     *  otherwise), without asking language and who is using the phone again. */
    fun replayIntro() { welcomeStep = if (tapToHear.value) 2 else 4; _screen.value = Screen.WELCOME }
    /** The step the welcome opens on. */
    var welcomeStep = 0

    /** True once the opening hint has been spoken for the current graph, so it is not repeated on every return. */
    var hintGiven = false

    /** The diagram being explored in Diagram mode, or null while choosing one. */
    val diagram = kotlinx.coroutines.flow.MutableStateFlow<app.sparsh.graph.diagram.Diagram?>(null)

    /** Set by "Learn to trace": the next graph opens with a short spoken lesson on what the cues mean. */
    var learning = false

    fun learnToTrace() {
        learning = true
        openFake(app.sparsh.graph.core.scene.FakeScenes.all()[2])
    }

    /** Where the four marks stood and what was typed at them when the teacher confirmed: x1, x2, y1, y2, in working pixels. */
    class ConfirmedMarks(val places: List<Float>, val texts: List<String>)

    /** Shown again when a confirmed graph's numbers are opened, so the app's own reading cannot replace them unseen. */
    var confirmedMarks: ConfirmedMarks? = null
        private set

    // Kept here, not on the trace screen: leaving the graph and coming back must not clear the wait.
    var gateFails = 0
    var gateClosedUntil = 0L

    /**
     * Moves to another screen. Ignored while a photo is being read: the read ends by choosing the screen
     * itself, and a screen change in between would let its result land under a student's finger.
     */
    fun go(s: Screen) {
        if (_busy.value) return
        if (s != Screen.FIX_AXES) _fixProblem.value = null
        _screen.value = s
    }
    fun notice(text: String?) { _notice.value = text }

    fun setScene(s: Scene) { _scene.value = s }

    /** Where a graph or diagram was opened from, so Back returns there (Practice, or Home for photos). */
    var cameFrom: Screen = Screen.HOME
    fun leaveTo(): Screen = if (cameFrom == Screen.PRACTICE) Screen.PRACTICE else Screen.HOME

    fun openFake(s: Scene) {
        cameFrom = if (_screen.value == Screen.PRACTICE) Screen.PRACTICE else Screen.HOME
        _photo.value = null
        _proposal.value = null
        _gateReason.value = GateReason.PRACTICE_SHAPE
        _spoken.value = null
        hintGiven = false
        _scene.value = s
        confirmedMarks = null
        log("user", "opened practice shape", s.title?.text ?: "")
        _screen.value = Screen.TRACE
    }

    /** Gallery photos are read in place. A camera photo is the app's own temporary file and is deleted once read. */
    fun loadUri(uri: Uri, deleteAfter: Boolean = false, autoDiagram: Boolean = false) = loadWith("photo", autoDiagram) {
        try { PhotoLoader.load(getApplication(), uri) }
        finally { if (deleteAfter) discard(uri) }
    }

    /** Removes a camera file the app made. A photo of a child's notebook page must not stay on the phone. */
    fun discard(uri: Uri) {
        try { getApplication<Application>().contentResolver.delete(uri, null, null) } catch (e: Exception) { }
    }
    /** What the live camera is taking a photo for: a graph or diagram ("feel"), or a page for Lens ("read"). */
    var cameraFor = "feel"
    /** Open the live camera ready to find a thing ("Find something" on the home screen). */
    var liveFind = false
    /** A page photographed by the live camera for Lens, waiting to be read. */
    val lensPhoto = kotlinx.coroutines.flow.MutableStateFlow<Bitmap?>(null)

    /** A photo taken by the live camera, already in memory. */
    fun loadBitmap(bmp: Bitmap, autoDiagram: Boolean = true) = loadWith("live camera photo", autoDiagram) { bmp }
    fun loadSample(name: String) = loadWith("sample $name") { PhotoLoader.loadAsset(getApplication(), "samples/$name") }

    private fun loadWith(what: String, autoDiagram: Boolean = false, decode: () -> Bitmap) {
        if (_busy.value) return
        cameFrom = Screen.HOME
        _notice.value = null
        viewModelScope.launch {
            _busy.value = true
            try {
                val bmp = withContext(Dispatchers.IO) { decode() }
                log("user", "loaded $what", "${bmp.width} x ${bmp.height}")
                extract(bmp, null, autoDiagram)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _notice.value = "That image could not be opened."
            } catch (e: OutOfMemoryError) {
                _notice.value = "That image is too large for this phone. Try a smaller photo."
            } finally {
                _busy.value = false
            }
        }
    }

    /** Runs extraction again on the photo being shown, with the three tapped axis points. */
    fun fixAxes(hint: AxesHint) {
        val bmp = _photo.value ?: return
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                extract(bmp, hint)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                clearGraph()
                _retake.value = RetakeReason.INTERNAL_ERROR
                _screen.value = Screen.RETAKE
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun extract(bmp: Bitmap, hint: AxesHint?, autoDiagram: Boolean = false) {
        _fixProblem.value = null
        if (!SparshApp.openCvLoaded) {
            clearGraph()
            _photo.value = bmp
            _retake.value = RetakeReason.INTERNAL_ERROR
            _screen.value = Screen.RETAKE
            return
        }
        when (val r = AppGraph.extractor.extract(bmp, hint = hint, params = AppGraph.params)) {
            is ExtractResult.Ok -> {
                stageMillis = r.stageMillis
                _photo.value = r.displayPhoto
                _proposal.value = null
                _spoken.value = null
                hintGiven = false
                val f = r.scene.frame
                _gateReason.value = if (f.xAxisYN == null && f.yAxisXN == null) GateReason.NO_AXES else GateReason.NOT_CONFIRMED
                _scene.value = r.scene
                confirmedMarks = null
                log("vision", "curve read from photo", "${r.scene.curves.size} path(s), ${r.scene.landmarks.size} landmark(s)")
                _screen.value = Screen.TRACE
            }
            is ExtractResult.Retake -> {
                if (hint != null && _scene.value != null) {
                    // Fix axes on a graph that already works: a failed second read must not throw the good graph away.
                    _fixProblem.value = "With those three points the curve could not be read (${r.reason.name.lowercase().replace('_', ' ')}). The graph is unchanged. Try again or cancel."
                    log("vision", "fix axes changed nothing", r.reason.name)
                    return
                }
                clearGraph()
                // Not one curve: if the photo is a diagram (labels, outlines), open it in Diagram mode instead of
                // asking for a retake. A dark or blank photo still asks for a retake.
                if (autoDiagram && r.reason != RetakeReason.TOO_DARK) {
                    val d = app.sparsh.graph.diagram.Diagrams.fromBitmap(getApplication(), bmp) { a, b -> log("diagram", a, b) }
                    if (d != null && d.parts.isNotEmpty()) {
                        log("vision", "not one curve; opened as a diagram", r.reason.name)
                        diagram.value = d
                        _screen.value = Screen.DIAGRAM
                        return
                    }
                }
                _photo.value = r.displayPhoto ?: bmp
                _retake.value = r.reason
                log("vision", "asked for a retake", r.reason.name)
                _screen.value = Screen.RETAKE
            }
        }
    }

    /** The previous graph must never stay traceable behind a photo that could not be read. */
    private fun clearGraph() {
        _scene.value = null
        confirmedMarks = null
        _proposal.value = null
        _spoken.value = null
    }

    private var tickJob: Job? = null
    private var tickRun = 0
    private var tickPhoto: Bitmap? = null
    private var tickPlot: RectPx? = null

    /** Reads the axis numbers as a proposal for the teacher. Nothing is spoken from a proposal. */
    fun proposeTicks() {
        val bmp = _photo.value ?: return
        val s = _scene.value ?: return
        val plot = s.frame.plotPx
        if (tickJob?.isActive == true && tickPhoto === bmp && tickPlot == plot) return      // already being read
        // A read for an earlier graph, or for the axes before Fix axes, would only be thrown away at its end.
        tickJob?.cancel()
        tickPhoto = bmp; tickPlot = plot
        val mine = ++tickRun
        _readingTicks.value = true
        tickJob = viewModelScope.launch {
            var p = AxisProposal(null, null)
            try {
                // A reader that never answers must not hold the screen for ever.
                p = withTimeoutOrNull(TICK_READ_LIMIT_MS) {
                    withContext(Dispatchers.Default) { AppGraph.ticks.propose(bmp, s.frame) }
                } ?: AxisProposal(null, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("vision", "reading axis numbers failed", e.javaClass.simpleName)
            } finally {
                if (mine == tickRun) _readingTicks.value = false
            }
            // The graph may have been replaced while the reader ran: a proposal for another frame is dropped.
            if (_photo.value !== bmp || _scene.value?.frame?.plotPx != s.frame.plotPx) return@launch
            _proposal.value = p
            if (_scene.value?.state != SceneState.VERIFIED) _gateReason.value = when {
                p.x == null || p.y == null -> GateReason.TOO_FEW_TICKS
                !p.x.candidate || !p.y.candidate -> GateReason.TICKS_INCONSISTENT
                else -> GateReason.NOT_CONFIRMED
            }
            log("vision", "read axis numbers as a proposal", "x ticks ${p.x?.ticks?.size ?: 0}, y ticks ${p.y?.ticks?.size ?: 0}")
        }
    }

    /** The teacher typed or accepted the four axis values. Only now may numbers be spoken. */
    fun confirmNumbers(x0: Double, x1: Double, y0: Double, y1: Double, marks: ConfirmedMarks? = null) {
        val s = _scene.value ?: return
        val x = AxisCal(x0, x1, Source.TEACHER)
        val y = AxisCal(y0, y1, Source.TEACHER)
        val state = ScaleGate.decide(curveFound = s.curves.isNotEmpty(), x = x, y = y)
        _scene.value = s.copy(frame = s.frame.copy(xAxis = x, yAxis = y), state = state)
        confirmedMarks = marks
        log("teacher", "confirmed axis numbers", "x $x0 to $x1, y $y0 to $y1")
        if (state == SceneState.VERIFIED) AppGraph.speech.speak(Phrases.confirmed.hi, Phrases.confirmed.en)
        if (state == SceneState.VERIFIED) _spoken.value = Spoken(Phrases.confirmed.hi, Phrases.confirmed.en)
        _screen.value = Screen.TRACE
    }

    fun keepShapeOnly() {
        val s = _scene.value ?: return
        _scene.value = s.copy(frame = s.frame.copy(xAxis = null, yAxis = null), state = SceneState.SHAPE_ONLY)
        confirmedMarks = null
        _spoken.value = null      // the last sentence may hold numbers that are no longer allowed
        if (_gateReason.value != GateReason.TOO_FEW_TICKS && _gateReason.value != GateReason.TICKS_INCONSISTENT) {
            _gateReason.value = GateReason.NOT_CONFIRMED
        }
        log("teacher", "kept the graph as shape only")
        _screen.value = Screen.TRACE
    }

    /** Speaks an answer and records it for the on-screen line and the step log. */
    fun say(answer: Answer, why: String) {
        if (answer.hi.isBlank() && answer.en.isBlank()) return
        AppGraph.speech.speak(answer.hi, answer.en)
        _spoken.value = Spoken(answer.hi, answer.en)
        log("app", "spoke: $why", answer.en)
    }

    fun log(source: String, action: String, detail: String = "") =
        AppGraph.steps.add(SystemClock.elapsedRealtime(), source, action, detail)
}
