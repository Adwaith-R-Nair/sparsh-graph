package app.sparsh.graph.ui

import android.content.Intent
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparsh.graph.ProgressStore
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.core.log.Progress

/** For the teacher: what the student practised, how often they found it, how fast. Shared as a table. */
@Composable
fun ProgressScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    var attempts by remember { mutableStateOf(ProgressStore.all()) }
    var name by remember { mutableStateOf(ProgressStore.student) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "progress_back") { vm.go(Screen.SETTINGS) }
            Text(L("Progress report", "प्रगति रिपोर्ट"), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
        }
        Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = name, onValueChange = { name = it; ProgressStore.student = it }, singleLine = true,
                label = { Text(L("Student's name on this phone", "इस फ़ोन पर विद्यार्थी का नाम")) }, modifier = Modifier.fillMaxWidth().testTag("progress_student"))
            val sums = Progress.summarise(attempts)
            if (sums.isEmpty()) Text(L("No practice yet. Open Practice, trace a graph or a diagram, and press Quiz me.", "अभी कोई अभ्यास नहीं।"),
                fontSize = 16.sp, lineHeight = 22.sp, color = Dust)
            sums.forEach { s ->
                val shape = RoundedCornerShape(14.dp)
                Column(Modifier.fillMaxWidth().clip(shape).background(Panel).border(1.dp, LineQuiet, shape).padding(14.dp)) {
                    Text(s.activity, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Chalk)
                    Text(L("Found ${s.correct} of ${s.tasks} · first try ${s.correctFirstTry} · ${s.avgSeconds} s average",
                        "${s.tasks} में से ${s.correct} मिले · पहली बार में ${s.correctFirstTry} · औसत ${s.avgSeconds} सेकंड"), fontSize = 15.sp, color = Dust)
                }
            }
            Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TwoLineButton("Share report", "रिपोर्ट भेजिए", Modifier.weight(1f).fillMaxHeight(), strong = true, tag = "progress_share", enabled = attempts.isNotEmpty()) {
                    val text = "Sparsh practice report: $name\n\n" + sums.joinToString("\n") { Progress.sentence(it) } + "\n\n" + Progress.csv(attempts)
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Sparsh practice report: $name").putExtra(Intent.EXTRA_TEXT, text), "Share report"))
                }
                TwoLineButton("Clear", "मिटाइए", Modifier.weight(1f).fillMaxHeight(), tag = "progress_clear", enabled = attempts.isNotEmpty()) {
                    ProgressStore.clear(); attempts = emptyList()
                }
            }
        }
    }
}
