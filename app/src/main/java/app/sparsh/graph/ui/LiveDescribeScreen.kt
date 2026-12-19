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
    val analysisExec = remember { Executors.newSingleThreadExecutor() }
    val narrator = remember { LiveNarrator() }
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
        scope.launch {
            val now = SystemClock.elapsedRealtime()
            var first = true; var quiet = false
            val parts = ArrayList<String>()
            fun sentence(t: String) {
                if (quiet || paused) return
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
            if (parts.isNotEmpty()) { said += parts.joinToString(" "); vm.log("agent:$who", "live describe", said.last()) }
            vm.log("timing", "live describe: done", "${SystemClock.elapsedRealtime() - now} ms")
            sig?.let { narrator.done(it, SystemClock.elapsedRealtime()) }
            busy = false
        }
    }

    val asker = app.sparsh.graph.ai.rememberVoiceAsker({ hindi }, { q ->
        vm.log("voice", "live question", q)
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
    }) { busy = false; speech.speak("कुछ सुनाई नहीं दिया।", "I didn't hear a question.") }

    fun onSig(sig: IntArray) {
        if (paused || busy || asker.listening) return
        if (narrator.onFrame(sig, SystemClock.elapsedRealtime(), busy = speech.speaking.value)) { busy = true; picture { describe(it, sig) } }
    }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "live_back") { speech.stop(); vm.go(Screen.HOME) }
            Text(L("Describe around me", "आसपास बताइए"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Chalk)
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
            Text(told.ifBlank { if (hindi) "देख रहा हूँ…" else "Looking…" }, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = OnBright,
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(12.dp)).background(Chalk)
                    .padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(rememberScrollState()))
        }
        Row(Modifier.fillMaxWidth().height(88.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TwoLineButton("Ask about this", "इसके बारे में पूछिए", Modifier.weight(1.3f).fillMaxHeight(), strong = true, enabled = granted && !asker.listening, tag = "live_ask", glyph = GlyphKind.MIC) {
                speech.stop(); asker.ask()
            }
            TwoLineButton(if (paused) "Resume" else "Pause", if (paused) "फिर शुरू" else "रोकिए", Modifier.weight(1f).fillMaxHeight(), tag = "live_pause", glyph = if (paused) GlyphKind.PLAY else GlyphKind.STOP) {
                paused = !paused; speech.stop()
                if (paused) speech.speak("रोका।", "Paused.") else { narrator.reset(); speech.speak("फिर से देख रहा हूँ।", "Looking again.") }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { speech.stop(); runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }; analysisExec.shutdown() } }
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

