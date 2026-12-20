package app.sparsh.graph.ui

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import app.sparsh.graph.ai.VoiceInput
import app.sparsh.graph.core.ai.Agent
import app.sparsh.graph.core.ai.Command
import app.sparsh.graph.core.ai.PhraseRouter
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import app.sparsh.graph.trace.TraceEngine
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Flags
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.core.guide.Dir4
import app.sparsh.graph.core.guide.GuideCue
import app.sparsh.graph.core.guide.GuideEngine
import app.sparsh.graph.core.guide.GuideOut
import app.sparsh.graph.core.qa.Answer
import app.sparsh.graph.core.qa.Intent
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.qa.Resolvers
import app.sparsh.graph.core.qa.Said
import app.sparsh.graph.core.qa.ScreenPhrases
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.testTag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.score.DrawBackResult
import app.sparsh.graph.core.score.DrawBackScorer
import app.sparsh.graph.trace.SweepPlayer
import app.sparsh.graph.trace.TraceMode
import app.sparsh.graph.trace.TraceView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import sparsh.curve.CurveMath
import sparsh.curve.Pt

/** Plain fields read on every finger event. Not Compose state, so events cause no recomposition. */
private class Live {
    @Volatile var drawing = false
    @Volatile var guideOn = true
    var disposed = false
    var fingerDown = false
    /** Set by Stop while a finger rests on the graph: no guidance for that finger until it has lifted. */
    var quietUntilLift = false
    /** Spoken after the screen has closed, when a student leaves with Back. */
    var goodbye: Said? = null
    var sweep: Job? = null
    var curves: List<PathEl> = emptyList()
    var plotWmm = 0f
    var plotHmm = 0f
    val guide = GuideEngine()

    fun cancelSweep() { sweep?.cancel(); sweep = null }
    var out: GuideOut = GuideOut { _, _ -> }
    var onStrokeEnd: () -> Unit = {}
}

/** Height of the line at x, or NaN where there is no line. Does not allocate. */
private fun yAtCurves(curves: List<PathEl>, x: Float): Float {
    for (i in curves.indices) {
        val p = curves[i].points
        if (p.isEmpty()) continue
        if (x >= p[0].x - 0.005f && x <= p[p.size - 1].x + 0.005f) return CurveMath.yAt(p, x)
    }
    return Float.NaN
}

/** Asks the guide about the last finger place. t is in the time base of touch events. Does not allocate. */
private fun Live.askGuide(engine: TraceEngine, t: Long, active: Boolean) {
    if (quietUntilLift) return
    val xn = engine.lastFingerXN
    val yn = engine.lastFingerYN
    guide.onFinger(xn * plotWmm, yn * plotHmm, yAtCurves(curves, xn) * plotHmm, engine.lastBand, t, active, out)
}

private fun word(d: Dir4): Phrases.Word = when (d) {
    Dir4.UP -> Phrases.Word("ऊपर", "up", "\u2191")
    Dir4.DOWN -> Phrases.Word("नीचे", "down", "\u2193")
    Dir4.LEFT -> Phrases.Word("बाएँ", "left", "\u2190")
    Dir4.RIGHT -> Phrases.Word("दाएँ", "right", "\u2192")
}

/** Band, pitch and mode for a sighted presenter. Its own composable, so only this text redraws while tracing. */
@Composable
private fun PresenterChip() {
    val st by AppGraph.engine.presenter.collectAsStateWithLifecycle()
    if (!st.active && st.mode != TraceMode.SWEEP) return
    Text(
        "band ${st.band}   ${st.freqHz.toInt()} Hz   ${st.mode.name.lowercase()}",
        fontSize = 12.sp, color = Dust, maxLines = 1,
        modifier = Modifier.clearAndSetSemantics { })
}

/** How long a first tap keeps a button armed, and how long a first Back waits for the second. */
private const val ARM_MS = 5000L

/** A tap this soon after a button has acted is an unsure repeat, not a new request. */
private const val REPEAT_GUARD_MS = 800L

/** Questions refused while the student is drawing from memory. */
private val WHILE_DRAWING_REFUSED = setOf(Intent.PLAY_SWEEP, Intent.WHERE_AM_I, Intent.VALUE_HERE, Intent.SLOPE_HERE, Intent.GUIDE_PEAK)

/** How long the teacher check waits before it closes by itself. */
private const val GATE_MS = 25_000L

/**
 * The number the teacher check asks for, and the number on each choice, for on-device tests only. Android's accessibility layer does not carry
 * custom keys, so a screen reader cannot read it out.
 */
val GateTargetKey = SemanticsPropertyKey<Int>("GateTarget")

/** One round of the sight check in front of the teacher menu: a two digit number to find among three. */
private class TeacherGate(val target: Int, val choices: List<Int>, val round: Int, val allRight: Boolean) {
    /** The next round. Whether this choice was right is not shown until the last one, so a guess learns nothing. */
    fun after(chosen: Int) = next(round + 1, allRight && chosen == target)

    companion object {
        const val ROUNDS = 2
        fun next(round: Int = 1, allRight: Boolean = true): TeacherGate {
            val picked = (11..98).shuffled().take(3)
            return TeacherGate(picked.random(), picked, round, allRight)
        }
    }
}

/** After this many failed checks in a row the next one has to wait, longer each time, so guessing does not pay. */
private const val GATE_FREE_FAILS = 2
private const val GATE_WAIT_MS = 15_000L

/** How long the teacher menu stays open with nobody using it. */
private const val MENU_MS = 45_000L

/** A finger can rest without sending events, so the guide is also asked this often while one is down. */
private const val GUIDE_TICK_MS = 120L

/** The button panel never scrolls, so system text larger than this would push the Hindi names out of it. */
private const val MAX_FONT_SCALE = 1.3f

/**
 * The student's screen. The trace surface fills the left; nothing is drawn over it, so no label can take a
 * finger away from the graph under TalkBack. Status sits in a bar above it and the last spoken sentence in a
 * bar below. The button panel on the right never scrolls: Stop is always in the same top corner.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TraceScreen(vm: SessionViewModel) {
    val scene by vm.scene.collectAsStateWithLifecycle()
    val s: Scene = scene ?: run { LaunchedEffect(Unit) { vm.go(Screen.HOME) }; return }
    val photo by vm.photo.collectAsStateWithLifecycle()
    val reason by vm.gateReason.collectAsStateWithLifecycle()
    val spoken by vm.spoken.collectAsStateWithLifecycle()
    val tapToHear by vm.tapToHear.collectAsStateWithLifecycle()
    val exploring = rememberTouchExploration()
    val context = LocalContext.current
    val engine = AppGraph.engine
    val tone = AppGraph.tone
    val haptic = AppGraph.haptic
    val speech = AppGraph.speech
    val speechProblem by speech.problem.collectAsStateWithLifecycle()
    var traceView by remember { mutableStateOf<TraceView?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val live = remember { Live() }

    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var drawMode by remember { mutableStateOf(false) }
    var stroke by remember { mutableStateOf<List<Pt>?>(null) }
    var result by remember { mutableStateOf<DrawBackResult?>(null) }
    var arrow by remember { mutableStateOf<String?>(null) }
    var arrowAt by remember { mutableStateOf(0L) }
    var lastBack by remember { mutableStateOf(0L) }
    var guideOn by remember { mutableStateOf(Flags.GUIDED_TRACE) }   // the one-word rescue; Stop quiets it for the finger that is down
    var page by remember { mutableStateOf(0) }
    var armed by remember { mutableStateOf<String?>(null) }
    var armedAt by remember { mutableStateOf(0L) }
    var teacherMenu by remember { mutableStateOf(false) }
    // The teacher menu sits behind a check that needs sight: press the number shown, among three.
    var gate by remember { mutableStateOf<TeacherGate?>(null) }
    var firedCell by remember { mutableStateOf<String?>(null) }
    var voiceState by remember { mutableStateOf<VoiceState>(VoiceState.Idle) }
    val history = remember { ArrayList<Agent.Turn>() }
    val voice = remember { VoiceInput(context) }
    DisposableEffect(Unit) { onDispose { voice.cancel() } }
    // Filled in below, once startListening exists; a plain holder, not state, so setting it causes no recomposition.
    val onMicAnswer = remember { arrayOf<(Boolean) -> Unit>({}) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onMicAnswer[0](granted) }
    val onWindowText = remember { arrayOf<(String?) -> Unit>({}) }
    val voiceWindow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> onWindowText[0](VoiceInput.textFrom(r.data)) }
    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    var firedAt by remember { mutableStateOf(0L) }

    fun armGuide(findStart: Boolean) {
        val pts = s.curvePoints
        if (!Flags.GUIDED_TRACE || pts.isEmpty() || live.plotWmm <= 0f) return
        val sx = pts.first().x * live.plotWmm
        val sy = pts.first().y * live.plotHmm
        val ex = pts.last().x * live.plotWmm
        if (findStart) live.guide.findStart(sx, sy, ex) else live.guide.follow(sx, sy, ex)
    }

    // Lay the scene out for this view size. Runs again when the scene changes (for example after confirm).
    LaunchedEffect(s, viewSize) {
        if (viewSize.width > 0 && viewSize.height > 0) {
            val dm = context.resources.displayMetrics
            engine.attach(s, viewSize.width, viewSize.height, dm.xdpi, dm.ydpi, dm.densityDpi, dm.density)
            live.curves = s.curves
            engine.prepared?.let { p ->
                live.plotWmm = p.plotW / p.pxPerMm
                live.plotHmm = p.plotH / p.pxPerMm
            }
            if (guideOn && !live.drawing) armGuide(findStart = false)
        }
    }

    // Spoken once when tracing begins: the hint, the refusal sentence for an unconfirmed photo, and how to
    // use the screen without sight (which differs with TalkBack on and off).
    LaunchedEffect(Unit) {
        if (vm.hintGiven) return@LaunchedEffect
        vm.hintGiven = true
        if (exploring) delay(700)      // let TalkBack finish announcing the new screen first
        val parts = ArrayList<Said>()
        if (vm.learning) { vm.learning = false; parts += LearnPhrases.lesson } else parts += Phrases.traceHint
        if (photo != null && s.state != SceneState.VERIFIED) parts += Phrases.refusal
        if (exploring) parts += Phrases.slowHint else if (tapToHear) parts += if (portrait) Phrases.buttonsHintBelow else Phrases.buttonsHint
        vm.say(Answer(parts.joinToString(" ") { it.hi }, parts.joinToString(" ") { it.en }), "opening hint")
    }

    // The tone runs only while the screen is started. Speech ducks it instead of fighting it.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> tone.start()
                Lifecycle.Event.ON_STOP -> {
                    // Speech too: the engine runs in its own process and would talk over a phone call.
                    live.cancelSweep(); tone.stop(); haptic.stop(); speech.stop()
                    live.fingerDown = false
                    gate = null; teacherMenu = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            live.disposed = true
            live.drawing = false
            live.cancelSweep()
            live.guide.stop()
            tone.stop(); haptic.stop(); speech.stop()
            engine.detach()
            live.goodbye?.let { speech.speak(it.hi, it.en) }
        }
    }
    LaunchedEffect(Unit) {
        speech.speaking.collect { tone.duck = if (it) AppGraph.cfg.duckWhileSpeaking else 1f }
    }
    // Guidance for a finger that rests: a timer on the view, because a still finger may send no events at all.
    DisposableEffect(traceView) {
        val v = traceView
        val tick = object : Runnable {
            override fun run() {
                if (live.fingerDown && live.guideOn && !live.drawing && !speech.speaking.value) live.askGuide(engine, SystemClock.uptimeMillis(), true)
                v?.postDelayed(this, GUIDE_TICK_MS)
            }
        }
        v?.postDelayed(tick, GUIDE_TICK_MS)
        onDispose { v?.removeCallbacks(tick) }
    }
    // The finger dot is pushed straight to the view, about 30 times a second, without recomposing the screen.
    LaunchedEffect(traceView) {
        val v = traceView ?: return@LaunchedEffect
        engine.presenter.collect { v.setPresenter(it) }
    }
    LaunchedEffect(arrowAt) { if (arrow != null) { delay(1500); arrow = null } }

    // Two or three equations drawn together: say which line the finger is on when it moves to another one, and
    // where the lines meet when the finger reaches that point (it also gets the landmark buzz).
    LaunchedEffect(s) {
        val names = s.curves.mapNotNull { it.label?.text }.distinct()
        val meets = s.landmarks.filter { it.role == app.sparsh.graph.core.scene.PointRole.INTERSECTION }
        if (names.size < 2 && meets.isEmpty()) return@LaunchedEffect
        var lastRole: app.sparsh.graph.core.scene.PointRole? = null
        var lastLine = -1
        engine.presenter.collect { st ->
            if (!st.active) { lastRole = null; return@collect }
            val fx = engine.lastFingerXN; val fy = engine.lastFingerYN
            if (fx.isNaN() || fy.isNaN()) return@collect
            if (st.landmark == app.sparsh.graph.core.scene.PointRole.INTERSECTION && lastRole != st.landmark) {
                val m = meets.minByOrNull { (it.at.x - fx) * (it.at.x - fx) + (it.at.y - fy) * (it.at.y - fy) }
                if (m != null) vm.say(Answer("रेखाएँ यहाँ मिलती हैं: ${m.label?.text}।", "The lines meet here: ${m.label?.text}."), "lines meet")
            }
            lastRole = st.landmark
            if (names.size > 1 && st.band >= AppGraph.cfg.answerMinBand && st.landmark == null) {
                var best = -1; var bestD = Float.MAX_VALUE
                for (c in s.curves) {
                    val k = names.indexOf(c.label?.text ?: continue)
                    for (p in c.points) { val d = (p.x - fx) * (p.x - fx) + (p.y - fy) * (p.y - fy); if (d < bestD) { bestD = d; best = k } }
                }
                if (best >= 0 && best != lastLine) {
                    lastLine = best
                    vm.say(Answer("रेखा ${best + 1}।", "Line ${best + 1}."), "on line ${best + 1}: ${names[best]}")
                }
            }
        }
    }

    SideEffect {
        live.guideOn = guideOn
        live.out = GuideOut { cue, dir ->
            when (cue) {
                GuideCue.ON_LINE -> tone.blip(true)
                else -> {
                    val w = when (cue) {
                        GuideCue.AT_START -> Phrases.Word("शुरुआत। दाएँ चलिए।", "Start. Go right.", "\u2192")
                        GuideCue.LINE_END -> Phrases.Word("रेखा का अंत।", "End of the line.", "")
                        else -> word(dir ?: Dir4.RIGHT)
                    }
                    speech.speak(w.hi, w.en)
                    arrow = w.arrow.ifEmpty { null }
                    arrowAt = SystemClock.elapsedRealtime()
                    vm.log("guide", "said: ${w.en}")
                }
            }
        }
        live.onStrokeEnd = onStrokeEnd@{
            val drawn = engine.endStroke()
            if (live.disposed) return@onStrokeEnd
            val r = DrawBackScorer.score(s.curves, drawn)
            stroke = drawn
            result = r
            if (r.complete) {
                live.drawing = false
                drawMode = false
                if (guideOn) armGuide(findStart = false)
                vm.say(Answer(r.feedbackHi, r.feedbackEn), "draw-back score ${r.score}")
            } else {
                vm.say(Answer(r.feedbackHi, r.feedbackEn), "draw-back was too short")
                engine.beginStroke()
            }
        }
    }

    fun leaveDraw() {
        if (live.drawing) { engine.endStroke(); live.drawing = false }
        drawMode = false
        if (guideOn) armGuide(findStart = false)
    }

    fun ask(intent: Intent) {
        vm.log("user", "pressed: ${Phrases.label(intent).en}")
        // Whatever comes next, a sweep asked for earlier must not start late or play under another answer.
        live.cancelSweep()
        when (intent) {
            Intent.STOP -> {
                // Stop means silence: the answer, the sweep, a running "Guide me" search, and the one-word rescue
                // for the finger that is down now. The rescue comes back when that finger lifts and touches again.
                speech.stop()
                live.guide.stop()
                live.quietUntilLift = live.fingerDown
                armed = null
                if (drawMode) {
                    leaveDraw()
                    vm.say(Answer(ScreenPhrases.drawingStopped.hi, ScreenPhrases.drawingStopped.en), "drawing stopped")
                } else if (guideOn) armGuide(findStart = false)
            }
            in WHILE_DRAWING_REFUSED if live.drawing -> {
                // These would give the answer away, or answer about a finger that is busy drawing.
                vm.say(Answer(ScreenPhrases.finishDrawingFirst.hi, ScreenPhrases.finishDrawingFirst.en), "refused while drawing")
            }
            Intent.PLAY_SWEEP -> {
                if (engine.presenter.value.active) {
                    // A finger on the graph cancels the sweep at once, so it would say "Listen" and play nothing.
                    vm.say(Answer(ScreenPhrases.liftFinger.hi, ScreenPhrases.liftFinger.en), "play sound refused: finger down")
                    return
                }
                vm.say(Resolvers.answer(intent, s, null), "play sound")
                var job: Job? = null
                job = scope.launch {
                    // Wait for the spoken "listen" to finish, so the sound is not played ducked under it.
                    // Clear the reference only if it is still this sweep: a newer one may have replaced it.
                    try {
                        // Still talking after this long: the sweep is dropped, not played under the speech.
                        if (withTimeoutOrNull(6000) { speech.speaking.first { !it } } != null) {
                            delay(200)
                            SweepPlayer(engine).play()
                        }
                    } finally { if (live.sweep === job) live.sweep = null }
                }
                live.sweep = job
            }
            Intent.DRAW_BACK -> {
                live.guide.stop()
                stroke = null; result = null
                drawMode = true
                live.drawing = true
                engine.beginStroke()
                vm.say(Resolvers.answer(intent, s, null), "draw-back started")
            }
            else -> vm.say(
                Resolvers.answer(intent, s, engine.answerXN, engine.answerYN, Resolvers.Glass(live.plotWmm, live.plotHmm, AppGraph.cfg.radiiMm[0])),
                Phrases.label(intent).en)
        }
    }

    fun guideMe() {
        live.quietUntilLift = false
        live.cancelSweep()
        if (live.drawing) {
            // Spoken, not greyed out: a disabled button is silent, and silence reads as a missed tap.
            vm.say(Answer(ScreenPhrases.finishDrawingFirst.hi, ScreenPhrases.finishDrawingFirst.en), "refused while drawing")
            return
        }
        guideOn = true
        vm.say(Answer(Phrases.guideStart.hi, Phrases.guideStart.en), "guide to the start")
        armGuide(findStart = true)
    }

    // ---- The voice assistant: hear a question, let the cloud AI (or the offline phrase rules) choose, answer. ----

    /** What the app's own rules say about this graph now. The AI may use these words and nothing else. */
    fun facts(): String = buildString {
        val numbers = Resolvers.numbersAllowed(s)
        appendLine(if (numbers) "Numbers: exact (confirmed by a teacher, or drawn from an equation); they may be spoken exactly as written below."
                   else "Numbers: NOT confirmed by a teacher. Never say any number; give positions in words only.")
        appendLine("Graph title: ${s.title?.text ?: "a graph from a photo"}")
        val glass = Resolvers.Glass(live.plotWmm, live.plotHmm, AppGraph.cfg.radiiMm[0])
        listOf(Intent.DESCRIBE, Intent.HOW_MANY_PEAKS, Intent.WHERE_PEAK, Intent.WHERE_TROUGH, Intent.WHERE_CROSS_X).forEach { i ->
            val a = Resolvers.answer(i, s, null)
            appendLine("${Phrases.label(i).en}: ${a.en}")
        }
        val fx = engine.answerXN
        if (!fx.isNaN()) {
            listOf(Intent.WHERE_AM_I, Intent.SLOPE_HERE, Intent.VALUE_HERE).forEach { i ->
                appendLine("${Phrases.label(i).en} (at the finger): ${Resolvers.answer(i, s, fx, engine.answerYN, glass).en}")
            }
        } else appendLine("The finger is not on the graph now.")
        appendLine("Drawing from memory now: ${live.drawing}")
    }

    fun runCommand(c: Command) {
        when (c) {
            is Command.Ask -> ask(c.intent)
            Command.GuideMe -> guideMe()
            is Command.Explain -> vm.say(Answer(c.hi, c.en), "assistant explained")
        }
    }

    fun answerByRules(heard: String) {
        val c = PhraseRouter.route(heard)
        if (c == null) {
            vm.log("agent:rules", "no match", heard)
            vm.say(Answer(AssistantPhrases.notUnderstood.hi, AssistantPhrases.notUnderstood.en), "question not understood")
            return
        }
        vm.log("agent:rules", "chose ${commandName(c)}", heard)
        runCommand(c)
    }

    // Filled in below, where the quiz is defined; a plain holder so the voice path can reach it.
    val quizAloud = remember { arrayOf<(String) -> Boolean>({ false }) }

    fun handleHeard(heard: String) {
        vm.log("voice", "heard", heard)
        if (quizAloud[0](heard)) { voiceState = VoiceState.Idle; return }
        voiceState = VoiceState.Thinking(heard)
        if (!app.sparsh.graph.ai.Brains.any) { voiceState = VoiceState.Idle; answerByRules(heard); return }
        scope.launch {
            val f = facts()
            app.sparsh.graph.ai.Earcons.thinking(scope)
            val got = withTimeoutOrNull(15_000) { app.sparsh.graph.ai.Brains.text(Agent.systemPrompt(), Agent.userPrompt(f, heard, history)) }
            app.sparsh.graph.ai.Earcons.stopThinking()
            if (live.disposed) return@launch
            voiceState = VoiceState.Idle
            val reply = got?.text
            val who = "agent:" + (got?.who ?: "ai")
            val decision = reply?.let { Agent.parse(it) }
            when (val checked = decision?.let { Agent.check(it, f) }) {
                is Agent.Checked.Ok -> {
                    vm.log(who, "chose ${decision.action}", heard)
                    history += Agent.Turn(heard, if (checked.command is Command.Explain) decision.en else "(app action ${decision.action})")
                    while (history.size > 6) history.removeAt(0)
                    runCommand(checked.command)
                }
                is Agent.Checked.Refused -> { vm.log(who, "refused by the app", checked.why); answerByRules(heard) }
                null -> { vm.log(who, if (reply == null) "no reply in time" else "reply not understood"); answerByRules(heard) }
            }
        }
    }

    fun startListening() {
        speech.stop()
        live.cancelSweep()
        haptic.landmark()
        voiceState = VoiceState.Listening
        voice.listen(
            hindi = speech.speaksHindi,
            onListening = { tone.blip(true) },
            onResult = { heard ->
                if (live.disposed) return@listen
                voiceState = VoiceState.Idle
                when (heard) {
                    is VoiceInput.Heard.Text -> handleHeard(heard.text)
                    VoiceInput.Heard.Nothing -> vm.say(Answer(AssistantPhrases.notHeard.hi, AssistantPhrases.notHeard.en), "nothing heard")
                    is VoiceInput.Heard.NeedsFallback -> {
                        // Usually: the phone's recogniser lacks the Hindi pack (code 13). Google's own voice window
                        // works over the network, so the question is still heard now.
                        vm.log("voice", "recogniser failed, code ${heard.code}; opening the voice typing window")
                        if (voice.windowAvailable) {
                            voiceState = VoiceState.Listening
                            try { voiceWindow.launch(voice.windowIntent(speech.speaksHindi)) }
                            catch (e: Exception) { voiceState = VoiceState.Idle; vm.say(Answer(AssistantPhrases.noRecogniser.hi, AssistantPhrases.noRecogniser.en), "no voice window") }
                        } else vm.say(Answer(AssistantPhrases.noRecogniser.hi, AssistantPhrases.noRecogniser.en), "no speech recogniser")
                    }
                }
            })
    }

    fun askByVoice() {
        vm.log("user", "pressed: Ask a question")
        if (voiceState != VoiceState.Idle) { voice.cancel(); voiceState = VoiceState.Idle; return }
        if (live.drawing) { vm.say(Answer(ScreenPhrases.finishDrawingFirst.hi, ScreenPhrases.finishDrawingFirst.en), "refused while drawing"); return }
        if (!voice.available) { vm.say(Answer(AssistantPhrases.noRecogniser.hi, AssistantPhrases.noRecogniser.en), "no speech recogniser"); return }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startListening()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }
    onWindowText[0] = { heard ->
        voiceState = VoiceState.Idle
        if (heard == null) vm.say(Answer(AssistantPhrases.notHeard.hi, AssistantPhrases.notHeard.en), "nothing heard in the voice window")
        else handleHeard(heard)
    }
    LaunchedEffect(Unit) { AppGraph.debugHeard.collect { handleHeard(it) } }
    onMicAnswer[0] = { granted ->
        if (granted) startListening()
        else vm.say(Answer(AssistantPhrases.micRefused.hi, AssistantPhrases.micRefused.en), "microphone refused")
    }

    /**
     * One press of a student button. With TalkBack on, its own double tap is the confirmation, so act at once.
     * With TalkBack off a blind student cannot know what a button is, so the first tap says its name and only
     * a second tap on the same button, soon after, uses it.
     */
    fun press(tag: String, name: Said, immediate: Boolean, action: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        // TalkBack, when it runs, names and activates buttons itself.
        val twoStep = tapToHear && !exploring && !immediate && !AppGraph.speech.screenReaderOn
        // Start drawing and Stop drawing share one place on the screen, so they count as one button here.
        val cell = if (tag == "btn_DRAW_BACK" || tag == "btn_stop_drawing") "cell_draw" else tag
        // A child unsure whether a tap registered taps again: an extra tap just after a button has acted is
        // dropped, so it cannot cut off the answer or arm the button a second time.
        if (twoStep && firedCell == cell && now - firedAt < REPEAT_GUARD_MS) return
        if (!twoStep || (armed == tag && now - armedAt < ARM_MS)) {
            armed = null
            firedCell = cell
            firedAt = now
            action()
        } else {
            armed = tag
            armedAt = now
            vm.say(Answer(name.hi, name.en), "named a button")
        }
    }
    LaunchedEffect(armed, armedAt) { if (armed != null) { delay(ARM_MS); armed = null } }

    fun backPress() {
        val now = SystemClock.elapsedRealtime()
        // Someone who can see the screen leaves with one tap. A blind student confirms with a second tap, so a stray
        // touch on the corner cannot close the graph under their finger.
        if (!tapToHear || AppGraph.speech.screenReaderOn) { vm.go(vm.leaveTo()); return }
        if (now - lastBack < ARM_MS) { live.goodbye = ScreenPhrases.graphClosed; vm.go(vm.leaveTo()) }
        else {
            lastBack = now
            haptic.landmark()      // a second channel, in case speech is not working
            speech.speak(Phrases.backAgain.hi, Phrases.backAgain.en)
        }
    }
    BackHandler { backPress() }
    var moreOpen by remember { mutableStateOf(false) }
    var quiz by remember { mutableStateOf<QuizTask?>(null) }
    var quizTries by remember { mutableStateOf(0) }
    var quizStart by remember { mutableStateOf(0L) }
    var quizDone by remember { mutableStateOf(0) }
    var quizRight by remember { mutableStateOf(0) }

    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE))) {
    @Composable
    fun teacherTile() {
        val l = Phrases.teacher
        val shape = RoundedCornerShape(14.dp)
        Column(
            Modifier.size(width = 64.dp, height = 56.dp).clip(shape).border(2.dp, Line, shape)
                .testTag("btn_teacher")
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = "open the teacher menu",
                    onLongClick = {
                        vm.log("teacher", "asked for the teacher menu")
                        if (SystemClock.elapsedRealtime() < vm.gateClosedUntil) {
                            vm.say(Answer(ScreenPhrases.teacherGateWait.hi, ScreenPhrases.teacherGateWait.en), "teacher check is waiting")
                        } else {
                            gate = TeacherGate.next()
                            vm.say(Answer(ScreenPhrases.teacherGate.hi, ScreenPhrases.teacherGate.en), "teacher check shown")
                        }
                    },
                    // A blind student hears only that it is the teacher's; someone who can see the screen opens the check at once.
                    onClick = {
                        if (!tapToHear && SystemClock.elapsedRealtime() >= vm.gateClosedUntil) { gate = TeacherGate.next(); vm.say(Answer(ScreenPhrases.teacherGate.hi, ScreenPhrases.teacherGate.en), "teacher check shown") }
                        else vm.say(Answer(ScreenPhrases.teacherButton.hi, ScreenPhrases.teacherButton.en), "teacher button hint")
                    })
                .semantics { contentDescription = if (phoneSpeaksHindi()) l.hi else l.en },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Glyph(GlyphKind.TEACHER, Chalk, 22.dp)
            Text(if (phoneSpeaksHindi()) "शिक्षक" else "Teacher", fontSize = 11.sp, lineHeight = 12.sp, color = Dust, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
        }
    }

    @Composable
    fun graphArea(m: Modifier) {
        Column(m.padding(start = 8.dp, end = 8.dp, top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Top bar: the way back, what this graph is and whether numbers may be spoken, and the teacher's way in.
            Row(
                Modifier.fillMaxWidth().semantics { isTraversalGroup = true; traversalIndex = 2f },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconTile(GlyphKind.BACK, if (phoneSpeaksHindi()) "वापस" else "Back", tag = "btn_back") { backPress() }
                Column(Modifier.weight(1f)) {
                    Text(s.title?.text ?: "Your graph", fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = Chalk,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val chip = when {
                        drawMode -> "Drawing: one stroke, left to right"
                        s.state == SceneState.VERIFIED && s.frame.xAxis?.confirmedBy == app.sparsh.graph.core.scene.Source.SYNTHETIC -> "Exact numbers from the equation"
                        s.state == SceneState.VERIFIED -> "Numbers confirmed by a teacher"
                        reason == app.sparsh.graph.core.gate.GateReason.PRACTICE_SHAPE -> "Practice graph: shape only, no numbers"
                        else -> "Shape only, no numbers: ${reason.en}"
                    }
                    val chipColor = if (drawMode) Sun else if (s.state == SceneState.VERIFIED) Sky else Dust
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(9.dp).clip(RoundedCornerShape(5.dp)).background(chipColor).clearAndSetSemantics { })
                        Text(chip, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = chipColor, modifier = Modifier.testTag("chip_state"))
                    }
                }
                Text(arrow ?: "", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Sun, modifier = Modifier.clearAndSetSemantics { })
                result?.takeIf { it.complete && !drawMode }?.let {
                    Text("Draw-back score ${it.score}/100", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OnBright, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Sun).padding(horizontal = 8.dp, vertical = 4.dp).testTag("chip_score"))
                }
                teacherTile()
            }
            speechProblem?.let {
                Text(it, fontSize = 13.sp, color = Warn, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
            }

            Box(
                // Clipped: a View that fills its canvas would otherwise paint over the bars above and below it.
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, LineQuiet, RoundedCornerShape(16.dp))
                    .clipToBounds().testTag("trace_surface")
                    .semantics { isTraversalGroup = true; traversalIndex = 0f }) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        TraceView(ctx, AppGraph.cfg).also { traceView = it }.apply {
                            contentDescription = if (phoneSpeaksHindi()) ScreenPhrases.surface.hi else ScreenPhrases.surface.en
                            onSized = { w, h -> viewSize = IntSize(w, h) }
                            // A fun interface, not a lambda with boxed arguments: nothing is allocated per event.
                            fingerListener = TraceView.FingerListener { x, y, t, active ->
                                live.fingerDown = active
                                if (!active) live.quietUntilLift = false      // here, so a lift while drawing counts too
                                if (active && live.sweep != null) live.cancelSweep()
                                engine.onFinger(x, y, t, active)
                                if (live.drawing) {
                                    if (!active) live.onStrokeEnd()
                                } else if (live.guideOn && (!active || !speech.speaking.value)) {
                                    // While the app is speaking the engine is not asked at all, so a word that
                                    // could not be said is not counted as said. A lift always goes through.
                                    live.askGuide(engine, t, active)
                                }
                            }
                        }
                    },
                    update = { v ->
                        v.setScene(s)
                        v.showCurve = !drawMode
                        v.setStroke(stroke)
                    })
                // The band and pitch readout is for development only: to a juror it looks like a debug build.
                if (Flags.PRESENTER_CHIPS && app.sparsh.graph.BuildConfig.DEBUG && false) Box(Modifier.align(Alignment.TopEnd).padding(8.dp)) { PresenterChip() }
            }

            // The caption: what was asked and what the app said, for a sighted helper. Fixed height so the graph never resizes.
            Row(
                // A fixed height: a bar that grew with the text would resize the graph under the student's finger.
                Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(14.dp)).background(Panel).padding(horizontal = 12.dp, vertical = 6.dp)
                    .clearAndSetSemantics { },   // the app already speaks this sentence
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val vs = voiceState
                if (vs != VoiceState.Idle) {
                    Glyph(GlyphKind.MIC, Chalk, 22.dp)
                    Text(if (vs is VoiceState.Thinking) "\u201C${vs.heard}\u201D  thinking..." else "Listening... ask your question now",
                        fontSize = 15.sp, lineHeight = 19.sp, color = Chalk, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                } else if (Flags.SAY_AND_SHOW) spoken?.let { sp ->
                    Column(Modifier.weight(1f)) {
                        // One language only, and the whole sentence: this bar is the only written instruction.
                        Text(if (speech.speaksHindi) sp.hi else sp.en, fontSize = 15.sp, lineHeight = 20.sp, color = Chalk, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    @Composable
    fun q(intent: Intent, m: Modifier, glyph: GlyphKind? = null, closeSheet: Boolean = false) {
        val l = Phrases.label(intent)
        val tag = "btn_" + intent.name
        TwoLineButton(l.en, l.hi, m, danger = intent == Intent.STOP, armed = armed == tag, tag = tag, glyph = glyph) {
            press(tag, l, immediate = intent == Intent.STOP) { if (closeSheet) moreOpen = false; ask(intent) }
        }
    }

    // The five buttons that never move. Everything else is one press away in "More questions".
    @Composable
    fun stopButton(m: Modifier) = q(Intent.STOP, m, GlyphKind.STOP)
    @Composable
    fun askButton(m: Modifier) {
        val l = when (voiceState) {
            VoiceState.Idle -> AssistantPhrases.askButton
            VoiceState.Listening -> AssistantPhrases.listeningButton
            is VoiceState.Thinking -> AssistantPhrases.thinkingButton
        }
        TwoLineButton(l.en, l.hi, m, strong = true, armed = armed == "btn_ask", tag = "btn_ask", glyph = GlyphKind.MIC) {
            press("btn_ask", AssistantPhrases.askButton, immediate = voiceState != VoiceState.Idle) { askByVoice() }
        }
    }
    @Composable
    fun guideButton(m: Modifier) {
        val l = Phrases.guideMe
        TwoLineButton(l.en, l.hi, m, enabled = Flags.GUIDED_TRACE, armed = armed == "btn_guide_me", tag = "btn_guide_me", glyph = GlyphKind.GUIDE) {
            press("btn_guide_me", l, immediate = false) { vm.log("user", "pressed: Guide me"); guideMe() }
        }
    }
    // ---- Quiz me: practice and assessment on this graph, checked by the app's own rules, logged for the teacher. ----
    fun quizTasks(): List<QuizTask> = listOfNotNull(
        // First, answered aloud: counting makes the student feel the whole graph before finding single points.
        QuizTask("number of peaks", "शिखरों की संख्या", Pt(0f, 0f), count = s.elements.count { it is app.sparsh.graph.core.scene.PointEl && it.role == app.sparsh.graph.core.scene.PointRole.PEAK }),
        Resolvers.extremePoint(s, highest = true)?.let { QuizTask("highest point", "सबसे ऊँचा बिंदु", it) },
        Resolvers.extremePoint(s, highest = false)?.let { QuizTask("lowest point", "सबसे नीचा बिंदु", it) })

    fun askQuiz(t: QuizTask) {
        quiz = t; quizTries = 0; quizStart = SystemClock.elapsedRealtime()
        if (t.count != null) {
            vm.say(Answer("इस ग्राफ़ में कितने शिखर हैं? पूरा छूकर देखिए, फिर नीचे संख्या दबाइए या बोलिए।",
                "How many peaks does this graph have? Feel all of it, then tap the number below, or say it."), "quiz: count peaks")
            return
        }
        vm.say(Answer("${t.hi} ढूँढिए। उँगली से रेखा पर चलिए, वहाँ रुकिए, फिर यही है दबाइए।",
            "Find the ${t.en}. Trace the line, rest your finger there, then press This is it."), "quiz: ${t.en}")
    }

    fun startQuiz() {
        quizDone = 0; quizRight = 0
        quizTasks().firstOrNull()?.let { askQuiz(it) } ?: vm.say(Answer("इस ग्राफ़ पर क्विज़ नहीं बन सका।", "No quiz for this graph."), "quiz: none")
    }

    /** A spoken answer to a counting question. True when it was one. */
    fun answerQuizAloud(heard: String): Boolean {
        val t = quiz ?: return false
        val want = t.count ?: return false
        val said = app.sparsh.graph.core.qa.SpokenNumber.parse(heard)
        if (said == null) { vm.say(Answer("संख्या बोलिए, जैसे दो।", "Say a number, like two."), "quiz: no number"); return true }
        quizTries++
        val secs = ((SystemClock.elapsedRealtime() - quizStart) / 1000).toInt()
        val right = said == want
        if (right || quizTries >= 3) {
            app.sparsh.graph.ProgressStore.add(s.title?.text ?: "Graph from a photo", t.en, right, secs, quizTries)
            vm.log("quiz", "${t.en}: ${if (right) "right" else "wrong"} (said $said, is $want)", "tries $quizTries, $secs s")
            quizDone++; if (right) quizRight++
            if (right) app.sparsh.graph.trace.HapticWords.correct(context.getSystemService(android.os.Vibrator::class.java))
            quiz = null
            val lead = if (right) Answer("सही! $want शिखर।", "Right! $want peaks.") else Answer("इसमें $want शिखर हैं।", "It has $want peaks.")
            val next = quizTasks().getOrNull(quizDone)
            if (next != null) { vm.say(lead, "quiz: next"); scope.launch { delay(2500); askQuiz(next) } }
            else vm.say(Answer("${lead.hi} क्विज़ पूरा: $quizDone में से $quizRight सही।", "${lead.en} Quiz done: $quizRight of $quizDone right."), "quiz: done")
        } else vm.say(Answer("फिर से गिनिए।", "Count again, from left to right."), "quiz: try again")
        return true
    }

    quizAloud[0] = { answerQuizAloud(it) }

    fun answerQuiz() {
        val t = quiz ?: return
        if (t.count != null) { vm.say(Answer("नीचे संख्या दबाइए।", "Tap the number below."), "quiz: tap a number"); return }
        val x = engine.answerXN
        if (x.isNaN()) { vm.say(Answer("पहले उँगली रेखा पर रखिए।", "First rest your finger on the line."), "quiz: no finger"); return }
        quizTries++
        val secs = ((SystemClock.elapsedRealtime() - quizStart) / 1000).toInt()
        val right = kotlin.math.abs(x - t.at.x) <= 0.07f
        val title = s.title?.text ?: "Graph from a photo"
        if (right || quizTries >= 3) {
            app.sparsh.graph.ProgressStore.add(title, t.en, right, secs, quizTries)
            vm.log("quiz", "${t.en}: ${if (right) "found" else "not found"}", "tries $quizTries, $secs s")
            quizDone++; if (right) quizRight++
            if (right) app.sparsh.graph.trace.HapticWords.correct(context.getSystemService(android.os.Vibrator::class.java))
            val next = quizTasks().getOrNull(quizDone)
            val lead = if (right) Answer("सही! यही ${t.hi} है। $secs सेकंड।", "Right! That is the ${t.en}. $secs seconds.")
                       else Answer("${t.hi} ${if (t.at.x > x) "दाईं" else "बाईं"} ओर था।", "The ${t.en} was further to the ${if (t.at.x > x) "right" else "left"}.")
            if (next != null) { vm.say(lead, "quiz: next"); scope.launch { delay(2500); askQuiz(next) } }
            else {
                quiz = null
                vm.say(Answer("${lead.hi} क्विज़ पूरा: ${quizDone} में से ${quizRight} सही।", "${lead.en} Quiz done: $quizRight of $quizDone right."), "quiz: done")
            }
        } else {
            val dir = if (t.at.x > x) Answer("थोड़ा दाएँ। फिर कोशिश कीजिए।", "Not yet. Try further right.") else Answer("थोड़ा बाएँ। फिर कोशिश कीजिए।", "Not yet. Try further left.")
            vm.say(dir, "quiz: try again")
        }
    }

    @Composable
    fun describeOrStopDrawing(m: Modifier) {
        // A counting question: tap the number (or say it with Ask a question), so it works in a quiet room too.
        if (quiz?.count != null && !drawMode) {
            Row(m, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..3).forEach { n ->
                    TwoLineButton("$n", "", Modifier.weight(1f).fillMaxHeight(), tag = "quiz_count_$n") {
                        press("quiz_count_$n", Said("$n", "$n"), immediate = false) { quizAloud[0](n.toString()) }
                    }
                }
            }
            return
        }
        if (quiz != null && !drawMode) {
            TwoLineButton("This is it", "यही है", m, strong = true, armed = armed == "btn_quiz_answer", tag = "btn_quiz_answer", glyph = GlyphKind.GUIDE) {
                press("btn_quiz_answer", Said("यही है", "This is it"), immediate = false) { answerQuiz() }
            }
            return
        }
        if (drawMode) {
            // Always on the dock while drawing, so there is always a way out.
            val l = Phrases.stopDrawing
            TwoLineButton(l.en, l.hi, m, armed = armed == "btn_stop_drawing", tag = "btn_stop_drawing", glyph = GlyphKind.STOP) {
                press("btn_stop_drawing", l, immediate = false) {
                    leaveDraw()
                    vm.say(Answer(ScreenPhrases.drawingStopped.hi, ScreenPhrases.drawingStopped.en), "drawing stopped")
                }
            }
        } else q(Intent.DESCRIBE, m, GlyphKind.DESCRIBE)
    }
    @Composable
    fun moreButton(m: Modifier) {
        val l = Phrases.more
        TwoLineButton(l.en, l.hi, m, armed = armed == "btn_more", tag = "btn_more", glyph = GlyphKind.MORE) {
            press("btn_more", l, immediate = false) {
                moreOpen = true
                // Said aloud, or opening the list sounds exactly like a missed tap.
                vm.say(Answer(MorePhrases.opened.hi, MorePhrases.opened.en), "opened more questions")
            }
        }
    }

    @Composable
    fun dock(m: Modifier) {
        Column(
            m.padding(horizontal = 8.dp, vertical = 6.dp).semantics { isTraversalGroup = true; traversalIndex = 1f },
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (portrait) {
                Row(Modifier.fillMaxWidth().weight(1.15f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    stopButton(Modifier.weight(1f).fillMaxHeight()); askButton(Modifier.weight(1.5f).fillMaxHeight()); guideButton(Modifier.weight(1f).fillMaxHeight())
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    describeOrStopDrawing(Modifier.weight(1f).fillMaxHeight()); moreButton(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    stopButton(Modifier.weight(1f).fillMaxHeight()); guideButton(Modifier.weight(1f).fillMaxHeight())
                }
                askButton(Modifier.fillMaxWidth().weight(1.25f))
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    describeOrStopDrawing(Modifier.weight(1f).fillMaxHeight()); moreButton(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }

    if (portrait) {
        Column(Modifier.fillMaxSize()) {
            graphArea(Modifier.fillMaxWidth().weight(1f))
            Spacer(Modifier.height(10.dp))   // a dead band, so a finger leaving the graph does not land on a button
            dock(Modifier.fillMaxWidth().height(232.dp))
        }
    } else {
        Row(Modifier.fillMaxSize()) {
            graphArea(Modifier.weight(1f).fillMaxHeight())
            Spacer(Modifier.width(10.dp))   // a dead band, so a finger leaving the graph does not land on a button
            dock(Modifier.width(300.dp).fillMaxHeight())
        }
    }

    // "More questions": the rest of the questions, grouped by what they are about, in one list that never pages.
    if (moreOpen) {
        ModalBottomSheet(
            onDismissRequest = { moreOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Ink, contentColor = Chalk, scrimColor = Color(0xCC000000),
            dragHandle = { Box(Modifier.padding(top = 10.dp).size(width = 48.dp, height = 5.dp).clip(RoundedCornerShape(3.dp)).background(Dust)) }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                @Composable
                fun pair(a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) {
                    Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        a(Modifier.weight(1f).fillMaxHeight()); b(Modifier.weight(1f).fillMaxHeight())
                    }
                }
                Section(L("Points on the graph", "ग्राफ़ के बिंदु"), "")
                pair({ q(Intent.WHERE_PEAK, it, closeSheet = true) }, { q(Intent.WHERE_TROUGH, it, closeSheet = true) })
                pair({ q(Intent.WHERE_CROSS_X, it, closeSheet = true) }, { q(Intent.HOW_MANY_PEAKS, it, closeSheet = true) })
                Section(L("Under your finger", "उँगली के नीचे"), "")
                pair({ q(Intent.WHERE_AM_I, it, closeSheet = true) }, { q(Intent.SLOPE_HERE, it, closeSheet = true) })
                pair({ q(Intent.VALUE_HERE, it, closeSheet = true) }, { q(Intent.GUIDE_PEAK, it, closeSheet = true) })
                Section(L("Practice", "अभ्यास"), "")
                pair({ q(Intent.PLAY_SWEEP, it, GlyphKind.PLAY, closeSheet = true) }, { m -> if (drawMode) Spacer(m) else q(Intent.DRAW_BACK, m, closeSheet = true) })
                pair({ m ->
                    TwoLineButton("Quiz me", "क्विज़", m, strong = true, armed = armed == "btn_quiz", tag = "btn_quiz", glyph = GlyphKind.LEARN) {
                        press("btn_quiz", Said("क्विज़", "Quiz me"), immediate = false) { moreOpen = false; startQuiz() }
                    }
                }, { m -> Spacer(m) })
            }
        }
    }

    }

    gate?.let { g ->
        // Closes by itself: a student who opened it by accident is not left with a dead screen.
        LaunchedEffect(g) {
            delay(GATE_MS)
            if (gate === g) { gate = null; vm.say(Answer(ScreenPhrases.teacherGateClosed.hi, ScreenPhrases.teacherGateClosed.en), "teacher check timed out") }
        }
        AlertDialog(
            containerColor = Panel, titleContentColor = Chalk, textContentColor = Chalk,
            onDismissRequest = { gate = null },
            confirmButton = {},
            dismissButton = { TwoLineButton("Cancel", "रद्द करें", tag = "gate_cancel", guided = false) { gate = null } },
            title = { Text("Teacher check") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // The number is not exposed to a screen reader, and the buttons are named only by position,
                    // so this step cannot be passed by listening. Confirming numbers needs a person who can
                    // read the photo, and this is where the app makes sure of it.
                    Text("${g.round} of ${TeacherGate.ROUNDS}: to open the teacher menu, press ${g.target}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clearAndSetSemantics { testTag = "gate_prompt"; set(GateTargetKey, g.target) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        g.choices.forEachIndexed { i, n ->
                            Box(
                                Modifier.weight(1f).heightIn(min = 64.dp).clip(RoundedCornerShape(14.dp)).background(Ink).border(1.5.dp, Line, RoundedCornerShape(14.dp))
                                    .testTag("gate_choice_$i")
                                    .clickable(role = Role.Button) {
                                        val done = g.after(n)
                                        if (g.round < TeacherGate.ROUNDS) gate = done
                                        else if (done.allRight) {
                                            gate = null; vm.gateFails = 0
                                            vm.log("teacher", "opened the teacher menu")
                                            teacherMenu = true
                                            vm.say(Answer(ScreenPhrases.teacherMenuOpen.hi, ScreenPhrases.teacherMenuOpen.en), "teacher menu open")
                                        } else {
                                            gate = null
                                            vm.gateFails++
                                            if (vm.gateFails >= GATE_FREE_FAILS) {
                                                vm.gateClosedUntil = SystemClock.elapsedRealtime() + GATE_WAIT_MS * (vm.gateFails - GATE_FREE_FAILS + 1)
                                            }
                                            vm.log("teacher", "teacher check failed")
                                            vm.say(Answer(ScreenPhrases.teacherGateClosed.hi, ScreenPhrases.teacherGateClosed.en), "teacher check failed")
                                        }
                                    }
                                    .clearAndSetSemantics { contentDescription = "Choice ${i + 1} of 3"; set(GateTargetKey, n) },
                                contentAlignment = Alignment.Center) {
                                Text(n.toString(), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Chalk)
                            }
                        }
                    }
                }
            })
    }

    if (teacherMenu) {
        LaunchedEffect(Unit) {
            delay(MENU_MS)
            teacherMenu = false
            vm.say(Answer(ScreenPhrases.teacherGateClosed.hi, ScreenPhrases.teacherGateClosed.en), "teacher menu timed out")
        }
        AlertDialog(
            containerColor = Panel, titleContentColor = Chalk, textContentColor = Chalk,
            onDismissRequest = { teacherMenu = false },
            confirmButton = {},
            title = { Text("Teacher menu") },
            text = {
                // Two columns: four full-width rows do not fit the height of a phone held sideways.
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (photo != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TwoLineButton("Check the numbers", "संख्याएँ जाँचिए", Modifier.weight(1f), tag = "teacher_numbers") {
                            teacherMenu = false; vm.go(Screen.NUMBERS)
                        }
                        TwoLineButton("Fix axes", "अक्ष बताइए", Modifier.weight(1f), tag = "teacher_fix_axes") {
                            teacherMenu = false; vm.go(Screen.FIX_AXES)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TwoLineButton("Close this graph", "यह ग्राफ़ बंद करें", Modifier.weight(1f), tag = "teacher_close") {
                            teacherMenu = false; vm.go(Screen.HOME)
                        }
                        TwoLineButton("Cancel", "रद्द करें", Modifier.weight(1f), tag = "teacher_cancel") { teacherMenu = false }
                    }
                }
            })
    }
}

/** Where the voice assistant is: waiting, listening, or waiting for the AI's choice. */
private sealed interface VoiceState {
    data object Idle : VoiceState
    data object Listening : VoiceState
    data class Thinking(val heard: String) : VoiceState
}

private fun commandName(c: Command): String = when (c) {
    is Command.Ask -> c.intent.name
    Command.GuideMe -> "GUIDE_ME"
    is Command.Explain -> "EXPLAIN"
}

/** What the voice assistant says and shows. Hindi to be checked by a native speaker, like the rest of Phrases. */
private object AssistantPhrases {
    val askButton = Said("सवाल पूछिए", "Ask a question")
    val listeningButton = Said("सुन रहा हूँ… रोकिए", "Listening… tap to stop")
    val thinkingButton = Said("सोच रहा हूँ…", "Thinking...")
    val notHeard = Said("कुछ सुनाई नहीं दिया। फिर से पूछिए।", "I did not hear anything. Please ask again.")
    val notUnderstood = Said(
        "मैं समझ नहीं पाया। पूछिए: सबसे ऊँचा बिंदु कहाँ है, या ग्राफ़ का वर्णन कीजिए।",
        "I did not understand. Try: where is the highest point, or describe the graph.")
    val micRefused = Said("माइक्रोफ़ोन की अनुमति नहीं है। बटन से पूछिए।", "The microphone is not allowed. Please use the buttons.")
    val noRecogniser = Said("इस फ़ोन पर बोलकर पूछने की सुविधा नहीं है। बटन से पूछिए।", "This phone cannot recognise speech. Please use the buttons.")
}

/** "Learn to trace": the lesson spoken when the practice line opens. Hindi to be checked by a native speaker. */
private object LearnPhrases {
    val lesson = Said(
        "एक उँगली धीरे-धीरे चलाइए। रेखा पर फ़ोन काँपेगा, और रेखा ऊपर जाने पर आवाज़ ऊँची होगी। रेखा छूटी तो मैं बताऊँगा किधर।",
        "Slide one finger slowly. On the line the phone buzzes, and the sound rises as the line rises. Lose it, and I'll say which way.")
}

private object MorePhrases {
    val opened = Said("और प्रश्न खुल गए। बंद करने के लिए पीछे जाइए।", "More questions are open. Go back to close them.")
}

/** One quiz task on a graph: a place to find, where it really is. */
private data class QuizTask(val en: String, val hi: String, val at: Pt, val count: Int? = null)
