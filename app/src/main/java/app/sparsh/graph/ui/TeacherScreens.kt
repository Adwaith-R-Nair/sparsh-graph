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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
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

/** Lines and marks over a photo get a black edge first, so they show on white paper and on a dark board. */
private fun DrawScope.edgedLine(c: Color, a: Offset, b: Offset, w: Float) {
    drawLine(Color.Black, a, b, w * 2.2f)
    drawLine(c, a, b, w)
}

/**
 * Why three taps cannot be a pair of axes, or null when they are sensible: the corner where the axes
 * cross, then the right end of the x axis, then the top end of the y axis. Photo pixels, y down.
 */
fun axisTapsProblem(taps: List<Offset>, w: Int, h: Int): String? {
    if (taps.size < 3) return null
    val (o, x, y) = taps
    return when {
        x.x < o.x + 0.1f * w -> "Tap 2 must be well to the right of tap 1."
        kotlin.math.abs(x.y - o.y) > 0.1f * h -> "Tap 2 must be level with tap 1, at the end of the x axis."
        y.y > o.y - 0.1f * h -> "Tap 3 must be well above tap 1."
        kotlin.math.abs(y.x - o.x) > 0.1f * w -> "Tap 3 must be straight above tap 1, at the end of the y axis."
        else -> null
    }
}

/** Three taps on the photo: where the axes cross, the right end of the x axis, the top end of the y axis. */
@Composable
fun FixAxesScreen(vm: SessionViewModel) {
    val photo by vm.photo.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val taps = remember { mutableStateListOf<Offset>() }
    val bmp = photo
    if (bmp == null) { LaunchedEffect(Unit) { vm.go(Screen.HOME) }; return }
    val steps = listOf(
        "Tap 1: where the x axis and the y axis cross.",
        "Tap 2: the right end of the x axis line.",
        "Tap 3: the top end of the y axis line.",
        "Check the three points, then press Use these points.")
    val problem = axisTapsProblem(taps, bmp.width, bmp.height)
    val measurer = rememberTextMeasurer()
    val d = LocalDensity.current
    val dot = with(d) { 9.dp.toPx() }
    val line = with(d) { 3.dp.toPx() }
    Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight().testTag("fix_canvas")) {
            PhotoCanvas(bmp, onTap = { p -> if (taps.size < 3 && !busy) taps += p }) { f ->
                fun at(i: Int) = Offset(f.x(taps[i].x), f.y(taps[i].y))
                if (taps.size >= 2) edgedLine(Sun, at(0), at(1), line)
                if (taps.size >= 3) edgedLine(Sun, at(0), at(2), line)
                taps.forEachIndexed { i, _ ->
                    drawCircle(Color.Black, dot * 1.35f, at(i))
                    drawCircle(Sun, dot, at(i))
                    val label = measurer.measure((i + 1).toString(), TextStyle(color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                    drawText(label, topLeft = at(i) - Offset(label.size.width / 2f, label.size.height / 2f))
                }
            }
        }
        Column(Modifier.width(250.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Fix axes (teacher)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(if (busy) "Reading the curve again..." else steps[taps.size.coerceAtMost(3)], fontSize = 16.sp)
            problem?.let { Text(it, fontSize = 14.sp, color = Warn) }
            if (busy) CircularProgressIndicator(Modifier.size(28.dp))
            TwoLineButton("Use these points", "", Modifier.fillMaxWidth(), enabled = taps.size == 3 && problem == null && !busy,
                strong = true, tag = "fix_use_points") {
                vm.log("teacher", "tapped the axes on the photo")
                vm.fixAxes(AxesHint(taps[0].x, taps[0].y, taps[1].x, taps[1].y, taps[2].x, taps[2].y))
            }
            TwoLineButton("Undo last tap", "", Modifier.fillMaxWidth(), enabled = taps.isNotEmpty() && !busy, tag = "fix_undo") { taps.removeAt(taps.lastIndex) }
            TwoLineButton("Cancel", "", Modifier.fillMaxWidth(), enabled = !busy, tag = "fix_cancel") {
                vm.go(if (vm.scene.value != null) Screen.TRACE else Screen.HOME)
            }
        }
    }
}

/**
 * A typed axis value. A comma is taken as a decimal point only when it is the only separator; "1,000" and
 * "1,00,000" are refused instead of being read as 1.
 */
fun parseAxisValue(text: String): Double? {
    var t = text.trim().replace('\u2212', '-')
    if (t.isEmpty()) return null
    if (',' in t) {
        if (t.count { it == ',' } != 1 || '.' in t) return null
        val after = t.substringAfter(',')
        if (after.length == 3 && after.all { it.isDigit() }) return null   // looks like a thousands separator
        t = t.replace(',', '.')
    }
    return t.toDoubleOrNull()?.takeIf { it.isFinite() }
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
    // Show a value with the precision its own axis needs, so a prefilled 0.125 is not shown as 0.13.
    fun show(v: Double, other: Double): String {
        val span = kotlin.math.abs(other - v)
        return if (span >= 2.0) Phrases.number(v, span) else v.toBigDecimal().setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }
    var x0 by remember { mutableStateOf(f.xAxis?.let { show(it.valueAt0, it.valueAt1) } ?: "") }
    var x1 by remember { mutableStateOf(f.xAxis?.let { show(it.valueAt1, it.valueAt0) } ?: "") }
    var y0 by remember { mutableStateOf(f.yAxis?.let { show(it.valueAt0, it.valueAt1) } ?: "") }
    var y1 by remember { mutableStateOf(f.yAxis?.let { show(it.valueAt1, it.valueAt0) } ?: "") }

    LaunchedEffect(Unit) { if (proposal == null) vm.proposeTicks() }
    LaunchedEffect(proposal) {
        val p = proposal ?: return@LaunchedEffect
        p.x?.takeIf { it.candidate }?.let { fit ->
            val cal = ScaleGate.propose(fit, f.plotPx, isX = true)
            if (x0.isEmpty() && x1.isEmpty()) { x0 = show(cal.valueAt0, cal.valueAt1); x1 = show(cal.valueAt1, cal.valueAt0) }
        }
        p.y?.takeIf { it.candidate }?.let { fit ->
            val cal = ScaleGate.propose(fit, f.plotPx, isX = false)
            if (y0.isEmpty() && y1.isEmpty()) { y0 = show(cal.valueAt0, cal.valueAt1); y1 = show(cal.valueAt1, cal.valueAt0) }
        }
    }
    val vx0 = parseAxisValue(x0); val vx1 = parseAxisValue(x1)
    val vy0 = parseAxisValue(y0); val vy1 = parseAxisValue(y1)
    val problem = when {
        listOf(x0, x1, y0, y1).any { it.isBlank() } -> "Fill in all four values, or choose Shape only."
        vx0 == null || vx1 == null || vy0 == null || vy1 == null -> "The value marked in red is not a number."
        vx0 == vx1 -> "The two x values must be different."
        vy0 == vy1 -> "The two y values must be different."
        else -> null
    }
    val d = LocalDensity.current
    val line = with(d) { 2.dp.toPx() }
    val mark = with(d) { 8.dp.toPx() }

    Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            PhotoCanvas(bmp) { fit ->
                val l = fit.x(FrameMath.photoX(f, f.plotPx.left)); val r = fit.x(FrameMath.photoX(f, f.plotPx.right))
                val t = fit.y(FrameMath.photoY(f, f.plotPx.top)); val b = fit.y(FrameMath.photoY(f, f.plotPx.bottom))
                drawRect(Color.Black, Offset(l, t), Size(r - l, b - t), style = Stroke(line * 2.2f))
                drawRect(Sun, Offset(l, t), Size(r - l, b - t), style = Stroke(line))
                val p = proposal
                listOfNotNull(p?.x, p?.y).forEach { axis ->
                    axis.ticks.forEachIndexed { i, tick ->
                        val c = Offset(fit.x(FrameMath.photoX(f, tick.cx)), fit.y(FrameMath.photoY(f, tick.cy)))
                        val bad = !axis.candidate && i == axis.worstTick
                        if (bad) {
                            // A doubtful tick is a square, not only another colour.
                            val box = Rect(c - Offset(mark, mark), c + Offset(mark, mark))
                            drawRect(Color.Black, box.topLeft, box.size, style = Stroke(line * 2.2f))
                            drawRect(Warn, box.topLeft, box.size, style = Stroke(line))
                        } else {
                            drawCircle(Color.Black, mark, c, style = Stroke(line * 2.2f))
                            drawCircle(Sky, mark, c, style = Stroke(line))
                        }
                    }
                }
            }
        }
        Column(
            Modifier.width(310.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Check the numbers (teacher)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("The yellow box is the plot. Type the axis value at each edge of the yellow box, not the first and last numbers written on the paper.", fontSize = 13.sp)
            if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp)); Text("Reading the axis numbers...", fontSize = 13.sp)
            } else if (proposal != null && (proposal?.x?.candidate != true || proposal?.y?.candidate != true)) {
                Text("Not read reliably: ${reason.en}. Please type the values.", fontSize = 13.sp, color = Warn)
            } else if (proposal != null) {
                Text("These values were read from the photo by the app. Check them against the paper before confirming.", fontSize = 13.sp, color = Sun)
            }
            @Composable
            fun field(value: String, set: (String) -> Unit, label: String, tag: String, m: Modifier, last: Boolean = false) {
                OutlinedTextField(
                    value, set, m.testTag(tag), label = { Text(label) }, singleLine = true,
                    isError = value.isNotBlank() && parseAxisValue(value) == null,
                    // Text, not a number pad: number pads on some phones have no minus key.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = if (last) ImeAction.Done else ImeAction.Next))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                field(x0, { x0 = it }, "x at left edge", "field_x0", Modifier.weight(1f))
                field(x1, { x1 = it }, "x at right edge", "field_x1", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                field(y0, { y0 = it }, "y at bottom edge", "field_y0", Modifier.weight(1f))
                field(y1, { y1 = it }, "y at top edge", "field_y1", Modifier.weight(1f), last = true)
            }
            // One line that is always there, so the layout does not jump while typing.
            Text(
                problem ?: "The student will hear numbers on this scale: x from ${x0.trim()} to ${x1.trim()}, y from ${y0.trim()} to ${y1.trim()}.",
                fontSize = 13.sp, color = if (problem != null) Warn else Color.White, modifier = Modifier.testTag("numbers_summary"))
            TwoLineButton("Confirm these numbers", "ये संख्याएँ सही हैं", Modifier.fillMaxWidth(), enabled = problem == null && !busy,
                strong = true, tag = "numbers_confirm") {
                vm.confirmNumbers(vx0!!, vx1!!, vy0!!, vy1!!)
            }
            TwoLineButton("Shape only, no numbers", "केवल आकार", Modifier.fillMaxWidth(), enabled = !busy, tag = "numbers_shape_only") { vm.keepShapeOnly() }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TwoLineButton("Fix axes", "", Modifier.weight(1f), enabled = !busy, tag = "numbers_fix_axes") { vm.go(Screen.FIX_AXES) }
                TwoLineButton("Back", "", Modifier.weight(1f), enabled = !busy, tag = "numbers_back") { vm.go(Screen.TRACE) }
            }
        }
    }
}
