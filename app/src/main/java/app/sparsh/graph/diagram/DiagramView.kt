package app.sparsh.graph.diagram

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import app.sparsh.graph.core.ai.DiagramRules
import app.sparsh.graph.core.ai.FingerGuide
import app.sparsh.graph.trace.HapticWords

/**
 * The diagram under one finger. Vibration marks every drawn line (stronger on it, weaker near it); reaching a
 * part or its label reports it; a double-tap asks for more about the part under the finger. While guiding, the
 * vibration leads to the chosen part instead, with a direction word when the finger rests.
 */
@SuppressLint("ViewConstructor")
class DiagramView(context: Context) : View(context) {

    fun interface Listener {
        /** [kind]: "part" (a new part under the finger), "double" (double-tap), "arrived", "word" (direction), "left". */
        fun on(kind: String, part: Int, word: FingerGuide.Dir?)
    }

    var listener: Listener? = null
    private var diagram: Diagram? = null
    private val dm = resources.displayMetrics
    private val pxPerMm = dm.xdpi / 25.4f
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val img = RectF()
    // The picture is drawn inverted and grey: white lines on black, so a low-vision eye gets no glare from a white page.
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(floatArrayOf(
            -0.33f, -0.33f, -0.33f, 0f, 255f,
            -0.33f, -0.33f, -0.33f, 0f, 255f,
            -0.33f, -0.33f, -0.33f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f)))
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f * dm.density; color = 0xFFFFD600.toInt() }   // yellow: the one selected thing
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }

    private var fingerDown = false
    private var fx = 0f; private var fy = 0f
    private var band = 0
    private var lastPulse = 0L
    private var current = -1
    private var lastUpMs = 0L
    private var downX = 0f; private var downY = 0f
    private var lastTapX = 0f; private var lastTapY = 0f
    private var guideTo = -1
    private var guide: FingerGuide? = null

    fun setDiagram(d: Diagram) { diagram = d; current = -1; guideTo = -1; guide = null; requestLayout(); invalidate() }

    /** Lead the finger to part [i]; -1 stops guiding. */
    fun guideToPart(i: Int) {
        val d = diagram ?: return
        if (i < 0 || i >= d.parts.size) { guideTo = -1; guide = null; invalidate(); return }
        guideTo = i
        val (px, py) = toPx(d.parts[i].x, d.parts[i].y)
        val r = 7f * pxPerMm
        guide = FingerGuide(pxPerMm).apply { target(px - r, py - r, px + r, py + r) }
        invalidate()
    }

    /** A 0-to-1 position of the picture, in this view's pixels. */
    fun toPx(xN: Float, yN: Float): Pair<Float, Float> = (img.left + xN * img.width()) to (img.top + yN * img.height())

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { layoutImage() }

    private fun layoutImage() {
        val b = diagram?.bitmap ?: return
        if (width == 0 || height == 0) return
        val s = minOf(width.toFloat() / b.width, height.toFloat() / b.height)
        val iw = b.width * s; val ih = b.height * s
        img.set((width - iw) / 2f, (height - ih) / 2f, (width + iw) / 2f, (height + ih) / 2f)
        guideTo.takeIf { it >= 0 }?.let { guideToPart(it) }
    }

    private val tick = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            if (fingerDown) {
                val g = guide
                if (g != null) {
                    val o = g.onFinger(fx, fy, now)
                    band = o.band
                    if (o.arrived) { listener?.on("arrived", guideTo, null); HapticWords.arrived(vibrator); guide = null; guideTo = -1; invalidate() }
                    else if (o.word != null) listener?.on("word", guideTo, o.word)
                } else band = lineBand()
                val every = HapticWords.nearEveryMs(band)
                if (every > 0 && now - lastPulse >= every) { lastPulse = now; HapticWords.near(vibrator, band) }
            }
            main.postDelayed(this, 30)
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); main.post(tick) }
    override fun onDetachedFromWindow() { main.removeCallbacks(tick); super.onDetachedFromWindow() }

    private fun lineBand(): Int {
        val d = diagram ?: return 0
        if (!img.contains(fx, fy)) return 0
        val xN = (fx - img.left) / img.width(); val yN = (fy - img.top) / img.height()
        // Distance in the small map's pixels, to screen pixels, to millimetres.
        val mapToScreen = img.width() / maxOf(1, d.distW)
        return DiagramRules.lineBand(d.distAt(xN, yN) * mapToScreen / pxPerMm)
    }

    private fun finger(x: Float, y: Float, down: Boolean) {
        fingerDown = down; fx = x; fy = y
        if (!down) { invalidate(); return }
        val d = diagram ?: return
        val p = DiagramRules.partAt(d.parts, x, y, 8f * pxPerMm) { a, b -> toPx(a, b) } ?: -1
        if (p != current) {
            current = p
            if (p >= 0) { listener?.on("part", p, null); HapticWords.part(vibrator) }
            else listener?.on("left", -1, null)
        }
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; finger(e.x, e.y, true) }
            MotionEvent.ACTION_MOVE -> finger(e.x, e.y, true)
            MotionEvent.ACTION_UP -> {
                finger(e.x, e.y, false)
                val now = SystemClock.uptimeMillis()
                // A tap: short and still. Lifting after tracing is not a tap, so it can never set off a double-tap.
                val tap = e.eventTime - e.downTime < 250 && kotlin.math.hypot(e.x - downX, e.y - downY) < 6f * pxPerMm
                if (tap && now - lastUpMs < 450 && kotlin.math.hypot(e.x - lastTapX, e.y - lastTapY) < 10f * pxPerMm) { listener?.on("double", current, null); lastUpMs = 0 }
                else if (tap) { lastUpMs = now; lastTapX = e.x; lastTapY = e.y } else lastUpMs = 0
            }
            MotionEvent.ACTION_CANCEL -> finger(e.x, e.y, false)
        }
        return true
    }

    // With TalkBack on, one finger arrives as hover events and its double-tap as a click.
    override fun onHoverEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> finger(e.x, e.y, true)
            MotionEvent.ACTION_HOVER_EXIT -> finger(e.x, e.y, false)
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); listener?.on("double", current, null); return true }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF000000.toInt())
        val d = diagram ?: return
        if (img.isEmpty) layoutImage()
        canvas.drawBitmap(d.bitmap, null, img, paint)
        val show = if (guideTo >= 0) guideTo else current
        if (show >= 0) {
            val (px, py) = toPx(d.parts[show].x, d.parts[show].y)
            canvas.drawCircle(px, py, 6f * pxPerMm, ring)
        }
        if (fingerDown) canvas.drawCircle(fx, fy, 5f * dm.density * 2, dot)
    }
}
