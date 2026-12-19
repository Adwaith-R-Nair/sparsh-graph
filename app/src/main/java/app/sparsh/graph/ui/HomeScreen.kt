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
    val tapToHear by vm.tapToHear.collectAsStateWithLifecycle()
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    // One launch at a time: a double tap must not open two cameras.
    var launching by rememberSaveable { mutableStateOf(false) }
    val englishSpeech by AppGraph.speech.english.collectAsStateWithLifecycle()
    val hindiFound by AppGraph.speech.hindiFound.collectAsStateWithLifecycle()
    val openGraph by vm.scene.collectAsStateWithLifecycle()
    val camera = rememberLauncherForActivityResult(TakePictureWithGrant()) { ok ->
        launching = false
        val u = cameraUri
        cameraUri = null
        if (u != null) { if (ok) vm.loadUri(u, deleteAfter = true) else vm.discard(u) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        launching = false
        if (uri != null) vm.loadUri(uri)
    }
    val samples = remember { PhotoLoader.samples(context) }
    val fakes = remember { FakeScenes.all() }

    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    // Whether the phone assistant is switched on, checked again whenever the user comes back from Settings.
    var assistantOn by remember { mutableStateOf(SparshAssistantService.instance != null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { assistantOn = SparshAssistantService.instance != null }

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
                Text("Sparsh Graph", fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, color = Chalk,
                    modifier = Modifier.semantics { heading() })
                Text(L("Feel what the class is looking at.", "कक्षा में जो दिख रहा है, उसे छूकर समझिए।"), fontSize = 14.sp, lineHeight = 19.sp, color = Dust)
            }
            IconTile(GlyphKind.SETTINGS, "Settings", tag = "home_settings") { vm.go(Screen.SETTINGS) }
        }
    }

    @Composable
    fun actions() {
        // The one main action: a large yellow block the thumb finds first.
        BigAction(
            GlyphKind.CAMERA, "Photograph a graph", "ग्राफ़ की फ़ोटो लीजिए", strong = true,
            enabled = !busy && !launching, tag = "home_camera", modifier = Modifier.fillMaxWidth().height(112.dp)) { takePhoto() }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigAction(GlyphKind.EYE, "Read with Lens", "कैमरे से पढ़िए", enabled = !busy, tag = "home_lens",
                modifier = Modifier.weight(1f).fillMaxHeight()) { vm.go(Screen.LENS) }
            BigAction(GlyphKind.PHOTO, "Open a picture", "गैलरी से चुनिए", enabled = !busy && !launching, tag = "home_gallery",
                modifier = Modifier.weight(1f).fillMaxHeight()) {
                launching = true
                try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                catch (e: ActivityNotFoundException) { launching = false; vm.notice("No photo picker was found on this phone.") }
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigAction(GlyphKind.DIAGRAM, "Explore a diagram", "चित्र छूकर समझिए", enabled = !busy, tag = "home_diagram",
                modifier = Modifier.weight(1f).fillMaxHeight()) { vm.go(Screen.DIAGRAM) }
            BigAction(GlyphKind.LEARN, "Learn to trace", "छूकर सीखिए", enabled = !busy, tag = "home_learn",
                modifier = Modifier.weight(1f).fillMaxHeight()) { vm.learnToTrace() }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // A graph left by mistake, perhaps with numbers a teacher has confirmed, must not need a new photo.
            if (openGraph != null && !busy) BigAction(
                GlyphKind.PLAY, "Back to the last graph", "पिछले ग्राफ़ पर वापस", tag = "home_last_graph",
                modifier = Modifier.weight(1f).fillMaxHeight()) { vm.go(Screen.TRACE) }
        }
        // Sparsh Assistant: the same voice help in every app, and scam warnings.
        if (assistantOn) {
            val shape = RoundedCornerShape(18.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(Panel).border(2.dp, Sky, shape).padding(14.dp).testTag("home_assistant_on"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Glyph(GlyphKind.MIC, Sky, 28.dp)
                Column(Modifier.weight(1f)) {
                    Text("Phone assistant is on", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Chalk)
                    Text("Press the accessibility button in any app and ask. Scam warnings are on.", fontSize = 14.sp, lineHeight = 19.sp, color = Dust)
                }
            }
        } else BigAction(
            GlyphKind.MIC, "Turn on the phone assistant", "हर ऐप में मदद और धोखाधड़ी की चेतावनी", tag = "home_assistant",
            modifier = Modifier.fillMaxWidth()) {
            AppGraph.speech.speak(
                "सेटिंग्स में Sparsh Assistant चुनिए और उसे चालू कीजिए।",
                "In the list, choose Sparsh Assistant and switch it on.")
            try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(26.dp), color = Sun, strokeWidth = 3.dp)
                Text("Reading the photo...", fontSize = 17.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        notice?.let { Problem(it) }
        speechProblem?.let { Problem(it) }
    }

    @Composable
    fun lists() {
        Section("Practice graphs", "Built in. Try tracing with no photo.")
        fakes.forEachIndexed { i, scene ->
            val title = scene.title?.text ?: "Shape"
            ListRow(title, "Built-in graph", enabled = !busy, tag = "fake_$i", onClick = { vm.openFake(scene) }) {
                CurvePreview(scene.curves.map { el -> el.points.map { Offset(it.x, it.y) } }, scene.frame.xAxisYN)
            }
        }
        if (samples.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Section("Sample photos", "Made on a computer to test the photo reader.")
            samples.forEach { name ->
                val title = name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trimStart('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', ' ')
                    .replaceFirstChar { it.uppercase() }
                ListRow(title, "Test photo, not a real one", enabled = !busy, tag = "sample_$name", onClick = { vm.loadSample(name) }) { SampleThumb(name) }
            }
        }
        Text("Works offline. Best with a dark marker on plain paper, photographed straight on.",
            fontSize = 14.sp, lineHeight = 20.sp, color = Dust, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
    }

    if (portrait) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            header(); actions(); Spacer(Modifier.height(6.dp)); lists()
        }
    } else {
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(
                Modifier.width(380.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) { header(); actions() }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) { lists() }
        }
    }
}

/** A large action: an icon, an English name and a Hindi name. Outlined, or solid yellow for the main one. */
@Composable
fun BigAction(
    glyph: GlyphKind, en: String, hi: String, modifier: Modifier = Modifier, strong: Boolean = false,
    enabled: Boolean = true, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val ink = if (strong) OnBright else Chalk
    val name = if (rememberHindi() && hi.isNotBlank()) hi else en
    Column(
        modifier.heightIn(min = 96.dp).clip(shape)
            .then(if (strong) Modifier.background(Chalk) else Modifier.background(Ink).border(2.dp, if (enabled) Line else LineQuiet, shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name }
            .testTag(tag)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Glyph(glyph, if (enabled) ink else Dust, if (strong) 36.dp else 28.dp)
        Spacer(Modifier.height(8.dp))
        Text(name, fontSize = if (strong) 22.sp else 18.sp, lineHeight = if (strong) 26.sp else 22.sp, fontWeight = FontWeight.Bold,
            color = if (enabled) ink else Dust, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** A square icon button with a spoken name, for the corners of a screen. */
@Composable
fun IconTile(glyph: GlyphKind, name: String, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(56.dp).clip(shape).border(2.dp, Line, shape)
            .clickable(role = Role.Button, onClick = onClick)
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
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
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
            .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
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
