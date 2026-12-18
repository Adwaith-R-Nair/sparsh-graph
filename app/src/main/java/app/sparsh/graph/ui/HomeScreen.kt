package app.sparsh.graph.ui

import android.content.ActivityNotFoundException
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

@Composable
fun HomeScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val speechProblem by AppGraph.speech.problem.collectAsStateWithLifecycle()
    val tapToHear by vm.tapToHear.collectAsStateWithLifecycle()
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = cameraUri
        if (ok && u != null) vm.loadUri(u)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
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
            TwoLineButton("Take a photo", "फ़ोटो लीजिए", Modifier.fillMaxWidth(), enabled = !busy, strong = true, tag = "home_camera") {
                val u = PhotoLoader.newCameraUri(context)
                cameraUri = u
                try { camera.launch(u) } catch (e: ActivityNotFoundException) {
                    vm.notice("No camera app was found. Use the gallery or a sample.")
                }
            }
            TwoLineButton("Choose from gallery", "गैलरी से चुनिए", Modifier.fillMaxWidth(), enabled = !busy, tag = "home_gallery") {
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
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
