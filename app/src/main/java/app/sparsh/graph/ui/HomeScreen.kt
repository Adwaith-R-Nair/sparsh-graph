package app.sparsh.graph.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.sparsh.graph.assistant.SparshAssistantService
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.capture.PhotoLoader
import app.sparsh.graph.core.scene.FakeScenes

/**
 * The camera app writes into a file of ours, so it needs permission for that one file. Android has granted
 * it without being asked, and its documentation says that will stop; asking for it here works either way.
 */
internal class TakePictureWithGrant : ActivityResultContracts.TakePicture() {
    override fun createIntent(context: Context, input: Uri): Intent =
        super.createIntent(context, input).apply {
            clipData = ClipData.newRawUri("photo", input)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
}

@Composable
fun HomeScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val speechProblem by AppGraph.speech.problem.collectAsStateWithLifecycle()
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    // One launch at a time: a double tap must not open two cameras.
    var launching by rememberSaveable { mutableStateOf(false) }
    val openGraph by vm.scene.collectAsStateWithLifecycle()
    val camera = rememberLauncherForActivityResult(TakePictureWithGrant()) { ok ->
        launching = false
        val u = cameraUri
        cameraUri = null
        if (u != null) { if (ok) vm.loadUri(u, deleteAfter = true, autoDiagram = true) else vm.discard(u) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        launching = false
        if (uri != null) vm.loadUri(uri, autoDiagram = true)
    }
    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

    fun takePhoto() {
        val u = PhotoLoader.newCameraUri(context)
        cameraUri = u
        launching = true
        try { camera.launch(u) } catch (e: ActivityNotFoundException) {
            launching = false
            vm.discard(u)
            vm.notice("No camera app was found. Use the gallery or a sample.")
        }
    }

    @Composable
    fun header() {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sparsh", fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = Chalk,
                    modifier = Modifier.semantics { heading() })
                Text(L("Feel what the class is looking at.", "कक्षा में जो दिख रहा है, उसे छूकर समझिए।"), fontSize = 15.sp, lineHeight = 20.sp, color = Dust)
            }
            IconTile(GlyphKind.SETTINGS, L("Settings", "सेटिंग्स"), tag = "home_settings") { vm.go(Screen.SETTINGS) }
        }
        GuideSwitch(vm)
    }

    @Composable
    fun actions() {
        // Four things to do, nothing else. The main one is the white block the thumb finds first.
        // A photo becomes a graph to trace when it holds one curve, otherwise a diagram to explore.
        BigAction(
            GlyphKind.CAMERA, "Photograph a graph or diagram", "ग्राफ़ या चित्र की फ़ोटो लीजिए", strong = true,
            // The live camera tells a blind user how to aim and takes the photo itself; the phone's camera app is the fallback.
            enabled = !busy && !launching, tag = "home_camera", modifier = Modifier.fillMaxWidth().heightIn(min = 124.dp),
            sub = L("Then feel it with one finger", "फिर एक उँगली से महसूस कीजिए")) {
                if (context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) { vm.cameraFor = "feel"; vm.go(Screen.CAMERA) } else takePhoto()
            }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigAction(GlyphKind.PHOTO, "Open a picture", "तस्वीर खोलिए", enabled = !busy && !launching, tag = "home_gallery",
                modifier = Modifier.weight(1f).fillMaxHeight(), sub = L("A photo on this phone", "फ़ोन में रखी फ़ोटो")) {
                launching = true
                try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                catch (e: ActivityNotFoundException) { launching = false; vm.notice("No photo picker was found on this phone.") }
            }
            BigAction(GlyphKind.PAGE, "Read a page", "पन्ना पढ़िए", enabled = !busy, tag = "home_lens",
                modifier = Modifier.weight(1f).fillMaxHeight(), sub = L("Text, labels, medicines", "लिखा हुआ, लेबल, दवाएँ")) { vm.go(Screen.LENS) }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigAction(GlyphKind.DIAGRAM, "Practice", "अभ्यास", enabled = !busy, tag = "home_practice",
                modifier = Modifier.weight(1f).fillMaxHeight(), sub = L("Equations, graphs, diagrams", "समीकरण, ग्राफ़, चित्र")) { vm.go(Screen.PRACTICE) }
            BigAction(GlyphKind.LEARN, "Learn to trace", "छूकर सीखिए", enabled = !busy, tag = "home_learn",
                modifier = Modifier.weight(1f).fillMaxHeight(), sub = L("A two-minute lesson", "दो मिनट का पाठ")) { vm.learnToTrace() }
        }
        // Point the phone and hear what is in front: a medicine strip, a sign, a room. Its own screen.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigAction(GlyphKind.EYE, "Describe around me", "आसपास बताइए", enabled = !busy, tag = "home_live",
                modifier = Modifier.weight(1f).fillMaxHeight(), sub = L("Hear what is in front", "सामने क्या है, सुनिए")) { vm.liveFind = false; vm.go(Screen.LIVE) }
            BigAction(GlyphKind.FIND, "Find something", "कुछ ढूँढिए", enabled = !busy, tag = "home_find",
                modifier = Modifier.weight(1f).fillMaxHeight(), sub = L("Your charger, keys, glasses", "चार्जर, चाबी, चश्मा")) { vm.liveFind = true; vm.go(Screen.LIVE) }
        }
        // For anyone opening the app for the first time: what it is and how to use it, again.
        val howName = L("How Sparsh works", "स्पर्श कैसे काम करता है")
        Text(L("How Sparsh works", "स्पर्श कैसे काम करता है"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Chalk,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(if (VoiceGuide.armed == "home_how") 4.dp else 2.dp, if (VoiceGuide.armed == "home_how") Sun else Line, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { VoiceGuide.tap("home_how", howName) { vm.replayIntro() } }
                .testTag("home_how").padding(vertical = 16.dp), textAlign = TextAlign.Center)
        // A graph left by mistake, perhaps with numbers a teacher has confirmed, must not need a new photo.
        if (openGraph != null && !busy) BigAction(
            GlyphKind.PLAY, "Back to the last graph", "पिछले ग्राफ़ पर वापस", tag = "home_last_graph",
            modifier = Modifier.fillMaxWidth()) { vm.go(Screen.TRACE) }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(26.dp), color = Chalk, strokeWidth = 3.dp)
                Text(L("Reading the photo...", "फ़ोटो पढ़ी जा रही है..."), fontSize = 18.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        notice?.let { Problem(it) }
        speechProblem?.let { Problem(it) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (portrait) 16.dp else 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        header()
        Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { actions() }
    }
}

/** Built-in graphs and diagrams to practise on, and the test photos, away from the home screen. */
@Composable
fun PracticeScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val samples = remember { PhotoLoader.samples(context) }
    val fakes = remember { FakeScenes.all() }
    val diagrams = remember { app.sparsh.graph.diagram.Diagrams.samples(context).map { it to app.sparsh.graph.diagram.Diagrams.sampleTitle(context, it) } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "practice_back") { vm.go(Screen.HOME) }
            Text(L("Practice", "अभ्यास"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
        }
        Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // An equation from the book or the board, typed or spoken, becomes a graph to trace. Offline and exact.
            Section(L("Type or say an equation", "समीकरण लिखिए या बोलिए"), L("Like y = x^2 - 4, or two at once: x + y = 5 and x - y = 1. It becomes a graph to feel.", "जैसे y = x^2 - 4, या दो एक साथ: x + y = 5 और x - y = 1। यह छूने लायक़ ग्राफ़ बन जाएगा।"))
            var eq by remember { mutableStateOf("") }
            var eqProblem by remember { mutableStateOf<String?>(null) }
            fun draw(text: String) {
                eqProblem = null
                try {
                    val sc = app.sparsh.graph.core.scene.Equation.scene(text)
                    vm.log("user", "equation", text)
                    vm.openFake(sc)
                } catch (e: app.sparsh.graph.core.scene.Equation.Problem) {
                    eqProblem = e.message; AppGraph.speech.speak("यह समीकरण पढ़ा नहीं जा सका।", e.message ?: "That equation could not be read.")
                }
            }
            val eqAsker = app.sparsh.graph.ai.rememberVoiceAsker({ false }, { heard ->
                val t = app.sparsh.graph.core.scene.Equation.fromSpeech(heard); eq = t; draw(t)
            }) { AppGraph.speech.speak("कुछ सुनाई नहीं दिया।", "I did not hear an equation.") }
            androidx.compose.material3.OutlinedTextField(value = eq, onValueChange = { eq = it; eqProblem = null }, singleLine = true,
                label = { Text("y = ...") }, modifier = Modifier.fillMaxWidth().testTag("equation_field"),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { draw(eq) }))
            Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TwoLineButton("Make the graph", "ग्राफ़ बनाइए", Modifier.weight(1f).fillMaxHeight(), strong = true, enabled = eq.isNotBlank(), tag = "equation_draw", glyph = GlyphKind.LEARN) { draw(eq) }
                TwoLineButton("Say it", "बोलिए", Modifier.weight(1f).fillMaxHeight(), tag = "equation_say", glyph = GlyphKind.MIC) { eqAsker.ask() }
            }
            eqProblem?.let { Problem(it) }
            Row(Modifier.fillMaxWidth().height(60.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("y = x^2 - 4", "y = sin x", "y = 2x + 1", "y = x^3 - 3x").forEachIndexed { i, ex ->
                    TwoLineButton(ex.removePrefix("y = "), "", Modifier.weight(1f).fillMaxHeight(), tag = "equation_example_$i") { eq = ex; draw(ex) }
                }
            }
            // A pair of linear equations, solved by graph: the class 10 "graphical method".
            TwoLineButton("Two lines: x + y = 5 and x − y = 1", "दो रेखाएँ: x + y = 5 और x − y = 1", Modifier.fillMaxWidth().height(64.dp), tag = "equation_example_pair") {
                eq = "x + y = 5 and x - y = 1"; draw(eq)
            }
            Spacer(Modifier.height(4.dp))
            Section(L("Graphs", "ग्राफ़"), L("Trace them, then press Quiz me in More questions.", "छूकर समझिए, फिर और प्रश्न में क्विज़ दबाइए।"))
            fakes.forEachIndexed { i, scene ->
                val title = scene.title?.text ?: "Shape"
                ListRow(title, L("Built-in graph", "ग्राफ़"), enabled = !busy, tag = "fake_$i", onClick = { vm.openFake(scene) }) {
                    CurvePreview(scene.curves.map { el -> el.points.map { Offset(it.x, it.y) } }, scene.frame.xAxisYN)
                }
            }
            Spacer(Modifier.height(4.dp))
            Section(L("Diagrams", "चित्र"), L("Biology diagrams, drawn simply. Work with no internet.", "जीव विज्ञान के सरल चित्र। बिना इंटरनेट।"))
            diagrams.forEach { (name, title) ->
                ListRow(title, L("Built-in diagram", "चित्र"), enabled = !busy, tag = "diagram_sample_$name", onClick = {
                    scope.launch {
                        val d = runCatching { app.sparsh.graph.diagram.Diagrams.loadSample(context, name) }.getOrNull() ?: return@launch
                        vm.log("diagram", "opened: ${d.title}", "${d.parts.size} parts")
                        vm.diagram.value = d
                        vm.cameFrom = Screen.PRACTICE
                        vm.go(Screen.DIAGRAM)
                    }
                }) { DiagramThumb(name) }
            }
            if (samples.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Section(L("Test photos", "जाँच की फ़ोटो"), L("Made on a computer to test the photo reader.", "फ़ोटो पढ़ने की जाँच के लिए कंप्यूटर से बनीं।"))
                samples.forEach { name ->
                    val title = name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trimStart('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', ' ')
                        .replaceFirstChar { it.uppercase() }
                    ListRow(title, L("Test photo, not a real one", "जाँच की फ़ोटो"), enabled = !busy, tag = "sample_$name", onClick = { vm.loadSample(name) }) { SampleThumb(name) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DiagramThumb(name: String) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("diagrams/$name.png").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 8 }) }?.asImageBitmap() }.getOrNull()
        }
    }
    // Inverted like the diagram itself: white lines on black, no glare in a black list.
    bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
        colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))) }
}

/** A large action: an icon, an English name and a Hindi name. Outlined, or solid yellow for the main one. */
@Composable
fun BigAction(
    glyph: GlyphKind, en: String, hi: String, modifier: Modifier = Modifier, strong: Boolean = false,
    enabled: Boolean = true, tag: String, sub: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val ink = if (strong) OnBright else Chalk
    val name = if (rememberHindi() && hi.isNotBlank()) hi else en
    Column(
        modifier.heightIn(min = 96.dp).clip(shape)
            .then(if (strong) Modifier.background(Chalk) else Modifier.background(Ink).border(2.dp, if (enabled) Line else LineQuiet, shape))
            .then(if (VoiceGuide.armed == tag) Modifier.border(4.dp, Sun, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button) { VoiceGuide.tap(tag, listOfNotNull(name, sub).joinToString(". "), onClick) }
            .semantics { contentDescription = listOfNotNull(name, sub).joinToString(". ") }
            .testTag(tag)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Glyph(glyph, if (enabled) ink else Dust, if (strong) 36.dp else 28.dp)
        Spacer(Modifier.height(8.dp))
        Text(name, fontSize = if (strong) 22.sp else 18.sp, lineHeight = if (strong) 26.sp else 22.sp, fontWeight = FontWeight.Bold,
            color = if (enabled) ink else Dust, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { })
        // One line saying what it does, so someone opening the app for the first time is never guessing.
        if (sub != null) Text(sub, fontSize = 14.sp, lineHeight = 18.sp, color = if (strong) OnBright.copy(alpha = 0.7f) else Dust,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics { })
    }
}

/** A square icon button with a spoken name, for the corners of a screen. */
@Composable
fun IconTile(glyph: GlyphKind, name: String, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val own = LocalOwnGuide.current
    Box(
        Modifier.size(56.dp).clip(shape).border(if (VoiceGuide.armed == tag) 4.dp else 2.dp, if (VoiceGuide.armed == tag) Sun else Line, shape)
            .clickable(role = Role.Button) { if (own) onClick() else VoiceGuide.tap(tag, name, onClick) }
            .semantics { contentDescription = name }
            .testTag(tag),
        contentAlignment = Alignment.Center) { Glyph(glyph, Chalk, 26.dp) }
}

@Composable
fun Section(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
        if (detail.isNotBlank()) Text(detail, fontSize = 14.sp, color = Dust)
    }
}

@Composable
fun Problem(text: String) {
    Text(
        text, color = Warn, fontSize = 16.sp, lineHeight = 21.sp,
        modifier = Modifier.fillMaxWidth().border(2.dp, Warn, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp))
}

/** A row in a list: a small picture, a name and a line of detail. A screen reader hears the name only. */
@Composable
private fun ListRow(title: String, detail: String, enabled: Boolean, tag: String, onClick: () -> Unit, preview: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(shape).background(Panel).border(1.dp, LineQuiet, shape)
            .then(if (VoiceGuide.armed == tag) Modifier.border(4.dp, Sun, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button) { VoiceGuide.tap(tag, title, onClick) }
            .semantics { contentDescription = title }
            .testTag(tag)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(88.dp).height(56.dp).clip(RoundedCornerShape(10.dp)).background(Ink).clearAndSetSemantics { }) { preview() }
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (enabled) Chalk else Dust, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detail, fontSize = 13.sp, color = Dust, maxLines = 1)
        }
        Glyph(GlyphKind.CHEVRON, Dust, 22.dp)
    }
}

/** The curve of a built-in graph, drawn small. Points are 0 to 1 with y up. */
@Composable
private fun CurvePreview(curves: List<List<Offset>>, xAxisYN: Float?) {
    Canvas(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 7.dp)) {
        val w = size.width
        val h = size.height
        if (xAxisYN != null) {
            val y = (1f - xAxisYN) * h
            drawLine(Dust.copy(alpha = 0.5f), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        curves.forEach { pts ->
            if (pts.size < 2) return@forEach
            val path = Path()
            pts.forEachIndexed { i, p -> val x = p.x * w; val y = (1f - p.y) * h; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            drawPath(path, Sun, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** A small copy of a bundled sample photo, decoded off the main thread. */
@Composable
private fun SampleThumb(name: String) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("samples/$name").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 8 }) }
                    ?.asImageBitmap()
            }.getOrNull()
        }
    }
    bmp?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
}

/** A setting that is on or off. The switch and the words say which; colour is never the only sign. */
@Composable
fun SettingRow(title: String, detail: String, on: Boolean, tag: String, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(shape).background(Panel).border(1.dp, LineQuiet, shape)
            .then(if (VoiceGuide.armed == tag) Modifier.border(4.dp, Sun, shape) else Modifier)
            // The voice guide's own switch acts on one tap: turning the guide off must never need the guide.
            .toggleable(value = on, role = Role.Switch, onValueChange = { if (tag == "toggle_tap_to_hear") onToggle() else VoiceGuide.tap(tag, "$title. ${if (on) "On" else "Off"}", onToggle) })
            .semantics { contentDescription = "$title. $detail" }
            .testTag(tag)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Chalk)
            Text(detail, fontSize = 14.sp, lineHeight = 19.sp, color = Dust)
        }
        Switch(
            checked = on, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { },
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnBright, checkedTrackColor = Sun, checkedBorderColor = Sun,
                uncheckedThumbColor = Chalk, uncheckedTrackColor = Ink, uncheckedBorderColor = Line))
    }
}

/**
 * Sparsh's voice guide, switched on or off from the first screen with one tap: a blind student hands the phone to a
 * sighted friend or teacher, who can turn the two-tap reading off at once without hunting through Settings (and
 * back on again). It acts on one tap even while the guide is on, and says what changed.
 */
@Composable
fun GuideSwitch(vm: SessionViewModel) {
    val on by vm.tapToHear.collectAsStateWithLifecycle()
    val hindi = rememberHindi()
    val shape = RoundedCornerShape(14.dp)
    val context = LocalContext.current
    if (AppGraph.speech.screenReaderOn) {
        // TalkBack is Android's own; an app cannot switch it off. Say how, and open its setting.
        Row(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 56.dp).clip(shape).border(1.dp, LineQuiet, shape)
                .clickable(role = Role.Button) { runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                .testTag("home_talkback_info").padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(L("TalkBack is on", "टॉकबैक चालू है"), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Chalk)
                Text(L("To turn it off, hold both volume keys for 3 seconds, or tap here for its setting.", "बंद करने के लिए दोनों वॉल्यूम बटन 3 सेकंड दबाए रखिए, या सेटिंग के लिए यहाँ छूइए।"),
                    fontSize = 13.sp, lineHeight = 17.sp, color = Dust)
            }
        }
        return
    }
    val title = if (hindi) (if (on) "आवाज़ गाइड चालू" else "आवाज़ गाइड बंद") else (if (on) "Voice guide on" else "Voice guide off")
    val detail = if (hindi) (if (on) "एक बार छूकर सुनिए, दोबारा छूकर चलाइए। बंद करने के लिए छूइए।" else "एक बार छूने पर काम। चालू करने के लिए छूइए।")
                 else (if (on) "Tap once to hear, again to use. Tap here to turn off." else "One tap acts. Tap here to turn on for a blind user.")
    Row(
        Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 56.dp).clip(shape)
            .border(if (on) 3.dp else 1.dp, if (on) Sun else LineQuiet, shape)
            .toggleable(value = on, role = Role.Switch) {
                vm.setTapToHear(!on)
                if (!on) AppGraph.speech.speak("आवाज़ गाइड चालू। हर बटन एक बार छूकर सुनिए, दोबारा छूकर चलाइए।", "Voice guide on. Tap any button once to hear it, again to use it.")
                else AppGraph.speech.speak("आवाज़ गाइड बंद।", "Voice guide off.")
            }
            .semantics { contentDescription = "$title. $detail" }
            .testTag("home_guide_switch")
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Chalk)
            Text(detail, fontSize = 13.sp, lineHeight = 17.sp, color = Dust)
        }
        Switch(checked = on, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { },
            colors = SwitchDefaults.colors(checkedThumbColor = OnBright, checkedTrackColor = Sun, checkedBorderColor = Sun,
                uncheckedThumbColor = Chalk, uncheckedTrackColor = Ink, uncheckedBorderColor = Line))
    }
}
