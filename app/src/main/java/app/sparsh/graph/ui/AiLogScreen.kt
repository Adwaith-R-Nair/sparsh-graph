package app.sparsh.graph.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.ai.OnDeviceAI
import app.sparsh.graph.core.log.AiTrace

/**
 * "How the AI decided": every spoken request this session, which AI answered, how fast, what it chose, and what the
 * app refused. Shows that the AI only picks from the app's own actions and that the app checks every answer.
 */
@Composable
fun AiLogScreen(vm: SessionViewModel) {
    val decisions = remember { AiTrace.decisions(AppGraph.steps.all()).reversed() }
    val t = remember { AiTrace.totals(decisions) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "ailog_back") { vm.go(Screen.SETTINGS) }
            Text(L("How the AI decided", "AI ने कैसे तय किया"), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
        }
        Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(OnDeviceAI.summary(), fontSize = 14.sp, lineHeight = 20.sp, color = Dust)
            val shape = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth().clip(shape).background(Panel).border(1.dp, LineQuiet, shape).padding(14.dp)) {
                Text(L("This session", "इस सत्र में"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Chalk)
                Text("${t.requests} requests · on this phone ${t.onDevice} · cloud ${t.cloud} · app rules ${t.rules}", fontSize = 16.sp, color = Chalk)
                Text("Refused or not understood: ${t.refused} · median time ${t.medianMs?.let { "${it} ms" } ?: "-"}", fontSize = 16.sp, color = Dust)
                Text("The AI may only choose one of the app's actions or explain from facts the app worked out; the app refuses unknown actions and any number not in those facts.",
                    fontSize = 13.sp, lineHeight = 18.sp, color = Dust, modifier = Modifier.padding(top = 6.dp))
            }
            if (decisions.isEmpty()) Text(L("No spoken requests yet. Ask a question on a graph, a diagram or a page.", "अभी कोई सवाल नहीं पूछा गया।"), fontSize = 16.sp, color = Dust)
            decisions.forEach { d ->
                Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, if (d.refused) Warn else LineQuiet, shape).padding(12.dp)) {
                    Text("“${d.heard}”", fontSize = 16.sp, color = Chalk, fontWeight = FontWeight.Bold)
                    Text("${when (d.who) { "on-device" -> "On this phone"; "cloud" -> "Cloud"; else -> "App rules" }} · ${d.choice}" + (d.ms?.let { " · $it ms" } ?: ""),
                        fontSize = 14.sp, color = if (d.refused) Warn else Dust)
                }
            }
        }
    }
}
