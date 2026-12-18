package app.sparsh.graph.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import app.sparsh.graph.core.qa.Describe
import app.sparsh.graph.core.qa.Intent
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.qa.Resolvers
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
    var disposed = false
    var sweep: Job? = null
    var curves: List<PathEl> = emptyList()
    var plotWmm = 0f
    var plotHmm = 0f
    val guide = GuideEngine()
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
        fontSize = 12.sp, color = Color.White,
        modifier = Modifier.background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
            .clearAndSetSemantics { })
}

@Composable
fun TraceScreen(vm: SessionViewModel) {
    val scene by vm.scene.collectAsStateWithLifecycle()
    val s: Scene = scene ?: run { LaunchedEffect(Unit) { vm.go(Screen.HOME) }; return }
    val photo by vm.photo.collectAsStateWithLifecycle()
    val reason by vm.gateReason.collectAsStateWithLifecycle()
    val spoken by vm.spoken.collectAsStateWithLifecycle()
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
            armGuide(findStart = false)
        }
    }

    // Spoken once when tracing begins: the hint, and the refusal sentence for an unconfirmed photo.
    LaunchedEffect(Unit) {
        if (vm.hintGiven) return@LaunchedEffect
        vm.hintGiven = true
        val refuse = photo != null && s.state != SceneState.VERIFIED
        val hi = Phrases.traceHint.hi + if (refuse) " " + Phrases.refusal.hi else ""
        val en = Phrases.traceHint.en + if (refuse) " " + Phrases.refusal.en else ""
        vm.say(Answer(hi, en), "opening hint")
    }

    // The tone runs only while the screen is started. Speech ducks it instead of fighting it.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> tone.start()
                Lifecycle.Event.ON_STOP -> { live.sweep?.cancel(); tone.stop(); haptic.stop() }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            live.disposed = true
            live.drawing = false
            live.sweep?.cancel()
            live.guide.stop()
            tone.stop(); haptic.stop(); speech.stop()
            engine.detach()
        }
    }
    LaunchedEffect(Unit) {
        speech.speaking.collect { tone.duck = if (it) AppGraph.cfg.duckWhileSpeaking else 1f }
    }
    // The finger dot is pushed straight to the view, about 30 times a second, without recomposing the screen.
    LaunchedEffect(traceView) {
        val v = traceView ?: return@LaunchedEffect
        engine.presenter.collect { v.setPresenter(it) }
    }
    LaunchedEffect(arrowAt) { if (arrow != null) { delay(1500); arrow = null } }

    SideEffect {
        live.out = GuideOut { cue, dir ->
            when (cue) {
                GuideCue.ON_LINE -> tone.blip(true)
                else -> if (!speech.speaking.value) {      // never talk over an answer; a skipped word is not queued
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
                armGuide(findStart = false)
                vm.say(Answer(r.feedbackHi, r.feedbackEn), "draw-back score ${r.score}")
            } else {
                vm.say(Answer(r.feedbackHi, r.feedbackEn), "draw-back was too short")
                engine.beginStroke()
            }
        }
    }

    fun ask(intent: Intent) {
        vm.log("user", "pressed: ${Phrases.label(intent).en}")
        when (intent) {
            Intent.STOP -> { speech.stop(); live.sweep?.cancel(); live.sweep = null }
            Intent.PLAY_SWEEP -> {
                live.sweep?.cancel()
                vm.say(Resolvers.answer(intent, s, null), "play sound")
                var job: Job? = null
                job = scope.launch {
                    // Wait for the spoken "listen" to finish, so the sound is not played ducked under it.
                    withTimeoutOrNull(6000) { speech.speaking.first { !it } }
                    delay(200)
                    // Clear the reference only if it is still this sweep: a newer one may have replaced it.
                    try { SweepPlayer(engine).play() } finally { if (live.sweep === job) live.sweep = null }
                }
                live.sweep = job
            }
            Intent.DRAW_BACK -> {
                live.sweep?.cancel(); live.sweep = null     // the answer must not play while drawing from memory
                live.guide.stop()
                stroke = null; result = null
                drawMode = true
                live.drawing = true
                engine.beginStroke()
                vm.say(Resolvers.answer(intent, s, null), "draw-back started")
            }
            else -> vm.say(Resolvers.answer(intent, s, engine.lastFingerXN, engine.lastFingerYN), Phrases.label(intent).en)
        }
    }

    fun leaveDraw() {
        if (live.drawing) { engine.endStroke(); live.drawing = false }
        drawMode = false
        armGuide(findStart = false)
    }

    BackHandler {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBack < 2000) vm.go(Screen.HOME)
        else { lastBack = now; speech.speak(Phrases.backAgain.hi, Phrases.backAgain.en) }
    }

    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TraceView(ctx).also { traceView = it }.apply {
                        onSized = { w, h -> viewSize = IntSize(w, h) }
                        // A fun interface, not a lambda with boxed arguments: nothing is allocated per event.
                        fingerListener = TraceView.FingerListener { x, y, t, active ->
                            if (active && live.sweep != null) { live.sweep?.cancel(); live.sweep = null }
                            engine.onFinger(x, y, t, active)
                            if (live.drawing) {
                                if (!active) live.onStrokeEnd()
                            } else if (Flags.GUIDED_TRACE) {
                                val xn = engine.lastFingerXN
                                val yn = engine.lastFingerYN
                                live.guide.onFinger(
                                    xn * live.plotWmm, yn * live.plotHmm,
                                    yAtCurves(live.curves, xn) * live.plotHmm,
                                    engine.lastBand, t, active, live.out)
                            }
                        }
                    }
                },
                update = { v ->
                    v.setScene(s)
                    v.showCurve = !drawMode
                    v.setStroke(stroke)
                })

            Column(Modifier.align(Alignment.TopStart).padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val chip = if (s.state == SceneState.VERIFIED) "Numbers confirmed by a teacher"
                           else "Shape only. Numbers not spoken: ${reason.en}"
                Text(
                    chip, fontSize = 12.sp, color = if (s.state == SceneState.VERIFIED) Sky else Sun,
                    modifier = Modifier.background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite })
                speechProblem?.let {
                    Text(it, fontSize = 12.sp, color = Warn,
                        modifier = Modifier.background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                }
                if (Flags.PRESENTER_CHIPS) PresenterChip()
                if (drawMode) Text("Drawing: one stroke, left to right", fontSize = 12.sp, color = Warn,
                    modifier = Modifier.background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                result?.takeIf { it.complete }?.let {
                    Text("Draw-back score: ${it.score} of 100", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Sun,
                        modifier = Modifier.background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            arrow?.let {
                Text(it, fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Sun, modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp))
            }
            if (Flags.SAY_AND_SHOW) spoken?.let { sp ->
                Text(
                    if (speech.hindiOffline) "${sp.hi}\n${sp.en}" else sp.en,
                    fontSize = 13.sp, color = Color.White, maxLines = 4,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                        .clearAndSetSemantics { })   // for sighted helpers; the app already speaks this sentence
            }
        }

        Column(
            Modifier.width(264.dp).fillMaxHeight().background(Ink).padding(4.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            @Composable
            fun pair(a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) { a(Modifier.weight(1f)); b(Modifier.weight(1f)) }
            }
            @Composable
            fun q(intent: Intent, m: Modifier, strong: Boolean = false) {
                val l = Phrases.label(intent)
                TwoLineButton(l.en, l.hi, m, strong = strong) { ask(intent) }
            }
            pair({ q(Intent.PLAY_SWEEP, it, strong = true) }, { q(Intent.DESCRIBE, it) })
            pair({ q(Intent.WHERE_PEAK, it) }, { q(Intent.WHERE_TROUGH, it) })
            pair({ q(Intent.WHERE_CROSS_X, it) }, { q(Intent.HOW_MANY_PEAKS, it) })
            pair({ q(Intent.SLOPE_HERE, it) }, { q(Intent.VALUE_HERE, it) })
            pair({ q(Intent.WHERE_AM_I, it) }, { q(Intent.GUIDE_PEAK, it) })
            pair(
                { m ->
                    TwoLineButton("Guide me", "रास्ता बताओ", m, enabled = Flags.GUIDED_TRACE && !drawMode) {
                        vm.log("user", "pressed: Guide me")
                        val d = Describe.say(s)
                        vm.say(
                            Answer("${d.hi} उँगली को रेखा की शुरुआत तक ले चलिए।", "${d.en} Move your finger to the start of the line."),
                            "overview before guiding")
                        armGuide(findStart = true)
                    }
                },
                { m ->
                    if (drawMode) TwoLineButton("Stop drawing", "", m) { leaveDraw() }
                    else q(Intent.DRAW_BACK, m)
                })
            pair({ q(Intent.STOP, it) }, { m -> TwoLineButton("Close", "बंद करें", m) { vm.go(Screen.HOME) } })
            if (photo != null) {
                pair(
                    { m -> TwoLineButton("Teacher: numbers", "", m) { vm.go(Screen.NUMBERS) } },
                    { m -> TwoLineButton("Teacher: fix axes", "", m) { vm.go(Screen.FIX_AXES) } })
            }
        }
    }
}
