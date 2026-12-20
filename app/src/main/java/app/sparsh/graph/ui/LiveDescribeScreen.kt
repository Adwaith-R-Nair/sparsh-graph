package app.sparsh.graph.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.os.Vibrator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.rememberCoroutineScope
import app.sparsh.graph.core.aim.LiveNarrator
import app.sparsh.graph.core.ai.Lens
import app.sparsh.graph.core.aim.Finder
import app.sparsh.graph.core.aim.TrackLock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import app.sparsh.graph.trace.HapticWords
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Describe around me: point the phone and hear what is in front. The camera keeps looking; whenever the view has
 * changed and the phone is held steady, the AI says what is there in a sentence or two, reading short important text
 * (medicine names, prices, expiry dates). Nothing is said twice ([LiveNarrator]). "Ask about this" takes a spoken
 * question about what is in view. Without the internet the phone still says what it can by itself: image labels
 * and the text it reads, on the phone.
 */
@Composable
fun LiveDescribeScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val speech = AppGraph.speech
    val scope = rememberCoroutineScope()
    val hindi = rememberHindi()
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var told by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // Which description is current: moving the camera to a new view makes the one being spoken (or still on its
    // way) out of date, and it is dropped at once instead of describing what is no longer in front.
    val gen = remember { object { var n = 0; var describing = false } }
    // Finding a thing ("charger"): null when not finding.
    var finding by remember { mutableStateOf<String?>(null) }
    // Choosing what to find: quick choices to tap, or say it.
    var choosing by remember { mutableStateOf(false) }
    val vib = remember { context.getSystemService(Vibrator::class.java) }
    // While finding: the phone's object tracker (many frames a second, offline) follows the box the AI picked out.
    val tracking = remember { AtomicBoolean(false) }
    val lock = remember { TrackLock() }
    val detector = remember { ObjectDetection.getClient(ObjectDetectorOptions.Builder().setDetectorMode(ObjectDetectorOptions.STREAM_MODE).enableMultipleObjects().build()) }
    val guide = remember { object { var wasFound = false; var lastCue: Finder.Cue? = null; var lastSaid = 0L; var lastPulse = 0L; var misses = 0; var tracked = 0L } }
    val analysisExec = remember { Executors.newSingleThreadExecutor() }
    // Groq's free tier allows about 7,000 image tokens a minute, so live description waits longer there.
    val narrator = remember { LiveNarrator(minGapMs = if (app.sparsh.graph.ai.CloudBrain.OPENROUTER) 2500 else 6000) }
    val said = remember { ArrayList<String>() }
    // A frame wanted as a picture (for a description or a question), taken by the analyser on its next frame.
    val grab = remember { AtomicBoolean(false) }
    val grabbed = remember { object { @Volatile var then: ((Bitmap) -> Unit)? = null } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) speech.speak("कैमरे की अनुमति नहीं मिली।", "The camera is not allowed.")
    }
    LaunchedEffect(Unit) {
        // Open the connection to the AI now, so the first description does not pay for the handshake.
        launch { AppGraph.brain.warm() }
        if (!granted) ask.launch(Manifest.permission.CAMERA)
        speech.speak("फ़ोन सामने कीजिए और स्थिर रखिए। जो दिखेगा, मैं बताऊँगा।", "Point the phone ahead and hold it steady. I'll tell you what's in front.")
    }

    fun picture(then: (Bitmap) -> Unit) { grabbed.then = then; grab.set(true) }

    // Describe what is in view: the AI when it can answer, else what the phone reads and recognises itself.
    // The reply is streamed and each sentence is spoken as soon as it is whole, so the first words come quickly.
    fun describe(bmp: Bitmap, sig: IntArray?) {
        busy = true
        val mine = ++gen.n
        gen.describing = true
        sig?.let { narrator.asking(it) }
        scope.launch {
            val now = SystemClock.elapsedRealtime()
            var first = true; var quiet = false
            val parts = ArrayList<String>()
            fun sentence(t: String) {
                if (quiet || paused || mine != gen.n || finding != null) return
                if (first) {
                    first = false
                    // "SAME", or nearly what was said last time: say nothing for this view.
                    if (t.startsWith("SAME", true) || said.lastOrNull()?.let { LiveNarrator.similar(it.substringBefore(". "), t) } == true) { quiet = true; return }
                    vm.log("timing", "live describe: first words", "${SystemClock.elapsedRealtime() - now} ms")
                    speech.speak(t, t, interrupt = true)
                } else speech.speak(t, t, interrupt = false)
                parts += t; told = parts.joinToString(" ")
            }
            var who = "on-device"
            val got = if (app.sparsh.graph.ai.Brains.any) withTimeoutOrNull(10_000) {
                app.sparsh.graph.ai.Brains.visionFast(LiveNarrator.prompt(hindi, java.time.LocalDate.now().toString(), said), "What is in front of the camera now?", bmp,
                    { toJpegBase64(bmp, 512, 60) }) { t -> scope.launch { sentence(t) } }
            } else null
            if (got != null) who = got.who
            else {
                val words = withContext(Dispatchers.Default) { runCatching { readTextOnPhone(bmp) }.getOrDefault("") }
                val labels = app.sparsh.graph.ai.OnDeviceAI.labels(bmp, 0.7f).map { it.first }
                var t = LiveNarrator.offline(labels, words, hindi)
                if (said.isEmpty() && !app.sparsh.graph.ai.Brains.online())
                    t = (if (hindi) "इंटरनेट नहीं है, इसलिए कम बता पाऊँगा। " else "No internet, so I can say less. ") + t
                sentence(t)
            }
            if (mine != gen.n) return@launch   // the camera moved on; a newer view is being handled
            if (parts.isNotEmpty()) { said += parts.joinToString(" "); vm.log("agent:$who", "live describe", said.last()) }
            vm.log("timing", "live describe: done", "${SystemClock.elapsedRealtime() - now} ms")
            sig?.let { narrator.done(it, SystemClock.elapsedRealtime()) }
            busy = false
        }
    }

    fun answer(q: String) {
        busy = true
        picture { bmp ->
            scope.launch {
                val t0 = SystemClock.elapsedRealtime()
                app.sparsh.graph.ai.Earcons.thinking(scope)
                var first = true
                val parts = ArrayList<String>()
                val got = withTimeoutOrNull(15_000) {
                    app.sparsh.graph.ai.Brains.visionFast(LiveNarrator.askPrompt(hindi, java.time.LocalDate.now().toString()), q, bmp, { toJpegBase64(bmp, 768, 70) }) { t ->
                        scope.launch {
                            if (first) { first = false; app.sparsh.graph.ai.Earcons.stopThinking(); vm.log("timing", "live answer: first words", "${SystemClock.elapsedRealtime() - t0} ms") }
                            speech.speak(t, t, interrupt = parts.isEmpty()); parts += t; told = parts.joinToString(" ")
                        }
                    }
                }
                app.sparsh.graph.ai.Earcons.stopThinking()
                if (got == null) { app.sparsh.graph.ai.Earcons.error(); app.sparsh.graph.ai.Brains.whyNoAnswer().let { (h, e) -> speech.speak(h, e) } }
                else vm.log("agent:${got.who}", "live answer", got.text)
                busy = false
            }
        }
    }

    suspend fun nextPicture(): Bitmap = suspendCancellableCoroutine { cont -> picture { if (cont.isActive) cont.resume(it) } }

    var findAsker: app.sparsh.graph.ai.VoiceAsker? = null
    // Say where the thing is: one short word when the direction changes, a pulse that quickens as the aim centres.
    fun guideTo(spot: Finder.Spot, name: String) {
        val now = SystemClock.elapsedRealtime()
        val cue = Finder.cue(spot, guide.wasFound)
        val lost = cue == Finder.Cue.NOT_YET && guide.lastCue != null && guide.lastCue != Finder.Cue.NOT_YET
        guide.wasFound = spot.found
        val changed = cue != guide.lastCue
        if ((changed && now - guide.lastSaid > 700) || now - guide.lastSaid > 6000) {
            val (h, e) = if (lost) ("खो गया। धीरे वापस घुमाइए।" to "Lost it. Turn back slowly.") else Finder.words(cue, name, spot)
            speech.speak(h, e, interrupt = true); told = if (hindi) h else e; guide.lastSaid = now
            guide.lastCue = if (cue == Finder.Cue.FOUND) Finder.cue(spot, true) else cue
        }
        val near = Finder.nearness(spot)
        if (near > 0 && now - guide.lastPulse > HapticWords.nearEveryMs(near)) { guide.lastPulse = now; HapticWords.near(vib, near) }
    }

    // Find a thing: the AI looks (about a second each) and locks the tracker onto the thing; between looks the
    // tracker gives instant directions. When the tracker holds the thing, the AI only re-checks now and then.
    fun startFinding(thing: String) {
        choosing = false
        val name = thing.trim().replace(Regex("(?i)^(my|the|a|an) "), "")
        finding = name; gen.n++; gen.describing = false; busy = false
        guide.wasFound = false; guide.lastCue = null; guide.lastSaid = SystemClock.elapsedRealtime(); guide.misses = 0
        lock.aiMissed(); tracking.set(true)
        speech.speak("$name ढूँढ रहा हूँ। धीरे-धीरे फ़ोन घुमाइए।", "Looking for the $name. Turn the phone slowly.")
        vm.log("live", "finding", name)
        scope.launch {
            launch { AppGraph.brain.warm() }
            delay(900)
            while (finding == name) {
                val bmp = nextPicture()
                val t0 = SystemClock.elapsedRealtime()
                val reply = withTimeoutOrNull(6_000) { app.sparsh.graph.ai.Brains.lookFast(Finder.prompt(name), bmp) { toJpegBase64(bmp, 384, 55) } }
                if (finding != name) break
                if (reply == null) {
                    app.sparsh.graph.ai.Brains.whyNoAnswer().let { (h, e) -> speech.speak(h, e) }
                    finding = null; tracking.set(false); break
                }
                val spot = Finder.parse(reply) ?: continue
                val now = SystemClock.elapsedRealtime()
                val locked = if (spot.found) lock.aiSaw(spot.x, spot.y, now) else { if (++guide.misses >= 2) lock.aiMissed(); false }
                if (spot.found) guide.misses = 0
                vm.log("timing", "find: AI look", "${now - t0} ms, ${if (spot.found) "x ${spot.x}" else "not seen"}${if (locked) ", tracker locked" else ""}")
                // Without a lock the AI's answer guides; with one, the tracker is already guiding frame by frame.
                if (!lock.isLocked && (spot.found || guide.misses >= 2 || !guide.wasFound)) guideTo(spot, name)
                if (lock.isLocked) delay(2000)
            }
            tracking.set(false)
        }
    }
    fun onBoxes(boxes: List<TrackLock.Box>) {
        val name = finding ?: return
        lock.frame(boxes, SystemClock.elapsedRealtime())?.let { guideTo(it, name) }
    }
    fun stopFinding() { finding = null; paused = false; tracking.set(false); lock.aiMissed(); speech.stop(); speech.speak("ढूँढना बंद।", "Stopped looking."); narrator.reset() }

    // Whatever the user says, the AI works out what they want: find a thing, ask about what is in view, describe,
    // or stop; without the internet, simple word rules stand in. [fromFind]: they pressed "Find something".
    fun understand(heard: String, fromFind: Boolean) {
        vm.log("voice", "live heard", heard)
        scope.launch {
            val t0 = SystemClock.elapsedRealtime()
            val want = withTimeoutOrNull(4_000) { app.sparsh.graph.ai.Brains.textFast(Finder.INTENT_PROMPT, heard) }?.let { Finder.want(it) }
                ?: run {
                    val thing = Finder.thing(heard)
                    val findWords = Regex("(?i)find|where|search|look for|locate|ढूँढ|ढूंढ|कहाँ|कहां|dhund|kahan").containsMatchIn(heard)
                    if (fromFind || findWords) Finder.Want("find", thing) else Finder.Want("ask", null)
                }
            vm.log("timing", "live: understood", "${SystemClock.elapsedRealtime() - t0} ms, ${want.action} ${want.thing ?: ""}")
            when (want.action) {
                "find" -> if (want.thing != null) startFinding(want.thing) else {
                    speech.speak("क्या ढूँढूँ? जैसे, चार्जर।", "What should I find? For example, your charger."); delay(2300); findAsker?.ask()
                }
                "stop" -> if (finding != null) stopFinding() else { paused = true; speech.stop(); speech.speak("रोका।", "Paused.") }
                "describe" -> { paused = false; narrator.reset(); gen.n++; busy = false; speech.speak("देख रहा हूँ।", "Looking.") }
                else -> answer(heard)
            }
        }
    }

    val asker = app.sparsh.graph.ai.rememberVoiceAsker({ hindi }, { q -> understand(q, fromFind = false) }) {
        busy = false; speech.speak("कुछ सुनाई नहीं दिया।", "I didn't hear a question.")
    }
    val findAskerReal = app.sparsh.graph.ai.rememberVoiceAsker({ hindi }, { thing -> understand(thing, fromFind = true) }) {
        speech.speak("कुछ सुनाई नहीं दिया।", "I didn't hear what to find.")
    }
    findAsker = findAskerReal
    LaunchedEffect(Unit) { AppGraph.debugHeard.collect { t -> understand(t, fromFind = false) } }
    // Opened from "Find something" on the home screen: ask what to find straight away.
    LaunchedEffect(Unit) {
        if (vm.liveFind && granted) {
            vm.liveFind = false; paused = true; choosing = true; delay(2600)
            // A blind user is asked aloud and heard; someone who can see also has the choices on screen.
            if (vm.tapToHear.value) { speech.speak("क्या ढूँढूँ? बोलिए।", "What should I find? Say it now."); delay(1500); findAskerReal.ask() }
            else speech.speak("क्या ढूँढूँ? नीचे चुनिए या बोलिए।", "What should I find? Choose below, or say it.")
        }
    }

    fun onSig(sig: IntArray) {
        if (finding != null) return
        // The camera turned away from what is being described: stop talking about it now.
        if (gen.describing && (busy || speech.speaking.value) && narrator.movedAway(sig)) {
            gen.n++; gen.describing = false; busy = false
            speech.stop(); told = ""
            vm.log("live", "camera moved: stopped the old description")
        }
        if (!speech.speaking.value && !busy) gen.describing = false
        if (paused || busy || asker.listening) return
        if (narrator.onFrame(sig, SystemClock.elapsedRealtime(), busy = speech.speaking.value)) { busy = true; picture { describe(it, sig) } }
    }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "live_back") { speech.stop(); vm.go(Screen.HOME) }
            Text(if (finding != null || choosing) L("Find something", "कुछ ढूँढिए") else L("Describe around me", "आसपास बताइए"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Chalk)
        }
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).border(1.dp, LineQuiet, RoundedCornerShape(16.dp)).testTag("live_preview")
            .clearAndSetSemantics { contentDescription = "Camera. What is in front is spoken." }) {
            if (granted) AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                PreviewView(ctx).also { pv ->
                    val providerF = ProcessCameraProvider.getInstance(ctx)
                    providerF.addListener({
                        val provider = providerF.get()
                        val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                        var lastRun = 0L
                        analysis.setAnalyzer(analysisExec) { img ->
                            if (grab.getAndSet(false)) {
                                val rot = img.imageInfo.rotationDegrees
                                val bmp = runCatching { img.toBitmap().let { b -> if (rot == 0) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(rot.toFloat()) }, true) } }.getOrNull()
                                img.close()
                                val then = grabbed.then
                                ContextCompat.getMainExecutor(ctx).execute { if (bmp != null && then != null) then(bmp) else busy = false }
                                return@setAnalyzer
                            }
                            if (tracking.get()) { track(img, detector) { b -> ContextCompat.getMainExecutor(ctx).execute { onBoxes(b) } }; return@setAnalyzer }
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastRun < 250) { img.close(); return@setAnalyzer }
                            lastRun = now
                            val sig = runCatching { signature(img) }.getOrNull()
                            img.close()
                            if (sig != null) ContextCompat.getMainExecutor(ctx).execute { onSig(sig) }
                        }
                        runCatching {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                        }.onFailure { speech.speak("कैमरा नहीं खुला।", "The camera could not start.") }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            })
            Text(when {
                    asker.listening -> if (hindi) "सुन रहा हूँ… अपना सवाल बोलिए" else "Listening… ask your question"
                    findAskerReal.listening -> if (hindi) "सुन रहा हूँ… बोलिए क्या ढूँढूँ" else "Listening… say what to find"
                    finding != null && told.isBlank() -> if (hindi) "$finding ढूँढ रहा हूँ…" else "Looking for the $finding…"
                    else -> told.ifBlank { if (hindi) "देख रहा हूँ…" else "Looking…" }
                }, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = OnBright,
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(12.dp)).background(Chalk)
                    .padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(rememberScrollState()))
        }
        if (choosing && finding == null) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(2.dp, Sun, RoundedCornerShape(16.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (findAskerReal.listening) L("Listening… say what to find", "सुन रहा हूँ… बोलिए क्या ढूँढूँ") else L("What should I find?", "क्या ढूँढूँ?"),
                    fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Chalk)
                val things = if (hindi) listOf("चार्जर", "चाबी", "चश्मा", "फ़ोन", "बोतल", "किताब") else listOf("Charger", "Keys", "Glasses", "Phone", "Bottle", "Book")
                things.chunked(3).forEachIndexed { r, row ->
                    Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEachIndexed { j, t -> TwoLineButton(t, "", Modifier.weight(1f).fillMaxHeight(), tag = "find_choice_${r * 3 + j}") { startFinding(t) } }
                    }
                }
                Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TwoLineButton("Say it", "बोलिए", Modifier.weight(1f).fillMaxHeight(), strong = true, enabled = !findAskerReal.listening, tag = "find_say", glyph = GlyphKind.MIC) { speech.stop(); findAskerReal.ask() }
                    TwoLineButton("Cancel", "रद्द करें", Modifier.weight(1f).fillMaxHeight(), tag = "find_cancel") { choosing = false; paused = false; narrator.reset(); speech.stop() }
                }
            }
        }
        if (!choosing) Row(Modifier.fillMaxWidth().height(88.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TwoLineButton("Ask about this", "इसके बारे में पूछिए", Modifier.weight(1.2f).fillMaxHeight(), strong = true, enabled = granted && !asker.listening && finding == null, tag = "live_ask", glyph = GlyphKind.MIC) {
                speech.stop(); asker.ask()
            }
            TwoLineButton(if (finding != null) "Stop finding" else "Find something", if (finding != null) "ढूँढना बंद" else "कुछ ढूँढिए", Modifier.weight(1.2f).fillMaxHeight(),
                enabled = granted && !findAskerReal.listening, armed = finding != null, tag = "live_find", glyph = GlyphKind.FIND) {
                if (finding != null) stopFinding()
                else if (vm.tapToHear.value) scope.launch { choosing = true; speech.speak("क्या ढूँढूँ? बोलिए।", "What should I find? Say it now."); delay(1500); findAskerReal.ask() }
                else { choosing = true; paused = true; speech.speak("क्या ढूँढूँ? नीचे चुनिए या बोलिए।", "What should I find? Choose below, or say it.") }
            }
            if (finding == null) TwoLineButton(if (paused) "Resume" else "Pause", if (paused) "फिर शुरू" else "रोकिए", Modifier.weight(0.9f).fillMaxHeight(), tag = "live_pause", glyph = if (paused) GlyphKind.PLAY else GlyphKind.STOP) {
                paused = !paused; speech.stop()
                if (paused) speech.speak("रोका।", "Paused.") else { narrator.reset(); speech.speak("फिर से देख रहा हूँ।", "Looking again.") }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { detector.close(); speech.stop(); runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }; analysisExec.shutdown() } }
}

/** A 16 x 12 grey copy of the frame, for telling whether the view has changed or the phone is moving. */
private fun signature(img: ImageProxy): IntArray {
    val plane = img.planes[0]; val buf = plane.buffer; val rs = plane.rowStride
    val w = 16; val h = 12
    return IntArray(w * h) { i ->
        val x = i % w; val y = i / w
        var s = 0
        for (dy in 0 until 2) for (dx in 0 until 2) {
            val sx = (x * 2 + dx) * img.width / (w * 2); val sy = (y * 2 + dy) * img.height / (h * 2)
            s += buf.get(sy * rs + sx).toInt() and 0xFF
        }
        s / 4
    }
}

/** The tracker's boxes for one frame, 0-1 in the upright picture; closes the frame when done. */
@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
private fun track(img: ImageProxy, detector: ObjectDetector, done: (List<TrackLock.Box>) -> Unit) {
    val media = img.image ?: run { img.close(); return }
    val rot = img.imageInfo.rotationDegrees
    val w = (if (rot == 90 || rot == 270) img.height else img.width).toFloat()
    val h = (if (rot == 90 || rot == 270) img.width else img.height).toFloat()
    detector.process(InputImage.fromMediaImage(media, rot))
        .addOnSuccessListener { objs ->
            done(objs.mapNotNull { o ->
                val id = o.trackingId ?: return@mapNotNull null
                val b = o.boundingBox
                TrackLock.Box(id, b.left / w, b.top / h, b.right / w, b.bottom / h)
            })
        }
        .addOnCompleteListener { img.close() }
}
