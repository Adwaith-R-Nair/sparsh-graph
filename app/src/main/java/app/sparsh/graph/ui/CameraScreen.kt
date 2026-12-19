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
import app.sparsh.graph.core.aim.AimRules
import app.sparsh.graph.trace.HapticWords
import java.util.concurrent.Executors

/**
 * The live camera for someone who cannot see the preview. Every frame is looked at on the phone (no network): where
 * the ink is, whether it is cut off, too small, dark or blurred. One spoken word says what to do, a pulse quickens as
 * the aim gets better, and when the picture has been good for about a second the photo is taken by itself. The
 * photo then opens as a graph to trace or a diagram to explore.
 */
@Composable
fun CameraScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val speech = AppGraph.speech
    val vib = remember { context.getSystemService(Vibrator::class.java) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var cue by remember { mutableStateOf(AimRules.Cue.NOTHING) }
    var taking by remember { mutableStateOf(false) }
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val analysisExec = remember { Executors.newSingleThreadExecutor() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) speech.speak("कैमरे की अनुमति नहीं मिली।", "The camera is not allowed. Use the phone's camera app instead.")
    }
    LaunchedEffect(Unit) {
        if (!granted) ask.launch(Manifest.permission.CAMERA)
        speech.speak("फ़ोन को बोर्ड या काग़ज़ की ओर कीजिए। मैं बताऊँगा कि कैसे घुमाना है, और फ़ोटो अपने आप लूँगा।",
            "Point the phone at the board or the paper. I will tell you how to move it, and take the photo by myself.")
    }

    fun take() {
        if (taking) return
        taking = true
        HapticWords.arrived(vib)
        speech.speak("फ़ोटो ली गई। पढ़ रहा हूँ।", "Photo taken. Reading it.")
        capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val rot = image.imageInfo.rotationDegrees
                val bmp = image.toBitmap().let { b -> if (rot == 0) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(rot.toFloat()) }, true) }
                image.close()
                vm.log("camera", "live camera took a photo", "${bmp.width} x ${bmp.height}")
                if (vm.cameraFor == "read") { vm.lensPhoto.value = bmp; vm.go(Screen.LENS) }
                else { vm.go(Screen.HOME); vm.loadBitmap(bmp) }
            }
            override fun onError(e: ImageCaptureException) { taking = false; speech.speak("फ़ोटो नहीं ली जा सकी।", "The photo could not be taken. Try again.") }
        })
    }

    // Aiming: what to say and when. A word is spoken when the cue changes, or repeated every 3 s; the photo is
    // taken after the frame has been READY for about a second.
    val state = remember { object { var last = AimRules.Cue.NOTHING; var lastSpoken = 0L; var readySince = 0L; var lastPulse = 0L } }
    fun onLook(l: AimRules.Look) {
        if (taking) return
        val now = SystemClock.elapsedRealtime()
        cue = l.cue
        if (l.cue != state.last || now - state.lastSpoken > 3000) {
            if (!speech.speaking.value || l.cue != state.last) {
                val (hi, en) = AimRules.words(l.cue)
                speech.speak(hi, en); state.lastSpoken = now
            }
            state.last = l.cue
        }
        val band = when (l.cue) { AimRules.Cue.READY -> 4; AimRules.Cue.HOLD_STILL -> 3; AimRules.Cue.CLOSER, AimRules.Cue.FURTHER -> 2; AimRules.Cue.NOTHING, AimRules.Cue.TOO_DARK -> 0; else -> 1 }
        if (band > 0 && now - state.lastPulse >= HapticWords.nearEveryMs(band) * 2) { state.lastPulse = now; HapticWords.near(vib, band) }
        if (l.cue == AimRules.Cue.READY) { if (state.readySince == 0L) state.readySince = now; if (now - state.readySince > 1100) take() }
        else state.readySince = 0L
    }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "camera_back") { speech.stop(); vm.go(if (vm.cameraFor == "read") Screen.LENS else Screen.HOME) }
            Text(L("Live camera", "लाइव कैमरा"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Chalk)
        }
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).border(1.dp, LineQuiet, RoundedCornerShape(16.dp)).testTag("camera_preview")
            .semantics { contentDescription = "Camera. Listen for how to move the phone." }) {
            if (granted) AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                PreviewView(ctx).also { pv ->
                    val providerF = ProcessCameraProvider.getInstance(ctx)
                    providerF.addListener({
                        val provider = providerF.get()
                        val preview = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                        var lastRun = 0L
                        analysis.setAnalyzer(analysisExec) { img ->
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastRun < 250) { img.close(); return@setAnalyzer }
                            lastRun = now
                            val l = runCatching { lookAt(img) }.getOrNull()
                            img.close()
                            if (l != null) ContextCompat.getMainExecutor(ctx).execute { onLook(l) }
                        }
                        runCatching {
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, capture)
                        }.onFailure { speech.speak("कैमरा नहीं खुला।", "The camera could not start.") }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            })
            Text(AimRules.words(cue).let { if (rememberHindi()) it.first else it.second }, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = OnBright,
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(RoundedCornerShape(12.dp)).background(Chalk).padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite })
        }
        Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TwoLineButton("Take it now", "अभी लीजिए", Modifier.weight(1f).fillMaxHeight(), strong = true, enabled = granted && !taking, tag = "camera_take", glyph = GlyphKind.CAMERA) { take() }
        }
    }
    DisposableEffect(Unit) { onDispose { runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }; analysisExec.shutdown() } }
}

/** A 160 x 120 grey copy of the frame's brightness plane, turned upright, and what the aiming rules make of it. */
private fun lookAt(img: ImageProxy): AimRules.Look {
    val plane = img.planes[0]
    val buf = plane.buffer
    val rowStride = plane.rowStride
    val srcW = img.width; val srcH = img.height
    val rot = img.imageInfo.rotationDegrees
    val w = 160; val h = 120
    val outW = if (rot == 90 || rot == 270) h else w
    val outH = if (rot == 90 || rot == 270) w else h
    val g = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val sx = x * srcW / w; val sy = y * srcH / h
        g[y * w + x] = buf.get(sy * rowStride + sx).toInt() and 0xFF
    }
    if (rot == 0) return AimRules.look(g, w, h)
    // Turn the small copy so "left" means the user's left as they hold the phone.
    val r = IntArray(outW * outH)
    for (y in 0 until h) for (x in 0 until w) {
        val (nx, ny) = when (rot) { 90 -> (h - 1 - y) to x; 180 -> (w - 1 - x) to (h - 1 - y); else -> y to (w - 1 - x) }
        r[ny * outW + nx] = g[y * w + x]
    }
    return AimRules.look(r, outW, outH)
}
