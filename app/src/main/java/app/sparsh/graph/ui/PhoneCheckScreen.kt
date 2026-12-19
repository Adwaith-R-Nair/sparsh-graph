package app.sparsh.graph.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibratorManager
import android.speech.SpeechRecognizer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.SparshApp
import app.sparsh.graph.ai.OnDeviceAI
import app.sparsh.graph.capture.PhotoLoader
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * "Phone check": one tap measures what this phone gives Sparsh, with numbers, not claims. Photo-reading time on a
 * test drawing, the on-device vision and text models' times, audio buffer delay, vibration features, screen
 * refresh, heat, and which on-device AI is present. Shareable as text.
 */
@Composable
fun PhoneCheckScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lines = remember { mutableStateListOf<Pair<String, String>>() }
    var running by remember { mutableStateOf(false) }

    fun run() {
        if (running) return
        running = true; lines.clear()
        AppGraph.speech.speak("फ़ोन की जाँच हो रही है।", "Checking this phone.")
        scope.launch {
            fun add(k: String, v: String) { lines += k to v }
            add("Phone", "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, chip ${if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else "?"}")
            // Audio: the delay the output buffer adds between a finger move and the tone.
            val am = context.getSystemService(AudioManager::class.java)
            val rate = am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
            val burst = am?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
            val lowLat = context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY)
            add("Tone delay (audio buffer)", if (rate != null && burst != null) "%.1f ms per burst at %d Hz, low-latency audio %s".format(burst * 1000f / rate, rate, if (lowLat) "yes" else "no") else "unknown")
            val refresh = context.display?.refreshRate ?: 60f
            add("Screen", "%.0f Hz refresh, %.0f dpi".format(refresh, context.resources.displayMetrics.xdpi))
            val vib = context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            add("Vibration", if (vib?.hasVibrator() == true) "motor present, strength control ${if (vib.hasAmplitudeControl()) "yes (bands differ in strength)" else "no (bands differ in pace only)"}" else "none")
            // Photo reading: the real pipeline on a bundled test drawing.
            val sample = PhotoLoader.samples(context).firstOrNull()
            if (sample != null && SparshApp.openCvLoaded) {
                val bmp = withContext(Dispatchers.IO) { PhotoLoader.loadAsset(context, "samples/$sample") }
                val t0 = SystemClock.elapsedRealtime()
                val r = runCatching { AppGraph.extractor.extract(bmp, hint = null, params = AppGraph.params) }.getOrNull()
                val ms = SystemClock.elapsedRealtime() - t0
                add("Graph photo to touch", "$ms ms on the phone (OpenCV), ${if (r is app.sparsh.graph.vision.ExtractResult.Ok) "curve found" else "no curve"}")
            } else add("Graph photo to touch", if (SparshApp.openCvLoaded) "no test drawing" else "OpenCV did not load")
            // On-device vision model and text reader.
            val test = withContext(Dispatchers.Default) { testCard() }
            var t0 = SystemClock.elapsedRealtime()
            val labels = OnDeviceAI.labels(test, 0.3f)
            add("On-device vision model (image labelling)", "${SystemClock.elapsedRealtime() - t0} ms, ${labels.size} labels")
            t0 = SystemClock.elapsedRealtime()
            val words = readText(test)
            add("On-device text reader", "${SystemClock.elapsedRealtime() - t0} ms, read “${words.take(30).replace('\n', ' ')}”")
            OnDeviceAI.refresh()
            add("On-device language model", when (OnDeviceAI.nano.value) {
                OnDeviceAI.Nano.READY -> "Gemini Nano ready (${OnDeviceAI.nanoModelName})"
                OnDeviceAI.Nano.DOWNLOADABLE -> "Gemini Nano can be downloaded"
                OnDeviceAI.Nano.DOWNLOADING -> "Gemini Nano downloading"
                else -> "not on this phone (no AICore); cloud or app rules are used"
            })
            if (OnDeviceAI.nanoReady) {
                t0 = SystemClock.elapsedRealtime()
                val a = OnDeviceAI.ask("Answer in one word.", "Is a triangle a shape? yes or no")
                add("Gemini Nano answer time", "${SystemClock.elapsedRealtime() - t0} ms (${a?.take(20) ?: "no answer"})")
            }
            add("Speech", "Hindi voice ${if (AppGraph.speech.hindiOffline) "installed" else "missing"}, speech recognition ${if (SpeechRecognizer.isRecognitionAvailable(context)) "available" else "missing"}, on-device recognition ${if (SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) "available" else "not available"}")
            val pm = context.getSystemService(PowerManager::class.java)
            val heat = when (pm?.currentThermalStatus) { PowerManager.THERMAL_STATUS_NONE -> "cool"; PowerManager.THERMAL_STATUS_LIGHT -> "light"; PowerManager.THERMAL_STATUS_MODERATE -> "moderate"; null -> "unknown"; else -> "hot" }
            val batt = context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            add("Heat and battery", "$heat, battery ${batt ?: "?"}%")
            add("Works offline", "tracing, diagrams, quizzes, offline Lens, scam warnings: yes")
            running = false
            AppGraph.speech.speak("जाँच पूरी।", "Phone check done.")
            vm.log("phone-check", "done", lines.joinToString("; ") { "${it.first}: ${it.second}" }.take(400))
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "phonecheck_back") { vm.go(Screen.SETTINGS) }
            Text(L("Phone check", "फ़ोन की जाँच"), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
        }
        Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TwoLineButton(if (running) "Checking..." else "Run the check", "जाँच कीजिए", Modifier.weight(1f).fillMaxHeight(), strong = true, enabled = !running, tag = "phonecheck_run") { run() }
                TwoLineButton("Share", "भेजिए", Modifier.weight(1f).fillMaxHeight(), enabled = lines.isNotEmpty() && !running, tag = "phonecheck_share") {
                    val text = "Sparsh phone check\n" + lines.joinToString("\n") { "${it.first}: ${it.second}" }
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share"))
                }
            }
            lines.forEach { (k, v) ->
                val shape = RoundedCornerShape(12.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(Panel).border(1.dp, LineQuiet, shape).padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(k, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Chalk)
                    Text(v, fontSize = 15.sp, lineHeight = 20.sp, color = Dust)
                }
            }
        }
    }
}

/** A small printed card with words and shapes, made in memory, so the model timings need no photo. */
private fun testCard(): Bitmap {
    val b = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888)
    val c = Canvas(b); c.drawColor(Color.WHITE)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 56f; isFakeBoldText = true }
    c.drawText("Sparsh phone check", 30f, 90f, p)
    p.textSize = 40f; p.isFakeBoldText = false
    c.drawText("EXP 03/2026  MRP Rs 30", 30f, 170f, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = 8f
    c.drawCircle(160f, 300f, 70f, p); c.drawRect(330f, 230f, 560f, 370f, p)
    return b
}

private suspend fun readText(b: Bitmap): String = suspendCancellableCoroutine { cont ->
    val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    client.process(InputImage.fromBitmap(b, 0))
        .addOnSuccessListener { if (cont.isActive) cont.resume(it.text) }
        .addOnFailureListener { if (cont.isActive) cont.resume("") }
        .addOnCompleteListener { client.close() }
}
