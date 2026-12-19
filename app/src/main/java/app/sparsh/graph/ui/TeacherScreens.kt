package app.sparsh.graph.ui

import app.sparsh.graph.core.scene.SceneState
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
import app.sparsh.graph.core.qa.normaliseDigits
import app.sparsh.graph.core.gate.ScaleGate
import app.sparsh.graph.core.qa.Phrases
import app.sparsh.graph.core.scene.AxisCal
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
    val fixProblem by vm.fixProblem.collectAsStateWithLifecycle()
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
            fixProblem?.let { Text(it, color = Warn, fontSize = 14.sp, modifier = Modifier.testTag("fix_problem")) }
            TwoLineButton("Cancel", "", Modifier.fillMaxWidth(), enabled = !busy, tag = "fix_cancel") {
                vm.go(if (vm.scene.value != null) Screen.TRACE else if (vm.retake.value != null) Screen.RETAKE else Screen.HOME)
            }
        }
    }
}

/**
 * A typed axis value. A comma is taken as a decimal point only when it is the only separator. "1,000" and
 * "1,00,000" are refused instead of being read as 1; "0,125" is a decimal because nothing can be thousands of 0.
 */
fun parseAxisValue(text: String): Double? {
    var t = normaliseDigits(text.trim())
    if (t.isEmpty()) return null
    if (',' in t) {
        if (t.count { it == ',' } != 1 || '.' in t) return null
        val before = t.substringBefore(',').trimStart('-', '+')
        val after = t.substringAfter(',')
        val wholeIsZero = before.isEmpty() || before.all { it == '0' }
        if (after.length == 3 && after.all { it.isDigit() } && !wholeIsZero) return null   // looks like thousands
        t = t.replace(',', '.')
    }
    return t.toDoubleOrNull()?.takeIf { it.isFinite() }
}

/** One mark on an axis: where it sits (working pixels along the axis) and the value typed for it. */
private class Mark(pos: Float, text: String) {
    var pos by mutableStateOf(pos)
    var text by mutableStateOf(text)
}

/** A value shown in a field: short, but never rounded so far that it changes. */
private fun fieldText(v: Float): String =
    v.toBigDecimal().setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/**
 * The teacher gives the value of two marks on each axis. The marks start on numbers the app read on the
 * paper, so the teacher types what is written there, not a value at some edge. Only after Confirm are
 * numbers ever spoken.
 */
@Composable
fun NumbersScreen(vm: SessionViewModel) {
    val photo by vm.photo.collectAsStateWithLifecycle()
    val scene by vm.scene.collectAsStateWithLifecycle()
    val proposal by vm.proposal.collectAsStateWithLifecycle()
    // Reading the axis numbers does not lock the screen: the teacher can type, or leave, while it runs.
    val busy by vm.readingTicks.collectAsStateWithLifecycle()
    val bmp = photo
    val s = scene
    if (bmp == null || s == null) { LaunchedEffect(Unit) { vm.go(Screen.HOME) }; return }
    val f = s.frame
    val box = f.plotPx
    val axesFound = f.xAxisYN != null && f.yAxisXN != null

    // Marks start a fifth of the way in from each end of the plot; the tick reader moves them onto numbers it read.
    val w = box.right - box.left
    val h = box.bottom - box.top
    // On a graph that is already confirmed they stand where the teacher left them, with the teacher's values.
    val kept = remember(box) { vm.confirmedMarks.takeIf { s.state == SceneState.VERIFIED } }
    fun startMark(i: Int, pos: Float) = if (kept == null) Mark(pos, "") else Mark(kept.places[i], kept.texts[i])
    val x1 = remember(box) { startMark(0, box.left + 0.2f * w) }
    val x2 = remember(box) { startMark(1, box.right - 0.2f * w) }
    val y1 = remember(box) { startMark(2, box.bottom - 0.2f * h) }      // y1 is the lower mark
    val y2 = remember(box) { startMark(3, box.top + 0.2f * h) }
    // A number written a little outside the yellow box is still a good place for a mark: the scale is carried
    // on from there. So marks are kept inside the photo, not inside the box, which would shift the scale.
    val maxCol = bmp.width * f.workScale
    val maxRow = bmp.height * f.workScale
    var moving by remember { mutableStateOf<String?>(null) }
    var placedByReader by remember(box) { mutableStateOf(kept != null) }

    LaunchedEffect(Unit) { if (proposal == null) vm.proposeTicks() }
    LaunchedEffect(proposal) {
        val p = proposal ?: return@LaunchedEffect
        if (placedByReader) return@LaunchedEffect
        placedByReader = true
        // A mark goes onto a number the reader found, because that is a place the teacher can read a value off.
        // The value itself is prefilled only when the numbers on that axis agree with each other.
        p.x?.takeIf { it.ticks.size >= 2 }?.let { fit ->
            val a = fit.ticks.first(); val b = fit.ticks.last()
            if (x1.text.isBlank() && x2.text.isBlank()) {
                x1.pos = a.cx.coerceIn(0f, maxCol); x2.pos = b.cx.coerceIn(0f, maxCol)
                if (fit.candidate) { x1.text = fieldText(a.value); x2.text = fieldText(b.value) }
            }
        }
        p.y?.takeIf { it.ticks.size >= 2 }?.let { fit ->
            val low = fit.ticks.last(); val high = fit.ticks.first()       // ticks are sorted by row, top first
            if (y1.text.isBlank() && y2.text.isBlank()) {
                y1.pos = low.cy.coerceIn(0f, maxRow); y2.pos = high.cy.coerceIn(0f, maxRow)
                if (fit.candidate) { y1.text = fieldText(low.value); y2.text = fieldText(high.value) }
            }
        }
    }

    val vx1 = parseAxisValue(x1.text); val vx2 = parseAxisValue(x2.text)
    val vy1 = parseAxisValue(y1.text); val vy2 = parseAxisValue(y2.text)
    // A mark on the 0 written in the corner stands for the place where the axes cross.
    val reach = ScaleGate.ZERO_REACH_FRAC * maxRow
    val crossCol = f.yAxisXN?.let { FrameMath.col(f, it) }
    val crossRow = f.xAxisYN?.let { FrameMath.row(f, it) }
    val px1 = ScaleGate.atCrossing(vx1, x1.pos, crossCol, reach, isX = true)
    val px2 = ScaleGate.atCrossing(vx2, x2.pos, crossCol, reach, isX = true)
    val py1 = ScaleGate.atCrossing(vy1, y1.pos, crossRow, reach, isX = false)
    val py2 = ScaleGate.atCrossing(vy2, y2.pos, crossRow, reach, isX = false)
    val xCal = if (vx1 != null && vx2 != null) ScaleGate.fromMarks(px1, vx1, px2, vx2, box.left, box.right) else null
    val yCal = if (vy1 != null && vy2 != null) ScaleGate.fromMarks(py1, vy1, py2, vy2, box.bottom, box.top) else null
    val problem = when {
        !axesFound -> "No axes were found on this photo, so numbers cannot be set. Use Fix axes first, or keep the shape only."
        listOf(x1, x2, y1, y2).any { it.text.isBlank() } -> "Type the number written at each of the four marks, or choose Shape only."
        vx1 == null || vx2 == null || vy1 == null || vy2 == null -> "The value marked in red is not a number."
        vx1 == vx2 -> "The two x marks need different values."
        vy1 == vy2 -> "The two y marks need different values."
        xCal == null -> "The two x marks are too close together. Move one of them."
        yCal == null -> "The two y marks are too close together. Move one of them."
        !ScaleGate.growsTheUsualWay(xCal) -> "x must grow to the right. Check which value belongs to which x mark."
        !ScaleGate.growsTheUsualWay(yCal) -> "y must grow upwards. Check which value belongs to which y mark."
        else -> null
    }
    // A second opinion: what the app read on the paper, when it read enough to form one.
    // Every number the app read is compared with what the typed scale says should be written there. This also
    // catches a scale that is not even (1, 10, 100) and a mark sitting on the wrong number.
    val oddX = if (problem != null || xCal == null) emptyList() else ScaleGate.mismatchedTicks(xCal, proposal?.x?.ticks.orEmpty(), box, true)
    val oddY = if (problem != null || yCal == null) emptyList() else ScaleGate.mismatchedTicks(yCal, proposal?.y?.ticks.orEmpty(), box, false)
    val odd = oddX + oddY
    val warn = odd.size >= 2 || ScaleGate.needsSecondLook(oddX, listOf(px1, px2), box, true) ||
        ScaleGate.needsSecondLook(oddY, listOf(py1, py2), box, false)
    // A warned scale needs a second, separate press. Any change to the values or marks asks again.
    var pressedOnce by remember(xCal, yCal) { mutableStateOf(false) }

    val d = LocalDensity.current
    val line = with(d) { 2.dp.toPx() }
    val badge = with(d) { 11.dp.toPx() }
    val measurer = rememberTextMeasurer()
    val xAxisRow = f.xAxisYN?.let { FrameMath.row(f, it) } ?: box.bottom
    val yAxisCol = f.yAxisXN?.let { FrameMath.col(f, it) } ?: box.left

    Row(Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight().testTag("numbers_canvas")) {
            PhotoCanvas(bmp, onTap = { p ->
                // A tap moves the chosen mark along its own axis. Photo pixels become working pixels.
                when (moving) {
                    "x1" -> x1.pos = (p.x * f.workScale).coerceIn(0f, maxCol)
                    "x2" -> x2.pos = (p.x * f.workScale).coerceIn(0f, maxCol)
                    "y1" -> y1.pos = (p.y * f.workScale).coerceIn(0f, maxRow)
                    "y2" -> y2.pos = (p.y * f.workScale).coerceIn(0f, maxRow)
                }
                moving = null
            }) { fit ->
                fun sx(col: Float) = fit.x(FrameMath.photoX(f, col))
                fun sy(row: Float) = fit.y(FrameMath.photoY(f, row))
                drawRect(Color.Black, Offset(sx(box.left), sy(box.top)), Size(sx(box.right) - sx(box.left), sy(box.bottom) - sy(box.top)), style = Stroke(line * 2.2f))
                drawRect(Sun, Offset(sx(box.left), sy(box.top)), Size(sx(box.right) - sx(box.left), sy(box.bottom) - sy(box.top)), style = Stroke(line))
                // Numbers the reader found: a ring where they agree, a square on the one that does not fit.
                val p = proposal
                listOfNotNull(p?.x, p?.y).forEach { axis ->
                    axis.ticks.forEachIndexed { i, tick ->
                        val c = Offset(sx(tick.cx), sy(tick.cy))
                        val r = badge * 0.8f
                        if (!axis.candidate && i == axis.worstTick) {
                            drawRect(Color.Black, c - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(line * 2.2f))
                            drawRect(Warn, c - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(line))
                        } else {
                            drawCircle(Color.Black, r, c, style = Stroke(line * 2.2f))
                            drawCircle(Sky, r, c, style = Stroke(line))
                        }
                    }
                }
                fun mark(name: String, at: Offset, from: Offset, to: Offset) {
                    val hot = moving == name
                    edgedLine(if (hot) Warn else Sun, from, to, line * 1.5f)
                    drawCircle(Color.Black, badge * 1.2f, at)
                    drawCircle(if (hot) Warn else Sun, badge, at)
                    val label = measurer.measure(name, TextStyle(color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    drawText(label, topLeft = at - Offset(label.size.width / 2f, label.size.height / 2f))
                }
                val reach = badge * 2.6f
                for ((name, m) in listOf("x1" to x1, "x2" to x2)) {
                    val on = Offset(sx(m.pos), sy(xAxisRow))
                    mark(name, on - Offset(0f, reach), on - Offset(0f, reach), on + Offset(0f, badge))
                }
                for ((name, m) in listOf("y1" to y1, "y2" to y2)) {
                    val on = Offset(sx(yAxisCol), sy(m.pos))
                    mark(name, on + Offset(reach, 0f), on + Offset(reach, 0f), on - Offset(badge, 0f))
                }
            }
        }
        Column(
            Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Check the numbers (teacher)", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            when {
                moving != null -> Text("Now tap the photo where mark $moving should be.", fontSize = 13.sp, color = Warn)
                busy -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp)); Text("Reading the numbers on the paper...", fontSize = 13.sp)
                }
                else -> Text(
                    "Type the number written on the paper at each yellow mark. If a mark is not on a number, " +
                        "choose it under Move, then tap the right place on the photo.",
                    fontSize = 13.sp)
            }
            @Composable
            fun field(name: String, m: Mark, tag: String, mod: Modifier, last: Boolean = false) {
                OutlinedTextField(
                    m.text, { m.text = it }, mod.testTag(tag), singleLine = true,
                    label = { Text("Value at $name") },
                    isError = m.text.isNotBlank() && parseAxisValue(m.text) == null,
                    // Text, not a number pad: number pads on some phones have no minus key.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = if (last) ImeAction.Done else ImeAction.Next))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                field("x1", x1, "field_x0", Modifier.weight(1f)); field("x2", x2, "field_x1", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                field("y1", y1, "field_y0", Modifier.weight(1f)); field("y2", y2, "field_y1", Modifier.weight(1f), last = true)
            }
            // Moving a mark is two deliberate steps, so a stray touch on the photo cannot change the scale.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Move:", fontSize = 13.sp)
                for (name in listOf("x1", "x2", "y1", "y2")) {
                    TwoLineButton(name, "", Modifier.weight(1f), enabled = !busy, armed = moving == name, tag = "move_$name") {
                        moving = if (moving == name) null else name
                    }
                }
            }
            // One line that is always there, so the layout does not jump while typing.
            val summary = problem ?: run {
                val xs = xCal!!; val ys = yCal!!
                val xr = xs.valueAt1 - xs.valueAt0; val yr = ys.valueAt1 - ys.valueAt0
                "The student will hear numbers on this scale. Across the yellow box: x from ${Phrases.number(xs.valueAt0, xr)} to " +
                    "${Phrases.number(xs.valueAt1, xr)}, y from ${Phrases.number(ys.valueAt0, yr)} to ${Phrases.number(ys.valueAt1, yr)}."
            }
            Text(summary, fontSize = 13.sp, color = if (problem != null) Warn else Color.White, modifier = Modifier.testTag("numbers_summary"))
            if (warn) Text(
                "This does not match what the app read on the paper: " +
                    odd.take(4).joinToString(", ") { fieldText(it.value) } +
                    ". Check the marks and values. An axis with uneven steps cannot be used: choose Shape only.",
                fontSize = 13.sp, color = Warn, modifier = Modifier.testTag("numbers_warning"))
            TwoLineButton(if (warn && pressedOnce) "Confirm anyway" else "Confirm these numbers", "ये संख्याएँ सही हैं", Modifier.fillMaxWidth(), enabled = problem == null,
                strong = true, tag = "numbers_confirm") {
                if (warn && !pressedOnce) pressedOnce = true
                else {
                    val four = listOf(x1, x2, y1, y2)
                    vm.confirmNumbers(xCal!!.valueAt0, xCal.valueAt1, yCal!!.valueAt0, yCal.valueAt1,
                        SessionViewModel.ConfirmedMarks(four.map { it.pos }, four.map { it.text }))
                }
            }
            TwoLineButton("Shape only, no numbers", "केवल आकार", Modifier.fillMaxWidth(), tag = "numbers_shape_only") { vm.keepShapeOnly() }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TwoLineButton("Fix axes", "अक्ष बताइए", Modifier.weight(1f), tag = "numbers_fix_axes") { vm.go(Screen.FIX_AXES) }
                TwoLineButton("Back", "वापस", Modifier.weight(1f), tag = "numbers_back") { vm.go(Screen.TRACE) }
            }
        }
    }
}
