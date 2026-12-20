package app.sparsh.graph.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The few icons the app needs, drawn with plain strokes so no icon library is added to the APK. */
enum class GlyphKind { DIAGRAM, EYE, CAMERA, PHOTO, LEARN, MIC, STOP, GUIDE, DESCRIBE, MORE, BACK, CHEVRON, SETTINGS, TEACHER, PLAY, FIND, PAGE }

/** One icon. Decorative: screen readers hear the button's name instead. */
@Composable
fun Glyph(kind: GlyphKind, color: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val w = this.size.width
        val st = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * w, y * w)
        // Offset is a value class and cannot be a vararg type, so the points arrive boxed.
        fun line(vararg pts: Any) {
            val path = Path()
            pts.forEachIndexed { i, a -> val o = a as Offset; if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
            drawPath(path, color, style = st)
        }
        fun DrawScope.box(x: Float, y: Float, bw: Float, bh: Float, r: Float, fill: Boolean = false) =
            drawRoundRect(color, p(x, y), Size(bw * w, bh * w), CornerRadius(r * w), style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else st)
        when (kind) {
            GlyphKind.DIAGRAM -> {
                // A labelled figure: a shape with a leader line out to a label.
                drawCircle(color, w * 0.26f, p(0.36f, 0.56f), style = st)
                drawCircle(color, w * 0.08f, p(0.36f, 0.56f))
                line(p(0.5f, 0.42f), p(0.72f, 0.24f), p(0.92f, 0.24f))
            }
            GlyphKind.EYE -> {
                line(p(0.06f, 0.5f), p(0.2f, 0.34f), p(0.35f, 0.25f), p(0.5f, 0.22f), p(0.65f, 0.25f), p(0.8f, 0.34f), p(0.94f, 0.5f), p(0.8f, 0.66f), p(0.65f, 0.75f), p(0.5f, 0.78f), p(0.35f, 0.75f), p(0.2f, 0.66f), p(0.06f, 0.5f))
                drawCircle(color, w * 0.13f, p(0.5f, 0.5f), style = st)
            }
            GlyphKind.FIND -> { drawCircle(color, w * 0.24f, p(0.42f, 0.42f), style = st); line(p(0.6f, 0.6f), p(0.88f, 0.88f)) }
            GlyphKind.PAGE -> { box(0.2f, 0.1f, 0.6f, 0.8f, 0.06f); line(p(0.32f, 0.32f), p(0.68f, 0.32f)); line(p(0.32f, 0.5f), p(0.68f, 0.5f)); line(p(0.32f, 0.68f), p(0.56f, 0.68f)) }
            GlyphKind.CAMERA -> { box(0.1f, 0.3f, 0.8f, 0.55f, 0.1f); line(p(0.35f, 0.3f), p(0.42f, 0.18f), p(0.58f, 0.18f), p(0.65f, 0.3f)); drawCircle(color, w * 0.15f, p(0.5f, 0.57f), style = st) }
            GlyphKind.PHOTO -> { box(0.12f, 0.18f, 0.76f, 0.64f, 0.08f); line(p(0.2f, 0.72f), p(0.4f, 0.48f), p(0.55f, 0.64f), p(0.65f, 0.54f), p(0.8f, 0.72f)); drawCircle(color, w * 0.06f, p(0.66f, 0.34f)) }
            GlyphKind.LEARN -> { line(p(0.08f, 0.72f), p(0.3f, 0.4f), p(0.5f, 0.62f), p(0.72f, 0.28f), p(0.92f, 0.5f)); drawCircle(color, w * 0.12f, p(0.72f, 0.28f), style = st) }
            GlyphKind.MIC -> { box(0.36f, 0.1f, 0.28f, 0.48f, 0.14f); line(p(0.22f, 0.44f), p(0.24f, 0.54f), p(0.34f, 0.66f), p(0.5f, 0.7f), p(0.66f, 0.66f), p(0.76f, 0.54f), p(0.78f, 0.44f)); line(p(0.5f, 0.7f), p(0.5f, 0.88f)) }
            GlyphKind.STOP -> box(0.24f, 0.24f, 0.52f, 0.52f, 0.08f, fill = true)
            GlyphKind.GUIDE -> { drawCircle(color, w * 0.09f, p(0.22f, 0.75f)); line(p(0.3f, 0.66f), p(0.5f, 0.5f), p(0.72f, 0.3f)); line(p(0.55f, 0.27f), p(0.76f, 0.24f), p(0.74f, 0.45f)) }
            GlyphKind.DESCRIBE -> { line(p(0.18f, 0.3f), p(0.82f, 0.3f)); line(p(0.18f, 0.5f), p(0.82f, 0.5f)); line(p(0.18f, 0.7f), p(0.6f, 0.7f)) }
            GlyphKind.MORE -> { drawCircle(color, w * 0.08f, p(0.25f, 0.5f)); drawCircle(color, w * 0.08f, p(0.5f, 0.5f)); drawCircle(color, w * 0.08f, p(0.75f, 0.5f)) }
            GlyphKind.BACK -> { line(p(0.8f, 0.5f), p(0.2f, 0.5f)); line(p(0.45f, 0.25f), p(0.2f, 0.5f), p(0.45f, 0.75f)) }
            GlyphKind.CHEVRON -> line(p(0.38f, 0.22f), p(0.66f, 0.5f), p(0.38f, 0.78f))
            GlyphKind.SETTINGS -> {
                drawCircle(color, w * 0.14f, p(0.5f, 0.5f), style = st)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    val c = kotlin.math.cos(a).toFloat(); val s = kotlin.math.sin(a).toFloat()
                    line(p(0.5f + 0.27f * c, 0.5f + 0.27f * s), p(0.5f + 0.38f * c, 0.5f + 0.38f * s))
                }
                drawCircle(color, w * 0.27f, p(0.5f, 0.5f), style = Stroke(width = w * 0.07f))
            }
            GlyphKind.TEACHER -> { drawCircle(color, w * 0.15f, p(0.5f, 0.3f), style = st); line(p(0.2f, 0.86f), p(0.25f, 0.66f), p(0.5f, 0.56f), p(0.75f, 0.66f), p(0.8f, 0.86f)) }
            GlyphKind.PLAY -> { val path = Path().apply { moveTo(0.3f * w, 0.2f * w); lineTo(0.8f * w, 0.5f * w); lineTo(0.3f * w, 0.8f * w); close() }; drawPath(path, color) }
        }
    }
}
