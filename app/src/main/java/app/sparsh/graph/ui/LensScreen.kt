package app.sparsh.graph.ui

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import app.sparsh.graph.ai.VoiceProblem
import app.sparsh.graph.ai.rememberVoiceAsker
import app.sparsh.graph.capture.PhotoLoader
import app.sparsh.graph.core.ai.Lens
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/** What Lens is showing. */
private sealed interface LensState {
    data object Empty : LensState
    data object Reading : LensState
    data class Read(val reading: Lens.Reading, val online: Boolean) : LensState
    data class Failed(val hi: String, val en: String) : LensState
}

/**
 * Sparsh Lens: point the camera at a medicine strip, a bill, a notice, a page or a message, and hear what matters.
 * Online, the AI reads and explains, and answers spoken questions about the same photo. Offline, the text reader
 * on the phone reads the words out. A graph in the photo can be opened in the tracing screen.
 */
@Composable
fun LensScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speech = AppGraph.speech
    var state by remember { mutableStateOf<LensState>(LensState.Empty) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var jpeg by remember { mutableStateOf<String?>(null) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var thinking by remember { mutableStateOf(false) }
    val talk = remember { mutableStateListOf<Pair<String, Lens.Answer>>() }

    fun say(hi: String, en: String, why: String) { speech.speak(hi, en); vm.log("lens", why, en) }

    fun readBitmap(bmp: Bitmap) {
        state = LensState.Reading
        talk.clear()
        say("पढ़ रहा हूँ…", "Reading...", "reading a photo")
        scope.launch {
            bitmap = bmp
            val small = withContext(Dispatchers.Default) { toJpegBase64(bmp, 1280) }
            jpeg = small
            // Always read the words on the phone first: it is fast, offline, and the expiry and scam checks
            // below never depend on a model.
            val text = withContext(Dispatchers.Default) { readTextOnPhone(bmp) }
            val seen = app.sparsh.graph.ai.OnDeviceAI.labels(bmp).map { it.first }
            val facts = app.sparsh.graph.core.ai.LensOffline.facts(text)
            val now = java.time.LocalDate.now()
            vm.log("on-device", "lens: text ${text.length} chars, labels ${seen.take(3)}, kind ${facts.kind}")
            if (app.sparsh.graph.ai.Brains.any) {
                app.sparsh.graph.ai.Earcons.thinking(scope)
                val got = withTimeoutOrNull(30_000) { app.sparsh.graph.ai.Brains.vision(Lens.readPrompt(today()), "Read this for me.", bmp, { small }) }
                app.sparsh.graph.ai.Earcons.stopThinking()
                var r = got?.text?.let { Lens.parseReading(it) }
                if (r != null) {
                    // The rule on the phone wins over the model on expiry: a model can misjudge a date.
                    val exp = facts.expiry
                    if (r.warning == null && exp != null && facts.kind == "medicine" && exp.expired(now.monthValue, now.year))
                        r = r.copy(warning = Lens.Warning("यह दवा ${exp.spokenHi()} में एक्सपायर हो चुकी है।", "This medicine expired in ${exp.spokenEn()}."))
                    vm.log("agent:${got!!.who}", "lens read: ${r.kind}", r.en)
                    state = LensState.Read(r, online = !got.who.startsWith("on-device"))
                    val hi = listOfNotNull(r.warning?.hi, r.hi).joinToString(" ")
                    val en = listOfNotNull(r.warning?.en, r.en).joinToString(" ")
                    speech.speak(hi, en)
                    return@launch
                }
            }
            // No AI answered: the reading the phone made by itself, from the words, the labels and the date.
            val summary = Lens.offlineSummary(text) + seen.joinToString("")
            if (summary.isBlank()) {
                state = LensState.Failed(
                    "इसमें पढ़ने लायक़ कुछ नहीं मिला। पास से, अच्छी रोशनी में फ़ोटो लीजिए।",
                    "No readable words were found. Take the photo closer, in good light.")
                speech.speak((state as LensState.Failed).hi, (state as LensState.Failed).en)
            } else {
                val r = app.sparsh.graph.core.ai.LensOffline.reading(facts, text, now.monthValue, now.year, seen)
                vm.log("agent:rules", "lens read on the phone: ${r.kind}", r.en.take(120))
                state = LensState.Read(r, online = false)
                speech.speak(listOfNotNull(r.warning?.hi, r.hi).joinToString(" "), listOfNotNull(r.warning?.en, r.en).joinToString(" "))
            }
        }
    }

    fun readPhoto(uri: Uri) {
        photoUri = uri
        scope.launch {
            val bmp = withContext(Dispatchers.IO) { runCatching { PhotoLoader.load(context, uri) }.getOrNull() }
            if (bmp == null) { state = LensState.Failed("फ़ोटो खुल नहीं पाई। दोबारा लीजिए।", "The photo could not be opened. Please take it again."); return@launch }
            readBitmap(bmp)
        }
    }

    // A page taken with the live camera (spoken aiming) arrives here.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        vm.lensPhoto.value?.let { b -> vm.lensPhoto.value = null; photoUri = null; readBitmap(b) }
    }

    fun askAbout(question: String) {
        val pic = jpeg ?: return
        val bmp = bitmap ?: return
        if (!app.sparsh.graph.ai.Brains.any) { say("सवाल पूछने के लिए इंटरनेट और ऑनलाइन AI चाहिए।", "Questions need the internet and the online AI, switched on in Settings.", "question refused: offline"); return }
        vm.log("voice", "lens question", question)
        thinking = true
        scope.launch {
            app.sparsh.graph.ai.Earcons.thinking(scope)
            val got = withTimeoutOrNull(30_000) {
                app.sparsh.graph.ai.Brains.vision(Lens.askPrompt(today()), question, bmp, { pic }, talk.map { it.first to it.second.en })
            }
            app.sparsh.graph.ai.Earcons.stopThinking()
            thinking = false
            val a = got?.text?.let { Lens.parseAnswer(it) }
            if (a == null) { app.sparsh.graph.ai.Earcons.error(); app.sparsh.graph.ai.Brains.whyNoAnswer().let { (h, e) -> say(h, e, "lens question failed") }; return@launch }
            talk += question to a
            vm.log("agent:${got!!.who}", "lens answered", a.en)
            speech.speak(a.hi, a.en)
        }
    }

    val asker = rememberVoiceAsker(
        hindi = { speech.speaksHindi },
        onHeard = { askAbout(it) },
        onProblem = { p ->
            when (p) {
                VoiceProblem.NOTHING_HEARD -> say("कुछ सुनाई नहीं दिया। फिर से पूछिए।", "I did not hear anything. Please ask again.", "nothing heard")
                VoiceProblem.MIC_REFUSED -> say("माइक्रोफ़ोन की अनुमति नहीं है।", "The microphone is not allowed.", "microphone refused")
                VoiceProblem.NO_RECOGNISER -> say("इस फ़ोन पर बोलकर पूछने की सुविधा नहीं है।", "This phone cannot recognise speech.", "no recogniser")
            }
        })

    androidx.compose.runtime.LaunchedEffect(Unit) { AppGraph.debugHeard.collect { askAbout(it) } }
    val camera = rememberLauncherForActivityResult(TakePictureWithGrant()) { ok ->
        val u = cameraUri
        if (u != null && ok) readPhoto(u) else if (u != null) vm.discard(u)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) readPhoto(uri) }
    fun takePhoto() {
        // The live camera tells the user how to aim at the page and takes it by itself.
        if (context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) { vm.cameraFor = "read"; vm.go(Screen.CAMERA); return }
        cameraUri?.let { vm.discard(it) }
        val u = PhotoLoader.newCameraUri(context)
        cameraUri = u
        try { camera.launch(u) } catch (e: ActivityNotFoundException) { say("कैमरा ऐप नहीं मिला।", "No camera app was found.", "no camera app") }
    }
    // Camera photos are deleted when Lens closes; nothing is kept.
    DisposableEffect(Unit) { onDispose { cameraUri?.let { vm.discard(it) }; speech.stop() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(GlyphKind.BACK, "Back", tag = "lens_back") { vm.go(Screen.HOME) }
            Column {
                Text("Lens", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
                Text(L("Hear a worksheet, notice, label or page.", "वर्कशीट, सूचना, लेबल या पन्ना सुनिए।"), fontSize = 14.sp, color = Dust)
            }
        }
        Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigAction(GlyphKind.CAMERA, if (bitmap == null) "Take a photo to read" else "New photo", "फ़ोटो लीजिए", strong = true,
                    tag = "lens_camera", enabled = state != LensState.Reading, modifier = Modifier.weight(1.4f).fillMaxHeight()) { takePhoto() }
                BigAction(GlyphKind.PHOTO, "Pick a picture", "गैलरी से चुनिए", tag = "lens_gallery", enabled = state != LensState.Reading,
                    modifier = Modifier.weight(1f).fillMaxHeight()) {
                    try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } catch (e: ActivityNotFoundException) { }
                }
            }
            bitmap?.let { b ->
                Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, LineQuiet, RoundedCornerShape(16.dp)))
            }
            when (val st = state) {
                LensState.Empty -> Text(
                    if (AppGraph.brain.active) "Hold the phone about 20 cm above the paper. The photo goes to the AI service to be read; it is not kept."
                    else "Offline: the words in the photo are read on the phone. Switch on the online AI in Settings for explanations and questions.",
                    fontSize = 15.sp, lineHeight = 21.sp, color = Dust)
                LensState.Reading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = Sun, strokeWidth = 3.dp)
                    Text("Reading the photo...", fontSize = 18.sp, color = Chalk, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                is LensState.Failed -> Problem(st.en)
                is LensState.Read -> {
                    st.reading.warning?.let { w ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Warn).padding(14.dp)) {
                            Text("Warning", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OnBright)
                            Text(w.hi, fontSize = 18.sp, lineHeight = 25.sp, color = OnBright)
                            Text(w.en, fontSize = 15.sp, lineHeight = 21.sp, color = OnBright)
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).border(1.dp, LineQuiet, RoundedCornerShape(16.dp)).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text((if (st.online) "" else "Read on the phone · ") + Lens.kindLabel(st.reading.kind), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnBright,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Chalk).padding(horizontal = 8.dp, vertical = 2.dp))
                        if (st.reading.hi != st.reading.en) Text(st.reading.hi, fontSize = 19.sp, lineHeight = 27.sp, color = Chalk)
                        Text(st.reading.en, fontSize = 16.sp, lineHeight = 23.sp, color = if (st.reading.hi != st.reading.en) Dust else Chalk)
                    }
                    talk.forEach { (q, a) ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(12.dp)) {
                            Text("You: $q", fontSize = 15.sp, color = Sun)
                            Text(a.hi, fontSize = 17.sp, lineHeight = 24.sp, color = Chalk)
                            if (a.hi != a.en) Text(a.en, fontSize = 14.sp, lineHeight = 20.sp, color = Dust)
                        }
                    }
                    if (thinking) Text("Thinking...", fontSize = 16.sp, color = Dust, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigAction(GlyphKind.MIC, if (asker.listening) "Listening..." else "Ask about it", "इसके बारे में पूछिए", strong = true,
                            tag = "lens_ask", enabled = st.online && !thinking, modifier = Modifier.weight(1.4f).fillMaxHeight()) {
                            speech.stop(); asker.ask()
                        }
                        BigAction(GlyphKind.PLAY, "Read again", "फिर से सुनिए", tag = "lens_repeat", modifier = Modifier.weight(1f).fillMaxHeight()) {
                            val r = st.reading
                            speech.speak(listOfNotNull(r.warning?.hi, r.hi).joinToString(" "), listOfNotNull(r.warning?.en, r.en).joinToString(" "))
                        }
                    }
                    if (st.reading.hasGraph) photoUri?.let { u ->
                        BigAction(GlyphKind.LEARN, "Feel this graph", "इस ग्राफ़ को छूकर समझिए", tag = "lens_feel", modifier = Modifier.fillMaxWidth()) {
                            vm.loadUri(u, deleteAfter = false)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** The photo made small enough to send: the long side at most [maxSide] pixels, JPEG at quality 80. */
internal fun toJpegBase64(src: Bitmap, maxSide: Int, quality: Int = 80): String {
    val k = maxSide.toFloat() / maxOf(src.width, src.height)
    val b = if (k < 1f) Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true) else src
    val out = ByteArrayOutputStream()
    b.compress(Bitmap.CompressFormat.JPEG, quality, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

/** The words in a photo, read by the text reader bundled in the app (works with no network). */
internal suspend fun readTextOnPhone(bmp: Bitmap): String = suspendCancellableCoroutine { cont ->
    val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    client.process(InputImage.fromBitmap(bmp, 0))
        .addOnSuccessListener { if (cont.isActive) cont.resume(it.text) }
        .addOnFailureListener { if (cont.isActive) cont.resume("") }
        .addOnCompleteListener { client.close() }
}

/** The phone's date in words, for the AI, which does not know it. */
private fun today(): String =
    java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH))
