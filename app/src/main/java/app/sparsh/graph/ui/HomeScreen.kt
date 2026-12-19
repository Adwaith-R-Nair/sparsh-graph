package app.sparsh.graph.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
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
private class TakePictureWithGrant : ActivityResultContracts.TakePicture() {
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

    Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Sparsh Graph", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("A teacher photographs a hand-drawn graph. A student traces it with one finger.", fontSize = 15.sp)
            TwoLineButton("Take a photo", "फ़ोटो लीजिए", Modifier.fillMaxWidth(), enabled = !busy && !launching, strong = true, tag = "home_camera") {
                val u = PhotoLoader.newCameraUri(context)
                cameraUri = u
                launching = true
                try { camera.launch(u) } catch (e: ActivityNotFoundException) {
                    launching = false
                    vm.discard(u)
                    vm.notice("No camera app was found. Use the gallery or a sample.")
                }
            }
            TwoLineButton("Choose from gallery", "गैलरी से चुनिए", Modifier.fillMaxWidth(), enabled = !busy && !launching, tag = "home_gallery") {
                launching = true
                try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                catch (e: ActivityNotFoundException) { launching = false; vm.notice("No photo picker was found on this phone.") }
            }
            // A graph left by mistake, perhaps with numbers a teacher has confirmed, must not need a new photo.
            if (openGraph != null && !busy) TwoLineButton(
                "Back to the last graph", "पिछले ग्राफ़ पर वापस", Modifier.fillMaxWidth(), tag = "home_last_graph") { vm.go(Screen.TRACE) }
            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                    Text("Reading the photo...", fontSize = 16.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            notice?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
            speechProblem?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
            Text("Works fully offline. Best with a dark marker on plain paper, photographed square-on.", fontSize = 13.sp)
            TwoLineButton(
                if (tapToHear) "Student buttons: tap once to hear, again to use" else "Student buttons: one tap (for a sighted presenter)",
                "", Modifier.fillMaxWidth(), tag = "toggle_tap_to_hear") { vm.tapToHear.value = !tapToHear }
            if (hindiFound) TwoLineButton(
                if (englishSpeech) "Answers are spoken in English" else "Answers are spoken in Hindi",
                if (englishSpeech) "हिंदी के लिए दबाइए" else "Press for English",
                Modifier.fillMaxWidth(), tag = "toggle_speech_language") {
                AppGraph.speech.preferEnglish = !englishSpeech
                AppGraph.speech.speak("अब उत्तर हिंदी में बोले जाएँगे।", "Answers will now be spoken in English.")
            }
            TextButton(onClick = { vm.go(Screen.DIAGNOSTICS) }, modifier = Modifier.testTag("home_diagnostics")) { Text("Diagnostics", color = Sky) }
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (samples.isNotEmpty()) {
                Text("Test drawings (computer made, not real photos)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                samples.forEach { name ->
                    val title = name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trimStart('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', ' ')
                        .replaceFirstChar { it.uppercase() }
                    TwoLineButton(title, "", Modifier.fillMaxWidth(), enabled = !busy, tag = "sample_$name") { vm.loadSample(name) }
                }
            }
            Text("Practice shapes (built in, not photos)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            fakes.forEachIndexed { i, scene ->
                TwoLineButton(scene.title?.text ?: "Shape", "", Modifier.fillMaxWidth(), enabled = !busy, tag = "fake_$i") { vm.openFake(scene) }
            }
        }
    }
}
