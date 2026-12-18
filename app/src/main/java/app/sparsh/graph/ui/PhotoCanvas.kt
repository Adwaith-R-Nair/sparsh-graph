package app.sparsh.graph.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.min

/** How a photo is placed on screen: screen = photo * scale + offset. */
class Fit(val scale: Float, val dx: Float, val dy: Float) {
    fun x(photoX: Float) = photoX * scale + dx
    fun y(photoY: Float) = photoY * scale + dy
}

private fun fit(bmp: Bitmap, w: Float, h: Float): Fit {
    val s = min(w / bmp.width, h / bmp.height)
    return Fit(s, (w - bmp.width * s) / 2f, (h - bmp.height * s) / 2f)
}

/** Shows a photo fitted inside the box, with drawing on top and taps reported in photo pixels. */
@Composable
fun PhotoCanvas(
    bmp: Bitmap, modifier: Modifier = Modifier,
    onTap: ((Offset) -> Unit)? = null,
    overlay: DrawScope.(Fit) -> Unit = {}) {
    val image = remember(bmp) { bmp.asImageBitmap() }
    Canvas(
        modifier.fillMaxSize().pointerInput(bmp, onTap) {
            if (onTap != null) detectTapGestures { o ->
                val f = fit(bmp, size.width.toFloat(), size.height.toFloat())
                val px = (o.x - f.dx) / f.scale
                val py = (o.y - f.dy) / f.scale
                if (px >= 0f && py >= 0f && px <= bmp.width && py <= bmp.height) onTap(Offset(px, py))
            }
        }) {
        val f = fit(bmp, size.width, size.height)
        drawImage(
            image,
            dstOffset = IntOffset(f.dx.toInt(), f.dy.toInt()),
            dstSize = IntSize((bmp.width * f.scale).toInt(), (bmp.height * f.scale).toInt()))
        overlay(f)
    }
}
