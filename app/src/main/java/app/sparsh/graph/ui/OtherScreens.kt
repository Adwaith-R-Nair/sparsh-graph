package app.sparsh.graph.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.SparshApp
import app.sparsh.graph.core.qa.Said
import app.sparsh.graph.trace.DiagnosticsReport
import app.sparsh.graph.vision.RetakeReason

fun retakeText(reason: RetakeReason?): Said = when (reason) {
    RetakeReason.NO_CURVE_WIDE_ENOUGH -> Said(
        "ग्राफ़ में रेखा नहीं मिली। गहरे मार्कर से सादे काग़ज़ पर बनाइए और फ़ोटो पास से लीजिए।",
        "No curve was found across the graph. Use a dark marker on plain paper and fill the frame.")
    RetakeReason.TWO_SIMILAR_CURVES -> Said(
        "दो रेखाएँ मिलीं। अभी एक बार में एक ही रेखा पढ़ी जाती है।",
        "Two curves were found. This version reads one curve at a time.")
    RetakeReason.TOO_DARK -> Said(
        "फ़ोटो बहुत गहरी है। रोशनी में दोबारा लीजिए।",
        "The photo is too dark. Take it again in better light.")
    else -> Said(
        "फ़ोटो पढ़ने में गड़बड़ी हुई। दोबारा कोशिश कीजिए।",
        "Something went wrong while reading the photo. Please try again.")
}

@Composable
fun RetakeScreen(vm: SessionViewModel) {
    val photo by vm.photo.collectAsStateWithLifecycle()
    val reason by vm.retake.collectAsStateWithLifecycle()
    val said = retakeText(reason)
    LaunchedEffect(reason) { AppGraph.speech.speak(said.hi, said.en) }
    Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { photo?.let { PhotoCanvas(it) } }
        Column(Modifier.width(280.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Please take the photo again", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(if (phoneSpeaksHindi()) said.hi else said.en, fontSize = 15.sp)
            if (!SparshApp.openCvLoaded) Text("The vision library did not load on this phone.", fontSize = 13.sp, color = Warn)
            TwoLineButton("Try another photo", "दूसरी फ़ोटो", Modifier.fillMaxWidth(), strong = true, tag = "retake_try_another") { vm.cameraFor = "feel"; vm.go(Screen.CAMERA) }
            // Marking axes cannot help a photo that is too dark to read.
            if (photo != null && SparshApp.openCvLoaded && reason != RetakeReason.TOO_DARK) {
                TwoLineButton("Fix axes by tapping", "अक्ष बताइए", Modifier.fillMaxWidth(), tag = "retake_fix_axes") { vm.go(Screen.FIX_AXES) }
            }
        }
    }
}

@Composable
fun DiagnosticsScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val lines = remember {
        val extra = ArrayList<String>()
        extra += "OpenCV loaded: ${SparshApp.openCvLoaded}"
        extra += app.sparsh.graph.ai.OnDeviceAI.summary()
        extra += "Cloud AI: " + if (AppGraph.brain.configured) (if (AppGraph.brain.allowed) "on (${AppGraph.brain.model})" else "switched off") else "not set up"
        extra += AppGraph.speech.report
        extra += "Hindi offline voice: ${AppGraph.speech.hindiOffline}; speaking Hindi now: ${AppGraph.speech.speaksHindi}"
        if (vm.stageMillis.isNotEmpty()) extra += "Last extraction (ms): " + vm.stageMillis.entries.joinToString { "${it.key} ${it.value}" }
        val steps = AppGraph.steps.lines()
        if (steps.isNotEmpty()) { extra += "Steps this session: ${steps.size}"; extra += steps.takeLast(40) }
        DiagnosticsReport.collect(context, extra)
    }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Diagnostics", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TwoLineButton("Copy", "") {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Sparsh Graph diagnostics", lines.joinToString("\n")))
            }
            TwoLineButton("Back", "", tag = "diag_back") { vm.go(Screen.HOME) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            lines.forEach { Text(it, fontSize = 13.sp, fontFamily = FontFamily.Monospace) }
        }
    }
}
