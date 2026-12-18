package app.sparsh.graph.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.core.gate.ScaleGate
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.scene.FrameMath
import app.sparsh.graph.vision.AxesHint

/** Three taps on the photo: where the axes meet, the right end of the x axis, the top end of the y axis. */
@Composable
fun FixAxesScreen(vm: SessionViewModel) {
    val photo by vm.photo.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val taps = remember { mutableStateListOf<Offset>() }
    val bmp = photo
    if (bmp == null) { LaunchedEffect(Unit) { vm.go(Screen.HOME) }; return }
    val steps = listOf(
        "Tap 1: the point where the two axes meet.",
        "Tap 2: the right end of the x axis.",
        "Tap 3: the top end of the y axis.",
        "Reading the curve again...")
    Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            PhotoCanvas(bmp, onTap = { p ->
                if (taps.size < 3 && !busy) {
                    taps += p
                    if (taps.size == 3) {
                        vm.log("teacher", "tapped the axes on the photo")
                        vm.fixAxes(AxesHint(taps[0].x, taps[0].y, taps[1].x, taps[1].y, taps[2].x, taps[2].y))
                    }
                }
            }) { f ->
                if (taps.size >= 2) drawLine(Sun, Offset(f.x(taps[0].x), f.y(taps[0].y)), Offset(f.x(taps[1].x), f.y(taps[1].y)), 5f)
                if (taps.size >= 3) drawLine(Sun, Offset(f.x(taps[0].x), f.y(taps[0].y)), Offset(f.x(taps[2].x), f.y(taps[2].y)), 5f)
                taps.forEach { t ->
                    drawCircle(Color.Black, 16f, Offset(f.x(t.x), f.y(t.y)))
                    drawCircle(Sun, 11f, Offset(f.x(t.x), f.y(t.y)))
                }
            }
        }
        Column(Modifier.width(230.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Fix axes (teacher)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(steps[taps.size.coerceAtMost(3)], fontSize = 16.sp)
            if (busy) CircularProgressIndicator(Modifier.size(28.dp))
            TwoLineButton("Undo last tap", "", Modifier.fillMaxWidth(), enabled = taps.isNotEmpty() && !busy) { taps.removeAt(taps.lastIndex) }
            TwoLineButton("Cancel", "", Modifier.fillMaxWidth(), enabled = !busy) {
                vm.go(if (vm.scene.value != null) Screen.TRACE else Screen.HOME)
            }
        }
    }
}

/** The teacher checks or types the axis values. Only after Confirm are numbers ever spoken. */
@Composable
fun NumbersScreen(vm: SessionViewModel) {
    val photo by vm.photo.collectAsStateWithLifecycle()
    val scene by vm.scene.collectAsStateWithLifecycle()
    val proposal by vm.proposal.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val reason by vm.gateReason.collectAsStateWithLifecycle()
    val bmp = photo
    val s = scene
    if (bmp == null || s == null) { LaunchedEffect(Unit) { vm.go(Screen.HOME) }; return }
    val f = s.frame
    var x0 by remember { mutableStateOf(f.xAxis?.valueAt0?.let { Phrases.number(it, 1.0) } ?: "") }
    var x1 by remember { mutableStateOf(f.xAxis?.valueAt1?.let { Phrases.number(it, 1.0) } ?: "") }
    var y0 by remember { mutableStateOf(f.yAxis?.valueAt0?.let { Phrases.number(it, 1.0) } ?: "") }
    var y1 by remember { mutableStateOf(f.yAxis?.valueAt1?.let { Phrases.number(it, 1.0) } ?: "") }

    LaunchedEffect(Unit) { if (proposal == null) vm.proposeTicks() }
    LaunchedEffect(proposal) {
        val p = proposal ?: return@LaunchedEffect
        p.x?.takeIf { it.candidate }?.let { fit ->
            val cal = ScaleGate.propose(fit, f.plotPx, isX = true)
            if (x0.isEmpty() && x1.isEmpty()) { x0 = Phrases.number(cal.valueAt0, 1.0); x1 = Phrases.number(cal.valueAt1, 1.0) }
        }
        p.y?.takeIf { it.candidate }?.let { fit ->
            val cal = ScaleGate.propose(fit, f.plotPx, isX = false)
            if (y0.isEmpty() && y1.isEmpty()) { y0 = Phrases.number(cal.valueAt0, 1.0); y1 = Phrases.number(cal.valueAt1, 1.0) }
        }
    }
    // Some keyboards type a comma for the decimal point, or a long dash for minus.
    fun num(t: String) = t.trim().replace(',', '.').replace('\u2212', '-').toDoubleOrNull()?.takeIf { it.isFinite() }
    val vx0 = num(x0); val vx1 = num(x1)
    val vy0 = num(y0); val vy1 = num(y1)
    val valid = vx0 != null && vx1 != null && vy0 != null && vy1 != null && vx0 != vx1 && vy0 != vy1

    Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            PhotoCanvas(bmp) { fit ->
                val l = fit.x(FrameMath.photoX(f, f.plotPx.left)); val r = fit.x(FrameMath.photoX(f, f.plotPx.right))
                val t = fit.y(FrameMath.photoY(f, f.plotPx.top)); val b = fit.y(FrameMath.photoY(f, f.plotPx.bottom))
                drawRect(Sun, Offset(l, t), Size(r - l, b - t), style = Stroke(4f))
                val p = proposal
                listOfNotNull(p?.x, p?.y).forEach { axis ->
                    axis.ticks.forEachIndexed { i, tick ->
                        val c = Offset(fit.x(FrameMath.photoX(f, tick.cx)), fit.y(FrameMath.photoY(f, tick.cy)))
                        val bad = !axis.candidate && i == axis.worstTick
                        drawCircle(if (bad) Warn else Sky, 18f, c, style = Stroke(4f))
                    }
                }
            }
        }
        Column(
            Modifier.width(300.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Check the numbers (teacher)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("The yellow box is the plot. Type the axis values at its edges. Numbers are spoken to the student only after you confirm.", fontSize = 13.sp)
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp)); Text("Reading the axis numbers...", fontSize = 13.sp)
            } else if (proposal != null && (proposal?.x?.candidate != true || proposal?.y?.candidate != true)) {
                Text("Not read reliably: ${reason.en}. Please type the values.", fontSize = 13.sp, color = Warn)
            }
            val numbers = KeyboardOptions(keyboardType = KeyboardType.Text)   // number pads on some phones have no minus key
            if (!valid && listOf(x0, x1, y0, y1).all { it.isNotBlank() }) {
                Text("Each value must be a number, and the two ends of an axis must differ.", fontSize = 13.sp, color = Warn)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(x0, { x0 = it }, Modifier.weight(1f), label = { Text("x at left edge") }, singleLine = true, keyboardOptions = numbers)
                OutlinedTextField(x1, { x1 = it }, Modifier.weight(1f), label = { Text("x at right edge") }, singleLine = true, keyboardOptions = numbers)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(y0, { y0 = it }, Modifier.weight(1f), label = { Text("y at bottom") }, singleLine = true, keyboardOptions = numbers)
                OutlinedTextField(y1, { y1 = it }, Modifier.weight(1f), label = { Text("y at top") }, singleLine = true, keyboardOptions = numbers)
            }
            TwoLineButton("Confirm numbers", "संख्याएँ सही हैं", Modifier.fillMaxWidth(), enabled = valid && !busy, strong = true) {
                vm.confirmNumbers(vx0!!, vx1!!, vy0!!, vy1!!)
            }
            TwoLineButton("Shape only, no numbers", "केवल आकार", Modifier.fillMaxWidth(), enabled = !busy) { vm.keepShapeOnly() }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TwoLineButton("Fix axes", "", Modifier.weight(1f), enabled = !busy) { vm.go(Screen.FIX_AXES) }
                TwoLineButton("Back", "", Modifier.weight(1f), enabled = !busy) { vm.go(Screen.TRACE) }
            }
        }
    }
}
