package app.sparsh.graph.trace

import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.trace.PreparedScene
import app.sparsh.graph.core.trace.TraceConfig
import app.sparsh.graph.core.trace.TraceFrame
import app.sparsh.graph.core.trace.TraceMapper
import kotlin.math.pow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import sparsh.curve.Pt

/** Optional extra a HapticOut may offer: one short click when the finger leaves the plot. */
interface EdgeCue { fun edge() }

/**
 * Glue between finger events, the mapper, the tone and the haptics.
 * Every method is for the main thread. onFinger does arithmetic only and allocates nothing,
 * except a PresenterState at most about 30 times a second.
 */
class TraceEngine(private val tone: ToneOut, private val haptic: HapticOut,
                  private val cfg: TraceConfig = TraceConfig(),
                  /** The clock the touch event times come from. On Android System.nanoTime is that clock (uptime). */
                  private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L }) {

    var prepared: PreparedScene? = null
        private set

    private val frame = TraceFrame()
    private val edgeCue = haptic as? EdgeCue
    private val maxBand = cfg.radiiMm.size

    private val _presenter = MutableStateFlow(
        PresenterState(0f, 0f, false, 0, cfg.fMinHz, 0f, null, TraceMode.TRACE))
    val presenter: StateFlow<PresenterState> = _presenter.asStateFlow()

    @Volatile var lastFingerXN: Float = Float.NaN
        private set
    @Volatile var lastFingerYN: Float = Float.NaN
        private set
    @Volatile var lastBand: Int = 0
        private set

    /**
     * The answer position: the place the finger questions ("Where am I", "Value at finger", "Up or
     * down", "Way to the peak") answer for, in normalised plot coordinates. NaN when there is none,
     * and then the answer is "first place a finger on the graph". Main thread only.
     *
     * It is not the last touch sample (that is lastFingerXN, which the guidance needs). A student who
     * slides the finger off the graph to find a button ends at the plot edge, and must not be told
     * about the edge. The rules:
     * 1. Only samples inside the plot count (with answerEdgeSlackMm of slack for a finger on the very
     *    end of the line).
     * 2. RESTING: the finger stayed within answerDwellMm for answerDwellMs. The answer moves to where
     *    it spent that time (the time-weighted middle, so the first millimetres of moving away again
     *    do not pull it along) and is confirmed. A finger that rests without sending any event is
     *    covered too.
     * 3. FOLLOWING THE LINE: the finger has been in band answerMinBand or higher for answerDwellMs
     *    without a break. The answer follows the finger, but it is not confirmed yet.
     * 4. LEAVING THE PLOT (a move or a lift outside it): an answer that was not confirmed is dropped,
     *    because it may come from the slide out along the line. The answer goes back to the last
     *    confirmed place of this touch. A confirmed place from an earlier touch is not used for that:
     *    once the student follows the line somewhere new it is out of date, and no answer is better
     *    than an answer for the wrong place.
     * 5. LIFTING inside the plot confirms the answer as it is.
     * A fast pass over the graph does none of these and changes nothing.
     */
    val answerXN: Float
        get() {
            val p = prepared
            return if (p != null && restingNow()) p.xN(restXPx(nowMs())).coerceIn(0f, 1f) else ansXN
        }
    val answerYN: Float
        get() {
            val p = prepared
            return if (p != null && restingNow()) p.yN(restYPx(nowMs())).coerceIn(0f, 1f) else ansYN
        }

    var suppressed: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) {
                lastBand = 0
                landmark = -1
                tone.gain = 0f
                haptic.stop()
                publish(true, lastEventMs)
            } else if (fingerActive && prepared != null) {
                // A finger resting on the surface gets its feedback back without having to move.
                onFinger(lastXPx, lastYPx, lastEventMs, true)
            } else {
                publish(true, lastEventMs)
            }
        }

    private var fingerActive = false
    private var drawMode = false
    private var sweeping = false
    private var insidePlot = false
    private var landmark = -1
    private var lastXPx = 0f
    private var lastYPx = 0f
    private var lastEventMs = 0L
    private var lastPublishMs = Long.MIN_VALUE / 2
    private var lastSweepPublishNs = 0L
    private var shownFreq = cfg.fMinHz
    private var shownPan = 0f

    // Answer position bookkeeping, see answerXN.
    private var ansXN = Float.NaN
    private var ansYN = Float.NaN
    private var restXN = Float.NaN       // the last confirmed place: what the answer falls back to
    private var restYN = Float.NaN
    private var restThisTouch = false    // the confirmed place was set during the touch that is going on
    private var unconfirmed = false      // the answer comes from following the line and can still be dropped
    private var dwellSet = false         // the finger is inside the plot and the dwell values below are valid
    private var dwellXPx = 0f            // where the finger was when it last moved more than answerDwellMm
    private var dwellYPx = 0f
    private var dwellSinceMs = 0L
    private var dwellLastXPx = 0f        // the newest sample since then
    private var dwellLastYPx = 0f
    private var dwellLastMs = 0L
    private var dwellSumX = 0.0          // position times milliseconds spent there, up to the newest sample
    private var dwellSumY = 0.0
    private var nearLine = false
    private var nearSinceMs = 0L

    // Stroke capture for draw mode. Grows by doubling, so a normal stroke never allocates.
    private var sx = FloatArray(4096)
    private var sy = FloatArray(4096)
    private var sn = 0

    fun attach(scene: Scene, viewW: Int, viewH: Int, xdpi: Float, ydpi: Float, densityDpi: Int, density: Float) {
        prepared = PreparedScene.build(scene, viewW, viewH, xdpi, ydpi, densityDpi, density, cfg)
        // A new graph starts with no finger position: answers must not use the last graph's.
        lastFingerXN = Float.NaN
        lastFingerYN = Float.NaN
        resetAnswer()
        lastBand = 0
        landmark = -1
        insidePlot = false
    }

    fun detach() {
        prepared = null
        fingerActive = false
        sweeping = false
        drawMode = false          // draw mode must never carry over to the next graph
        sn = 0
        lastFingerXN = Float.NaN
        lastFingerYN = Float.NaN
        resetAnswer()
        lastBand = 0
        landmark = -1
        tone.gain = 0f
        haptic.stop()
        publish(true, lastEventMs)
    }

    fun onFinger(xPx: Float, yPx: Float, eventTimeMs: Long, active: Boolean) {
        val p = prepared ?: return
        lastXPx = xPx
        lastYPx = yPx
        lastEventMs = eventTimeMs

        if (!active) {
            val wasActive = fingerActive
            if (wasActive) answerOnLift(p, xPx, yPx, eventTimeMs)
            fingerActive = false
            lastBand = 0
            landmark = -1
            insidePlot = false
            if (!sweeping) tone.gain = 0f
            haptic.stop()
            if (wasActive) publish(true, eventTimeMs)
            return
        }

        val first = !fingerActive
        fingerActive = true
        sweeping = false   // a finger always wins over a running sweep

        TraceMapper.map(p, xPx, yPx, lastBand, cfg, frame)
        lastFingerXN = frame.xN
        lastFingerYN = frame.yN
        shownPan = frame.pan
        // Before the early returns below: the answer position is kept in every mode.
        // In draw mode there is no line to follow, so only resting counts there.
        answerOnSample(p, xPx, yPx, eventTimeMs, first, !drawMode && frame.band >= cfg.answerMinBand)

        if (drawMode) {
            // No hint from the target: pitch is the finger's own height, no bands, no landmarks.
            val f = cfg.fMinHz * 2f.pow(cfg.octaves * frame.yN)
            shownFreq = f
            lastBand = 0
            tone.freq = f
            tone.pan = frame.pan
            tone.gain = if (suppressed) 0f else cfg.gainBase + cfg.gainSpan * 0.5f
            addStrokePoint(frame.xN, frame.yN)
            publish(first, eventTimeMs)
            return
        }

        shownFreq = frame.freqHz
        tone.freq = frame.freqHz
        tone.pan = frame.pan

        if (suppressed) {
            lastBand = 0
            tone.gain = 0f
            publish(first, eventTimeMs)
            return
        }

        val inside = xPx >= p.plotLeft && xPx <= p.plotLeft + p.plotW &&
                     yPx >= p.plotTop && yPx <= p.plotTop + p.plotH
        if (insidePlot && !inside) edgeCue?.edge()
        insidePlot = inside
        tone.gain = if (inside) frame.gain else 0f

        val band = frame.band
        // Audio-only phones get a soft tick on reaching the line instead of a vibration. So does a phone
        // whose vibration the system is probably dropping (battery saver with no accessibility service).
        if (band == maxBand && lastBand < maxBand &&
            (!haptic.caps.hasVibrator || haptic.likelySuppressed)) tone.blip(true)
        haptic.setBand(band, eventTimeMs)
        lastBand = band

        var forced = first
        var lm = frame.landmarkIndex
        if (lm < 0 && landmark >= 0 && landmark < p.lmX.size) {
            // Hold the current landmark until the finger is clearly out, so jitter at the rim cannot re-fire it.
            val dx = p.lmX[landmark] - xPx
            val dy = p.lmY[landmark] - yPx
            val r = cfg.landmarkRadiusMm * cfg.hysteresis * p.pxPerMm
            if (dx * dx + dy * dy <= r * r) lm = landmark
        }
        if (lm != landmark) {
            landmark = lm
            forced = true
            if (lm >= 0) {
                val role = p.lmRole[lm]
                haptic.landmark(role)
                if (role == PointRole.PEAK) tone.blip(true)
                else if (role == PointRole.TROUGH) tone.blip(false)
            }
        }
        publish(forced, eventTimeMs)
    }

    /** SweepPlayer drives this. Haptics stay off. Ignored while a finger is on the surface. */
    fun sweepTo(xN: Float) {
        val p = prepared ?: return
        if (fingerActive) return
        if (!sweeping) {
            sweeping = true
            haptic.stop()
            lastSweepPublishNs = 0L
        }
        val x = xN.coerceIn(0f, 1f)
        val h = p.heightAt(x)
        val gap = p.isGap(x)
        shownFreq = cfg.fMinHz * 2f.pow(cfg.octaves * h)
        shownPan = TraceMapper.pan(x, cfg)
        tone.freq = shownFreq
        tone.pan = shownPan
        tone.gain = if (gap || suppressed) 0f else cfg.gainBase + cfg.gainSpan
        lastXPx = p.xPx(x)
        lastYPx = p.yPx(h)
        val now = System.nanoTime()
        if (now - lastSweepPublishNs >= 33_000_000L || x >= 1f) {
            lastSweepPublishNs = now
            publish(true, lastEventMs)
        }
    }

    fun endSweep() {
        if (!sweeping) return
        sweeping = false
        if (!fingerActive) tone.gain = 0f
        publish(true, lastEventMs)
    }

    /** Draw mode: bands and landmarks off, pitch follows the finger's own height. */
    fun beginStroke() {
        drawMode = true
        sweeping = false
        sn = 0
        lastBand = 0
        landmark = -1
        haptic.stop()
        if (!fingerActive) tone.gain = 0f
        publish(true, lastEventMs)
    }

    /** The stroke in normalised plot coordinates, capture order. Back to TRACE. */
    fun endStroke(): List<Pt> {
        val out = ArrayList<Pt>(sn)
        for (i in 0 until sn) out.add(Pt(sx[i], sy[i]))
        sn = 0
        drawMode = false
        if (!fingerActive) tone.gain = 0f
        publish(true, lastEventMs)
        return out
    }

    private fun resetAnswer() {
        ansXN = Float.NaN
        ansYN = Float.NaN
        restXN = Float.NaN
        restYN = Float.NaN
        restThisTouch = false
        unconfirmed = false
        dwellSet = false
        nearLine = false
    }

    private fun insideForAnswer(p: PreparedScene, xPx: Float, yPx: Float): Boolean {
        val slack = cfg.answerEdgeSlackMm * p.pxPerMm
        return xPx >= p.plotLeft - slack && xPx <= p.plotLeft + p.plotW + slack &&
               yPx >= p.plotTop - slack && yPx <= p.plotTop + p.plotH + slack
    }

    /** One active sample. frame holds its normalised position. */
    private fun answerOnSample(p: PreparedScene, xPx: Float, yPx: Float, tMs: Long, first: Boolean, onLine: Boolean) {
        if (first) {
            dwellSet = false
            nearLine = false
            restThisTouch = false
        }
        if (!insideForAnswer(p, xPx, yPx)) {
            leftThePlot()
            return
        }
        val r = cfg.answerDwellMm * p.pxPerMm
        val dx = xPx - dwellXPx
        val dy = yPx - dwellYPx
        if (!dwellSet || dx * dx + dy * dy > r * r) {
            dwellSet = true
            dwellXPx = xPx
            dwellYPx = yPx
            dwellSinceMs = tMs
            dwellSumX = 0.0
            dwellSumY = 0.0
        } else if (tMs > dwellLastMs) {
            val dt = (tMs - dwellLastMs).toDouble()
            dwellSumX += dwellLastXPx * dt
            dwellSumY += dwellLastYPx * dt
        }
        dwellLastXPx = xPx
        dwellLastYPx = yPx
        dwellLastMs = tMs
        if (onLine && !nearLine) nearSinceMs = tMs
        nearLine = onLine
        if (tMs - dwellSinceMs >= cfg.answerDwellMs) {
            confirmAnswer(p.xN(restXPx(tMs)).coerceIn(0f, 1f), p.yN(restYPx(tMs)).coerceIn(0f, 1f))
        } else if (onLine && tMs - nearSinceMs >= cfg.answerDwellMs) {
            if (!restThisTouch) {
                restXN = Float.NaN
                restYN = Float.NaN
            }
            ansXN = frame.xN
            ansYN = frame.yN
            unconfirmed = true
        }
    }

    /** Where the finger has spent its time since it last moved more than answerDwellMm, as of tMs. */
    private fun restXPx(tMs: Long): Float {
        val total = tMs - dwellSinceMs
        if (total <= 0L) return dwellLastXPx
        return ((dwellSumX + dwellLastXPx.toDouble() * (tMs - dwellLastMs).coerceAtLeast(0L)) / total).toFloat()
    }

    private fun restYPx(tMs: Long): Float {
        val total = tMs - dwellSinceMs
        if (total <= 0L) return dwellLastYPx
        return ((dwellSumY + dwellLastYPx.toDouble() * (tMs - dwellLastMs).coerceAtLeast(0L)) / total).toFloat()
    }

    /** The finger was down and is lifted at (xPx, yPx). */
    private fun answerOnLift(p: PreparedScene, xPx: Float, yPx: Float, tMs: Long) {
        if (!dwellSet || !insideForAnswer(p, xPx, yPx)) {
            leftThePlot()
        } else if (tMs - dwellSinceMs >= cfg.answerDwellMs) {
            // It rested and then lifted, perhaps with no move event in between.
            confirmAnswer(p.xN(restXPx(tMs)).coerceIn(0f, 1f), p.yN(restYPx(tMs)).coerceIn(0f, 1f))
        } else if (unconfirmed) {
            confirmAnswer(ansXN, ansYN)
        }
        dwellSet = false
        nearLine = false
    }

    private fun confirmAnswer(xN: Float, yN: Float) {
        ansXN = xN
        ansYN = yN
        restXN = xN
        restYN = yN
        restThisTouch = true
        unconfirmed = false
    }

    private fun leftThePlot() {
        dwellSet = false
        nearLine = false
        if (unconfirmed) {
            ansXN = restXN
            ansYN = restYN
            unconfirmed = false
        }
    }

    /** A finger can rest without sending events, so resting is also checked when the answer is read. */
    private fun restingNow(): Boolean =
        fingerActive && dwellSet && nowMs() - dwellSinceMs >= cfg.answerDwellMs

    private fun addStrokePoint(x: Float, y: Float) {
        if (sn > 0 && sx[sn - 1] == x && sy[sn - 1] == y) return
        if (sn == sx.size) {
            sx = sx.copyOf(sn * 2)
            sy = sy.copyOf(sn * 2)
        }
        sx[sn] = x
        sy[sn] = y
        sn++
    }

    private fun mode(): TraceMode = when {
        suppressed -> TraceMode.SUPPRESSED
        sweeping -> TraceMode.SWEEP
        drawMode -> TraceMode.DRAW
        else -> TraceMode.TRACE
    }

    private fun publish(force: Boolean, eventTimeMs: Long) {
        if (!force && eventTimeMs - lastPublishMs < 33L) return
        lastPublishMs = eventTimeMs
        val p = prepared
        val role = if (p != null && landmark >= 0 && landmark < p.lmRole.size) p.lmRole[landmark] else null
        _presenter.value = PresenterState(lastXPx, lastYPx, fingerActive, lastBand, shownFreq, shownPan, role, mode())
    }
}
