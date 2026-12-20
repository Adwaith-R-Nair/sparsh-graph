package app.sparsh.graph.trace

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.trace.PreparedScene
import app.sparsh.graph.core.trace.TraceConfig
import kotlin.math.min
import sparsh.curve.Pt

/**
 * The trace surface: one finger moving, nothing else. Touch events and (under TalkBack) hover events
 * both end up in the same callback. It draws the curve for a sighted helper; the student never needs to see it.
 */
class TraceView(context: Context, config: TraceConfig = TraceConfig()) : View(context) {

    /** Same callback as onFinger without boxing the arguments. Use this one on the hot path if both are possible. */
    fun interface FingerListener {
        fun onFinger(xPx: Float, yPx: Float, eventTimeMs: Long, active: Boolean)
    }

    var onFinger: ((xPx: Float, yPx: Float, eventTimeMs: Long, active: Boolean) -> Unit)? = null
    var fingerListener: FingerListener? = null

    /** Called from onSizeChanged so the screen can call engine.attach. */
    var onSized: ((w: Int, h: Int) -> Unit)? = null

    /**
     * Must be the same config the engine was given (AppGraph.cfg), or the drawing and the feedback will
     * not line up. Pass it to the constructor; the setter is for a config that changes later.
     */
    var config: TraceConfig = config
        set(value) { field = value; rebuild(); invalidate() }

    /** false hides the target curve while the student draws. */
    var showCurve: Boolean = true
        set(value) { if (field != value) { field = value; invalidate() } }

    private var scene: Scene? = null
    private var prepared: PreparedScene? = null
    private var presenter: PresenterState? = null
    private var strokePts: List<Pt>? = null

    private val plot = FloatArray(4)   // left, top, width, height
    private val curvePath = Path()
    // A second (or third) equation drawn on the same graph: dashed, so two lines can be told apart at a glance.
    private val otherPath = Path()
    private val otherPaint by lazy { linePaint(COLOR_CURVE, 6f).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(22f * dp, 12f * dp), 0f) } }
    private val strokePath = Path()
    private val dp = resources.displayMetrics.density

    private val curvePaint = linePaint(COLOR_CURVE, 6f)
    private val strokePaint = linePaint(COLOR_STROKE, 5f)
    private val axisPaint = linePaint(COLOR_AXIS, 2f)
    private val borderPaint = linePaint(COLOR_BORDER, 1.5f)
    private val gridPaint = linePaint(COLOR_GRID, 1f)
    private val ringPaint = linePaint(COLOR_AXIS, 2f)
    private val landmarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = COLOR_LANDMARK }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = COLOR_DOT }

    private var pointerId = -1
    private var hovering = false

    // Event-rate bookkeeping for the diagnostics line.
    private var traceCount = 0
    private var traceStartMs = 0L
    private var traceLastMs = 0L
    private var traceIsHover = false
    private var lastX = 0f
    private var lastY = 0f

    init {
        contentDescription = "Graph surface. Slide one finger slowly to feel the line."
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isFocusable = true
        isSoundEffectsEnabled = false
        isHapticFeedbackEnabled = false
        // Speech and tone do not count as activity, so without this the phone sleeps while the student
        // listens or thinks, and a blind student cannot tell why everything went silent. The view only
        // exists while the trace screen is shown, so the screen is kept on for exactly that long.
        keepScreenOn = true
    }

    fun setScene(scene: Scene?) {
        if (this.scene === scene) return      // called on every recomposition: rebuild only for a new scene
        this.scene = scene
        rebuild()
        invalidate()
    }

    /** A finger dot whose ring colour and width show the band. Pass null to hide it. */
    fun setPresenter(state: PresenterState?) {
        if (presenter == state) return
        presenter = state
        invalidate()
    }

    /** A drawn-back stroke in normalised plot coordinates, drawn in a second colour. Pass null to clear it. */
    fun setStroke(points: List<Pt>?) {
        if (strokePts === points) return
        strokePts = points
        rebuildStroke()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
        onSized?.invoke(w, h)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // Keep the system back swipe off both side edges: one strip per edge, 32 dp wide, at most 200 dp tall.
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return
        val stripW = min((32f * dp).toInt(), w)
        val stripH = min((200f * dp).toInt(), h)
        val stripTop = (h - stripH) / 2
        systemGestureExclusionRects = listOf(
            Rect(0, stripTop, stripW, stripTop + stripH),
            Rect(w - stripW, stripTop, w, stripTop + stripH))
    }

    // The engine lays the scene out with exactly this call, so the drawn curve is the traced curve.
    private fun rebuild() {
        val w = width
        val h = height
        curvePath.rewind()
        otherPath.rewind()
        prepared = null
        if (w > 0 && h > 0) {
            val dm = resources.displayMetrics
            PreparedScene.plotRect(w, h, dm.density, config, plot)
            val sc = scene
            if (sc != null) {
                val p = PreparedScene.build(sc, w, h, dm.xdpi, dm.ydpi, dm.densityDpi, dm.density, config)
                prepared = p
                val names = sc.curves.mapNotNull { it.label?.text }.distinct()
                var pathNo = -1
                var target = curvePath
                for (i in p.vx.indices) {
                    if (p.startsPath[i]) {
                        pathNo++
                        val name = sc.curves.getOrNull(pathNo)?.label?.text
                        target = if (names.size > 1 && name != null && name != names[0]) otherPath else curvePath
                        target.moveTo(p.vx[i], p.vy[i])
                    } else target.lineTo(p.vx[i], p.vy[i])
                }
            }
        }
        rebuildStroke()
    }

    private fun rebuildStroke() {
        strokePath.rewind()
        val pts = strokePts ?: return
        if (width <= 0 || height <= 0) return
        for (i in pts.indices) {
            val x = plot[0] + pts[i].x * plot[2]
            val y = plot[1] + (1f - pts[i].y) * plot[3]
            if (i == 0) strokePath.moveTo(x, y) else strokePath.lineTo(x, y)
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(COLOR_GROUND)
        if (width <= 0 || height <= 0) return
        val l = plot[0]
        val t = plot[1]
        val r = l + plot[2]
        val b = t + plot[3]
        // A faint grid, like squared paper: it gives a sighted helper a sense of place and is too dim to compete with the line.
        for (i in 1 until GRID_X) { val x = l + (r - l) * i / GRID_X; canvas.drawLine(x, t, x, b, gridPaint) }
        for (i in 1 until GRID_Y) { val y = t + (b - t) * i / GRID_Y; canvas.drawLine(l, y, r, y, gridPaint) }
        canvas.drawRect(l, t, r, b, borderPaint)

        val sc = scene
        if (sc != null) {
            val ay = sc.frame.xAxisYN
            if (ay != null) {
                val y = t + (1f - ay) * plot[3]
                canvas.drawLine(l, y, r, y, axisPaint)
            }
            val ax = sc.frame.yAxisXN
            if (ax != null) {
                val x = l + ax * plot[2]
                canvas.drawLine(x, t, x, b, axisPaint)
            }
        }

        val p = prepared
        if (showCurve && p != null) {
            canvas.drawPath(curvePath, curvePaint)
            canvas.drawPath(otherPath, otherPaint)
            for (i in p.lmX.indices) canvas.drawCircle(p.lmX[i], p.lmY[i], 7f * dp, landmarkPaint)
        }

        if (strokePts != null) canvas.drawPath(strokePath, strokePaint)

        val st = presenter
        if (st != null && (st.active || st.mode == TraceMode.SWEEP)) {
            val band = if (st.band < 0) 0 else if (st.band > 4) 4 else st.band
            ringPaint.color = BAND_COLORS[band]
            ringPaint.strokeWidth = (2f + 2f * band) * dp
            canvas.drawCircle(st.xPx, st.yPx, 22f * dp, ringPaint)
            canvas.drawCircle(st.xPx, st.yPx, 7f * dp, dotPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Ask for every sample as it arrives instead of one batch per display frame.
                requestUnbufferedDispatch(event)
                parent?.requestDisallowInterceptTouchEvent(true)
                pointerId = event.getPointerId(0)
                beginRate(event.eventTime, false)
                emit(event.x, event.y, event.eventTime, true)
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = if (pointerId < 0) -1 else event.findPointerIndex(pointerId)
                if (idx >= 0) {
                    val n = event.historySize
                    var h = 0
                    while (h < n) {
                        emit(event.getHistoricalX(idx, h), event.getHistoricalY(idx, h),
                             event.getHistoricalEventTime(h), true)
                        h++
                    }
                    emit(event.getX(idx), event.getY(idx), event.eventTime, true)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // The tracing finger lifted while another one (a resting thumb) stayed, and a finger lands again: it
                // traces now. The bounds check keeps out a finger that came down beside the surface.
                val idx = event.actionIndex
                val x = event.getX(idx)
                val y = event.getY(idx)
                if (pointerId < 0 && x >= 0f && y >= 0f && x <= width && y <= height) {
                    pointerId = event.getPointerId(idx)
                    beginRate(event.eventTime, false)
                    emit(x, y, event.eventTime, true)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                // One finger traces at a time. If it lifts while another stays, the trace ends until a finger lands.
                if (pointerId >= 0 && event.getPointerId(event.actionIndex) == pointerId) {
                    val idx = event.actionIndex
                    pointerId = -1
                    endRate()
                    emit(event.getX(idx), event.getY(idx), event.eventTime, false)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (pointerId >= 0) {
                    pointerId = -1
                    endRate()
                    emit(event.x, event.y, event.eventTime, false)
                }
            }
        }
        return true
    }

    // With TalkBack's touch exploration on, one finger arrives as hover events, not touch events.
    override fun onHoverEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER -> {
                // Lets TalkBack focus the surface and speak its description the first time only.
                // Once it has focus, a new landing must not be talked over.
                if (!isAccessibilityFocused) super.onHoverEvent(event)
                hovering = true
                beginRate(event.eventTime, true)
                emit(event.x, event.y, event.eventTime, true)
            }
            MotionEvent.ACTION_HOVER_MOVE -> {
                if (!hovering) {
                    hovering = true
                    beginRate(event.eventTime, true)
                }
                val n = event.historySize
                var h = 0
                while (h < n) {
                    emit(event.getHistoricalX(h), event.getHistoricalY(h), event.getHistoricalEventTime(h), true)
                    h++
                }
                emit(event.x, event.y, event.eventTime, true)
            }
            MotionEvent.ACTION_HOVER_EXIT -> {
                super.onHoverEvent(event)
                if (hovering) {
                    hovering = false
                    endRate()
                    emit(event.x, event.y, event.eventTime, false)
                }
            }
        }
        return true
    }

    // A TalkBack gesture or the notification shade can take the window away in the middle of a trace.
    // Hover has no cancel event, so end the trace here or the tone and vibration would keep running.
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus && (pointerId >= 0 || hovering)) {
            pointerId = -1
            hovering = false
            emit(lastX, lastY, traceLastMs, false)
        }
    }

    override fun onDetachedFromWindow() {
        // Never leave a tone or a vibration running for a surface that is gone.
        if (pointerId >= 0 || hovering) {
            pointerId = -1
            hovering = false
            emit(lastX, lastY, traceLastMs, false)
        }
        super.onDetachedFromWindow()
    }

    private fun emit(x: Float, y: Float, t: Long, active: Boolean) {
        lastX = x
        lastY = y
        if (active) {
            traceCount++
            traceLastMs = t
        }
        fingerListener?.onFinger(x, y, t, active)
        onFinger?.invoke(x, y, t, active)
    }

    private fun beginRate(t: Long, hover: Boolean) {
        traceCount = 0
        traceStartMs = t
        traceLastMs = t
        traceIsHover = hover
    }

    private fun endRate() {
        val ms = traceLastMs - traceStartMs
        if (traceCount < 10 || ms < 200L) return
        val hz = (traceCount - 1) * 1000f / ms
        if (traceIsHover) DiagnosticsReport.lastHoverRateHz = hz else DiagnosticsReport.lastTouchRateHz = hz
    }

    private fun linePaint(color: Int, widthDp: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = widthDp * dp
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    private companion object {
        // The night, high-contrast palette of the app's theme (ui/Theme.kt).
        const val COLOR_GROUND = 0xFF000000.toInt()
        const val COLOR_CURVE = 0xFFFFFFFF.toInt()      // thick white line on black: the strongest contrast, and calm
        const val COLOR_STROKE = 0xFF40C4FF.toInt()
        const val COLOR_AXIS = 0xFFC8C8C8.toInt()
        const val COLOR_BORDER = 0xFF3D3D3D.toInt()
        const val COLOR_GRID = 0xFF1C1C1C.toInt()
        const val COLOR_LANDMARK = 0xFFFFD600.toInt()
        const val GRID_X = 10
        const val GRID_Y = 6
        const val COLOR_DOT = 0xFFFFFFFF.toInt()
        // Ring colour for band 0 (far) to band 4 (on the line).
        val BAND_COLORS = intArrayOf(0xFF6E6E6E.toInt(), 0xFFB0B0B0.toInt(), 0xFFD8D8D8.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFD600.toInt())
    }
}
