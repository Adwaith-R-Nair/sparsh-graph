package app.sparsh.graph.assistant

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import app.sparsh.graph.AppGraph
import app.sparsh.graph.core.ai.FingerGuide
import app.sparsh.graph.trace.HapticWords

/**
 * A layer over the whole screen that catches every touch, so nothing else can be pressed by mistake, and leads
 * one finger to one button: pulses that quicken as the finger nears it, one spoken direction word when the finger
 * rests, and the button's name on arrival. The user's own double-tap on the button presses it.
 * Two fingers on the screen stop the guide.
 */
class GuideOverlay(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: GuideView? = null

    val showing: Boolean get() = view != null

    /**
     * Shows the layer. [confirmAnywhere] makes a double-tap anywhere count (used to confirm typing).
     * Exactly one of [onPress] or [onCancel] is called, after which the layer is gone.
     */
    fun show(target: Rect, label: String, hint: String, confirmAnywhere: Boolean, onPress: () -> Unit, onCancel: () -> Unit) {
        hide()
        val v = GuideView(context, target, label, hint, confirmAnywhere,
            onPress = { hide(); onPress() }, onCancel = { hide(); onCancel() })
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT)
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        lp.fitInsetsTypes = 0
        wm.addView(v, lp)
        view = v
    }

    fun hide() {
        view?.let { it.stop(); try { wm.removeView(it) } catch (e: Exception) { } }
        view = null
    }
}

@SuppressLint("ViewConstructor")
private class GuideView(
    context: Context,
    private val target: Rect,
    private val label: String,
    private val hint: String,
    private val confirmAnywhere: Boolean,
    private val onPress: () -> Unit,
    private val onCancel: () -> Unit,
) : View(context) {

    private val dm = resources.displayMetrics
    private val guide = FingerGuide(pxPerMm = dm.xdpi / 25.4f).apply {
        target(target.left.toFloat(), target.top.toFloat(), target.right.toFloat(), target.bottom.toFloat())
    }
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val loc = IntArray(2)

    private var fingerDown = false
    private var fx = 0f; private var fy = 0f
    private var band = 0
    private var lastPulse = 0L
    private var lastUpMs = 0L
    private var lastUpInside = false
    private var done = false
    private val startedMs = SystemClock.uptimeMillis()

    private val dim = Paint().apply { color = 0xB3000000.toInt() }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFD600.toInt(); strokeWidth = 6f * dm.density }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val panel = Paint().apply { color = 0xFF000000.toInt() }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 24f * dm.scaledDensity; typeface = Typeface.DEFAULT_BOLD }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC8C8C8.toInt(); textSize = 16f * dm.scaledDensity }

    init {
        contentDescription = "Sparsh guide. Find $label."
        isClickable = true
    }

    /** Pulses while a finger is down, at the pace of its band; also stops a guide nobody uses. */
    private val tick = object : Runnable {
        override fun run() {
            if (done) return
            val now = SystemClock.uptimeMillis()
            if (fingerDown) {
                // A finger at rest sends no events, so the guide is asked here too.
                handle(guide.onFinger(fx, fy, now))
                val every = HapticWords.nearEveryMs(band)
                if (every > 0 && now - lastPulse >= every) { lastPulse = now; HapticWords.near(vibrator, band) }
            }
            if (now - startedMs > 90_000) {
                done = true
                AppGraph.speech.speak("गाइड बंद किया।", "The guide has stopped.")
                onCancel(); return
            }
            main.postDelayed(this, 40)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        main.post(tick)
    }

    fun stop() { done = true; main.removeCallbacks(tick) }

    private fun handle(o: FingerGuide.Out) {
        band = o.band
        if (o.arrived) {
            HapticWords.arrived(vibrator)
            AppGraph.speech.speak("$label। दो बार छूइए।", "$label. Double-tap to press.")
        } else if (o.word != null && !AppGraph.speech.speaking.value) {
            val (hi, en) = when (o.word) {
                FingerGuide.Dir.UP -> "ऊपर" to "up"
                FingerGuide.Dir.DOWN -> "नीचे" to "down"
                FingerGuide.Dir.LEFT -> "बाएँ" to "left"
                FingerGuide.Dir.RIGHT -> "दाएँ" to "right"
            }
            AppGraph.speech.speak(hi, en)
        }
        invalidate()
    }

    private fun finger(e: MotionEvent, down: Boolean) {
        fingerDown = down
        fx = e.rawX; fy = e.rawY
        if (down) handle(guide.onFinger(fx, fy, SystemClock.uptimeMillis()))
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (done) return true
        if (e.pointerCount >= 2) {
            done = true
            AppGraph.speech.speak("गाइड रोक दिया।", "Guide stopped.")
            onCancel(); return true
        }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> finger(e, true)
            MotionEvent.ACTION_UP -> {
                finger(e, false)
                val now = SystemClock.uptimeMillis()
                val inside = confirmAnywhere || guide.contains(e.rawX, e.rawY)
                if (inside && lastUpInside && now - lastUpMs < 450) { press(); return true }
                lastUpMs = now; lastUpInside = inside
            }
            MotionEvent.ACTION_CANCEL -> finger(e, false)
        }
        return true
    }

    // With TalkBack on, one finger arrives as hover events and its double-tap as a click.
    override fun onHoverEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> { finger(e, true); lastUpInside = confirmAnywhere || guide.contains(e.rawX, e.rawY) }
            MotionEvent.ACTION_HOVER_EXIT -> finger(e, false)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (lastUpInside) press()
        return true
    }

    private fun press() {
        if (done) return
        done = true
        HapticWords.pressed(vibrator)
        onPress()
    }

    override fun onDraw(canvas: Canvas) {
        getLocationOnScreen(loc)
        val ox = -loc[0].toFloat(); val oy = -loc[1].toFloat()
        val r = RectF(target.left + ox, target.top + oy, target.right + ox, target.bottom + oy)
        // Dim everything but the target, so a low-vision eye or a sighted helper sees where the finger should go.
        canvas.drawRect(0f, 0f, width.toFloat(), r.top, dim)
        canvas.drawRect(0f, r.bottom, width.toFloat(), height.toFloat(), dim)
        canvas.drawRect(0f, r.top, r.left, r.bottom, dim)
        canvas.drawRect(r.right, r.top, width.toFloat(), r.bottom, dim)
        val pad = 6f * dm.density
        canvas.drawRoundRect(RectF(r.left - pad, r.top - pad, r.right + pad, r.bottom + pad), 14f * dm.density, 14f * dm.density, ring)
        if (fingerDown) canvas.drawCircle(fx + ox, fy + oy, 14f * dm.density, dot)
        // The caption goes at the end of the screen away from the target.
        val atTop = r.centerY() > height / 2f
        val h = 120f * dm.density
        val y0 = if (atTop) 0f else height - h
        canvas.drawRect(0f, y0, width.toFloat(), y0 + h, panel)
        val m = 20f * dm.density
        canvas.drawText("Find: ${label.take(40)}", m, y0 + (if (atTop) 64f else 44f) * dm.density, big)
        canvas.drawText(hint.take(60), m, y0 + (if (atTop) 94f else 74f) * dm.density, small)
    }
}
