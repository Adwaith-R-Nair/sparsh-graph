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
                  private val cfg: TraceConfig = TraceConfig()) {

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

    // Stroke capture for draw mode. Grows by doubling, so a normal stroke never allocates.
    private var sx = FloatArray(4096)
    private var sy = FloatArray(4096)
    private var sn = 0

    fun attach(scene: Scene, viewW: Int, viewH: Int, xdpi: Float, ydpi: Float, densityDpi: Int, density: Float) {
        prepared = PreparedScene.build(scene, viewW, viewH, xdpi, ydpi, densityDpi, density, cfg)
        // A new graph starts with no finger position: answers must not use the last graph's.
        lastFingerXN = Float.NaN
        lastFingerYN = Float.NaN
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
        // Audio-only phones get a soft tick on reaching the line instead of a vibration.
        if (band == maxBand && lastBand < maxBand && !haptic.caps.hasVibrator) tone.blip(true)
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
                haptic.landmark()
                val role = p.lmRole[lm]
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
        shownPan = 2f * x - 1f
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
