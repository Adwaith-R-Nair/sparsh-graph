package app.sparsh.graph.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.graphics.BitmapFactory
import android.content.res.Configuration
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.ai.VoiceProblem
import app.sparsh.graph.ai.rememberVoiceAsker
import app.sparsh.graph.capture.PhotoLoader
import app.sparsh.graph.core.ai.Agent
import app.sparsh.graph.core.ai.DiagramRules
import app.sparsh.graph.core.ai.FingerGuide
import app.sparsh.graph.diagram.Diagram
import app.sparsh.graph.diagram.DiagramView
import app.sparsh.graph.diagram.Diagrams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Diagram mode: pick a diagram (built in, camera or gallery), then explore it by touch, voice and the finger guide. */
@Composable
fun DiagramScreen(vm: SessionViewModel) {
    val d by vm.diagram.collectAsStateWithLifecycle()
    val current = d
    if (current == null) DiagramPicker(vm) else DiagramExplorer(vm, current)
}

@Composable
private fun DiagramPicker(vm: SessionViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val samples = remember { Diagrams.samples(context).map { it to Diagrams.sampleTitle(context, it) } }

    fun open(block: suspend () -> Diagram?) {
        busy = true; problem = null
        AppGraph.speech.speak("चित्र तैयार हो रहा है।", "Preparing the diagram.")
        scope.launch {
            val r = runCatching { block() }.getOrNull()
            busy = false
            if (r == null) { problem = "Nothing could be read in that picture. Try a clearer photo, straight on, in good light."; AppGraph.speech.speak("चित्र पढ़ा नहीं जा सका।", problem!!) }
            else { vm.log("diagram", "opened: ${r.title}", "${r.parts.size} parts"); vm.diagram.value = r }
        }
    }
    val camera = rememberLauncherForActivityResult(TakePictureWithGrant()) { ok ->
        val u = cameraUri
        if (u != null && ok) open { Diagrams.fromPhoto(context, u) { a, b -> vm.log("diagram", a, b) } }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) open { Diagrams.fromPhoto(context, uri) { a, b -> vm.log("diagram", a, b) } }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(GlyphKind.BACK, "Back", tag = "diagram_back") { vm.go(Screen.HOME) }
            Column {
                Text("Diagrams", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
                Text(L("Feel the lines, hear each part.", "रेखाएँ छूइए, हर भाग का नाम सुनिए।"), fontSize = 14.sp, color = Dust)
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigAction(GlyphKind.CAMERA, "Photograph a diagram", "चित्र की फ़ोटो लीजिए", strong = true, enabled = !busy, tag = "diagram_camera",
                modifier = Modifier.weight(1.3f).fillMaxHeight()) {
                cameraUri = PhotoLoader.newCameraUri(context)
                try { camera.launch(cameraUri!!) } catch (e: ActivityNotFoundException) { }
            }
            BigAction(GlyphKind.PHOTO, "Pick a picture", "गैलरी से चुनिए", enabled = !busy, tag = "diagram_gallery", modifier = Modifier.weight(1f).fillMaxHeight()) {
                try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } catch (e: ActivityNotFoundException) { }
            }
        }
        if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(28.dp), color = Sun, strokeWidth = 3.dp)
            Text("Preparing the diagram...", fontSize = 17.sp, color = Chalk, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        problem?.let { Problem(it) }
        Section("Built-in diagrams", "Drawn and simplified by the team. Work with no internet.")
        samples.forEach { (name, title) ->
            val shape = RoundedCornerShape(14.dp)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 88.dp).clip(shape).background(Panel).border(1.dp, LineQuiet, shape)
                    .then(if (VoiceGuide.armed == "diagram_sample_$name") Modifier.border(4.dp, Sun, shape) else Modifier)
                    .clickable(enabled = !busy, role = Role.Button) { VoiceGuide.tap("diagram_sample_$name", title) { open { Diagrams.loadSample(context, name) } } }
                    .semantics { contentDescription = title }.testTag("diagram_sample_$name").padding(8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val thumb by produceState<ImageBitmap?>(null, name) {
                    value = withContext(Dispatchers.IO) {
                        runCatching { context.assets.open("diagrams/$name.png").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 8 }) }?.asImageBitmap() }.getOrNull()
                    }
                }
                Box(Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(Color.White).clearAndSetSemantics { }) {
                    thumb?.let { Image(it, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize()) }
                }
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.weight(1f).clearAndSetSemantics { })
                Glyph(GlyphKind.CHEVRON, Dust, 22.dp)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagramExplorer(vm: SessionViewModel, d: Diagram) {
    val speech = AppGraph.speech
    val scope = rememberCoroutineScope()
    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    var view by remember { mutableStateOf<DiagramView?>(null) }
    var current by remember { mutableStateOf(-1) }
    var caption by remember { mutableStateOf(d.overviewEn) }
    var partsOpen by remember { mutableStateOf(false) }
    var thinking by remember { mutableStateOf(false) }
    val jpeg = remember(d) { lazy { Diagrams.jpeg(d.bitmap) } }
    var quizPart by remember { mutableStateOf(-1) }
    var quizTries by remember { mutableStateOf(0) }
    var quizStart by remember { mutableStateOf(0L) }
    var quizOrder by remember { mutableStateOf(listOf<Int>()) }
    var quizDone by remember { mutableStateOf(0) }
    var quizRight by remember { mutableStateOf(0) }

    fun say(hi: String, en: String, why: String) { speech.speak(hi.ifBlank { en }, en); caption = en; vm.log("diagram", why, en) }
    fun explain(i: Int) {
        val p = d.parts.getOrNull(i) ?: return say("कोई भाग नहीं चुना। उँगली किसी भाग पर रखिए।", "No part here. Put your finger on a part first.", "explain: no part")
        if (p.en.isBlank()) say(p.labelHi.ifBlank { p.label }, "${p.label}. Ask a question to learn more about it.", "explained ${p.label}")
        else say("${p.labelHi.ifBlank { p.label }}। ${p.hi.ifBlank { p.en }}", "${p.label}. ${p.en}", "explained ${p.label}")
    }
    fun guide(i: Int) {
        val p = d.parts.getOrNull(i) ?: return
        view?.guideToPart(i)
        say("${p.labelHi.ifBlank { p.label }} ढूँढिए। उँगली चलाइए, पास आने पर कंपन तेज़ होगा।", "Find the ${p.label}. Move your finger; the vibration gets faster as you get closer.", "guide to ${p.label}")
    }
    fun askQuiz(i: Int) {
        quizPart = i; quizTries = 0; quizStart = android.os.SystemClock.elapsedRealtime()
        val p = d.parts[i]
        say("${p.labelHi.ifBlank { p.label }} ढूँढिए। मिल जाए तो दो बार छूइए।", "Find the ${p.label}. Double-tap when you are on it.", "quiz: ${p.label}")
    }
    fun startQuiz() {
        quizOrder = d.parts.indices.shuffled().take(3); quizDone = 0; quizRight = 0
        quizOrder.firstOrNull()?.let { askQuiz(it) }
    }
    /** A double-tap while a quiz is on: is the finger on the part that was asked for? */
    fun answerQuiz(at: Int) {
        val target = quizPart.takeIf { it >= 0 } ?: return
        quizTries++
        val secs = ((android.os.SystemClock.elapsedRealtime() - quizStart) / 1000).toInt()
        val p = d.parts[target]
        val right = at == target
        if (right || quizTries >= 3) {
            app.sparsh.graph.ProgressStore.add(d.title, p.label, right, secs, quizTries)
            vm.log("quiz", "${p.label}: ${if (right) "found" else "not found"}", "tries $quizTries, $secs s")
            quizDone++; if (right) quizRight++
            if (right) app.sparsh.graph.trace.HapticWords.correct(view?.context?.getSystemService(android.os.Vibrator::class.java))
            val next = quizOrder.getOrNull(quizDone)
            val lead = if (right) "सही! यही ${p.labelHi.ifBlank { p.label }} है।" to "Right! That is the ${p.label}. $secs seconds."
                       else "यह ${p.labelHi.ifBlank { p.label }} नहीं था। मैं रास्ता दिखाता हूँ।" to "Not quite. I will guide you to the ${p.label}."
            if (!right) view?.guideToPart(target)
            if (next != null) { say(lead.first, lead.second, "quiz: next"); scope.launch { kotlinx.coroutines.delay(if (right) 2500 else 6000); askQuiz(next) } }
            else { quizPart = -1; say("${lead.first} क्विज़ पूरा: $quizDone में से $quizRight सही।", "${lead.second} Quiz done: $quizRight of $quizDone right.", "quiz: done") }
        } else {
            val here = d.parts.getOrNull(at)
            val hint = if (here == null) "अभी किसी भाग पर नहीं हैं। उँगली चलाइए।" to "You are not on a part yet. Keep exploring."
                else {
                    val dx = p.x - here.x; val dy = p.y - here.y
                    val (hi, en) = if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) (if (dx > 0) "दाएँ" to "right" else "बाएँ" to "left") else (if (dy > 0) "नीचे" to "down" else "ऊपर" to "up")
                    "यह ${here.labelHi.ifBlank { here.label }} है। थोड़ा $hi जाइए।" to "That is the ${here.label}. Try further $en."
                }
            say(hint.first, hint.second, "quiz: try again")
        }
    }

    fun ask(q: String) {
        vm.log("voice", "diagram question", q)
        val named = DiagramRules.partNamed(d.parts, q)
        if (named != null && DiagramRules.asksWhere(q)) { vm.log("agent:rules", "guide to a named part"); guide(named); return }
        if (!app.sparsh.graph.ai.Brains.any) {
            if (named != null) explain(named) else say("इसके लिए इंटरनेट चाहिए। किसी भाग का नाम लेकर पूछिए, जैसे केंद्रक कहाँ है।", "That needs the internet. Offline, name a part, like: where is the nucleus.", "offline: not understood")
            return
        }
        thinking = true
        scope.launch {
            app.sparsh.graph.ai.Earcons.thinking(scope)
            val got = withTimeoutOrNull(30_000) { app.sparsh.graph.ai.Brains.vision(DiagramRules.askPrompt(d.title, d.parts), q, d.bitmap, { jpeg.value }) }
            app.sparsh.graph.ai.Earcons.stopThinking()
            thinking = false
            val obj = got?.text?.let { Agent.jsonObject(it) }
            if (obj == null) { if (named != null) explain(named) else { app.sparsh.graph.ai.Earcons.error(); app.sparsh.graph.ai.Brains.whyNoAnswer().let { (h, e) -> say(h, e, "diagram question failed") } }; return@launch }
            val action = Agent.field(obj, "action")?.uppercase().orEmpty()
            val part = Agent.field(obj, "part").orEmpty()
            vm.log("agent:${got.who}", "diagram: $action $part", Agent.field(obj, "en").orEmpty())
            val target = DiagramRules.partNamed(d.parts, part)
            if (action == "GUIDE" && target != null) guide(target)
            else say(Agent.field(obj, "hi").orEmpty(), Agent.field(obj, "en").orEmpty().ifBlank { "I could not answer that." }, "diagram answer")
        }
    }
    val asker = rememberVoiceAsker({ speech.speaksHindi }, { ask(it) }) { p ->
        when (p) {
            VoiceProblem.NOTHING_HEARD -> say("कुछ सुनाई नहीं दिया।", "I did not hear anything.", "nothing heard")
            VoiceProblem.MIC_REFUSED -> say("माइक्रोफ़ोन की अनुमति नहीं है।", "The microphone is not allowed.", "mic refused")
            VoiceProblem.NO_RECOGNISER -> say("बोलकर पूछने की सुविधा नहीं है।", "This phone cannot recognise speech.", "no recogniser")
        }
    }
    LaunchedEffect(d) {
        say("${d.titleHi.ifBlank { d.title }}। ${d.overviewHi.ifBlank { d.overviewEn }} उँगली चलाइए: रेखाओं पर कंपन होगा और हर भाग का नाम सुनाई देगा।",
            "${d.title}. ${d.overviewEn} Move a finger: lines vibrate, and each part's name is spoken. Double-tap to hear what a part does.", "opened diagram")
    }
    LaunchedEffect(Unit) { AppGraph.debugHeard.collect { ask(it) } }
    BackHandler { view?.guideToPart(-1); speech.stop(); vm.diagram.value = null; vm.go(vm.leaveTo()) }

    @Composable
    fun surface(m: Modifier) {
        Box(m.clip(RoundedCornerShape(16.dp)).border(1.dp, LineQuiet, RoundedCornerShape(16.dp)).testTag("diagram_surface")) {
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                DiagramView(ctx).also { view = it }.apply {
                    contentDescription = "Diagram: ${d.title}. Move one finger to explore."
                    listener = DiagramView.Listener { kind, part, word ->
                        when (kind) {
                            "part" -> { current = part; val p = d.parts[part]; speech.speak(p.labelHi.ifBlank { p.label }, p.label); caption = p.label }
                            "left" -> current = -1
                            "double" -> if (quizPart >= 0) answerQuiz(part) else explain(part)
                            "arrived" -> explain(part)
                            "word" -> if (!speech.speaking.value) when (word) {
                                FingerGuide.Dir.UP -> speech.speak("ऊपर", "up"); FingerGuide.Dir.DOWN -> speech.speak("नीचे", "down")
                                FingerGuide.Dir.LEFT -> speech.speak("बाएँ", "left"); FingerGuide.Dir.RIGHT -> speech.speak("दाएँ", "right"); null -> {}
                            }
                        }
                    }
                }
            }, update = { it.setDiagram(d) })
        }
    }
    @Composable
    fun dock(m: Modifier) {
        Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().weight(1.15f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TwoLineButton("Stop", "रुकिए", Modifier.weight(1f).fillMaxHeight(), danger = true, glyph = GlyphKind.STOP, tag = "diagram_stop") {
                    speech.stop(); asker.cancel(); view?.guideToPart(-1); vm.log("user", "pressed: Stop (diagram)")
                }
                TwoLineButton(if (asker.listening) "Listening..." else if (thinking) "Thinking..." else "Ask a question", "सवाल पूछिए",
                    Modifier.weight(1.5f).fillMaxHeight(), strong = true, glyph = GlyphKind.MIC, tag = "diagram_ask") { speech.stop(); asker.ask() }
                TwoLineButton("Find a part", "भाग ढूँढिए", Modifier.weight(1f).fillMaxHeight(), glyph = GlyphKind.GUIDE, tag = "diagram_parts") {
                    partsOpen = true; speech.speak("भागों की सूची खुली।", "The list of parts is open.")
                }
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TwoLineButton("Describe", "वर्णन", Modifier.weight(1f).fillMaxHeight(), glyph = GlyphKind.DESCRIBE, tag = "diagram_describe") {
                    say(d.overviewHi, d.overviewEn, "described diagram")
                }
                TwoLineButton("About this part", "इस भाग के बारे में", Modifier.weight(1f).fillMaxHeight(), glyph = GlyphKind.PLAY, tag = "diagram_explain") { explain(current) }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconTile(GlyphKind.BACK, "Back", tag = "diagram_close") { view?.guideToPart(-1); speech.stop(); vm.diagram.value = null; vm.go(vm.leaveTo()) }
            Column(Modifier.weight(1f)) {
                Text(d.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Chalk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${d.parts.size} parts" + if (d.fromPhoto) " · from your photo" else " · built-in", fontSize = 13.sp, color = Sun, fontWeight = FontWeight.Bold)
            }
        }
        val body: @Composable (Modifier) -> Unit = { m ->
            Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                surface(Modifier.fillMaxWidth().weight(1f))
                Text(caption, fontSize = 15.sp, lineHeight = 20.sp, color = Chalk, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(Panel).padding(horizontal = 12.dp, vertical = 8.dp).clearAndSetSemantics { })
            }
        }
        if (portrait) {
            body(Modifier.fillMaxWidth().weight(1f))
            dock(Modifier.fillMaxWidth().height(220.dp))
        } else Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            body(Modifier.weight(1f).fillMaxHeight())
            dock(Modifier.width(300.dp).fillMaxHeight())
        }
    }

    if (partsOpen) {
        ModalBottomSheet(onDismissRequest = { partsOpen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Ink, contentColor = Chalk) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().height(76.dp)) {
                    TwoLineButton("Quiz me", "क्विज़", Modifier.weight(1f).fillMaxHeight(), strong = true, tag = "diagram_quiz", glyph = GlyphKind.LEARN) { partsOpen = false; startQuiz() }
                }
                Section(L("Find a part", "भाग ढूँढिए"), L("Choose one; the vibration leads your finger to it.", "एक चुनिए; कंपन उँगली को वहाँ ले जाएगा।"))
                d.parts.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { p ->
                            val i = d.parts.indexOf(p)
                            TwoLineButton(p.label, p.labelHi, Modifier.weight(1f).fillMaxHeight(), tag = "diagram_part_$i") { partsOpen = false; guide(i) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
