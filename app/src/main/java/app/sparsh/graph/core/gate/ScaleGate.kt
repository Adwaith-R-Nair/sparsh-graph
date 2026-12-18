package app.sparsh.graph.core.gate

import app.sparsh.graph.core.scene.AxisCal
import app.sparsh.graph.core.scene.RectPx
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import kotlin.math.abs
import sparsh.curve.CurveMath

/** Turns numbers read next to an axis into a proposed scale. A proposal is never spoken until a teacher confirms it. */
object ScaleGate {
    private const val MIN_TICKS = 3
    private const val MAX_RMS_OF_STEP = 0.15

    /**
     * Straight-line fit value = a * pixel + b (pixel is cx for the x axis, cy for the y axis).
     * Returns null with fewer than 2 ticks at distinct positions. The returned ticks are sorted by
     * position with repeats dropped, and worstTick is an index into that list.
     */
    fun fitAxis(ticks: List<Tick>, isX: Boolean): AxisFit? {
        fun pos(t: Tick) = if (isX) t.cx else t.cy
        val used = ticks.filter { it.value.isFinite() && pos(it).isFinite() }
            .sortedBy { pos(it) }.distinctBy { pos(it) }
        if (used.size < 2) return null
        val p = FloatArray(used.size) { pos(used[it]) }
        val v = FloatArray(used.size) { used[it].value }
        val (a, b, rms) = CurveMath.fitLine(p, v)

        var worst = 0
        var worstRes = -1.0
        for (i in used.indices) {
            val r = abs(v[i] - (a * p[i] + b))
            if (r > worstRes) { worstRes = r; worst = i }
        }

        // One tick step: the middle value of the differences between neighbouring ticks.
        val steps = (1 until used.size).map { abs(v[it] - v[it - 1]).toDouble() }.filter { it > 0.0 }.sorted()
        val step = if (steps.isEmpty()) 0.0 else steps[steps.size / 2]
        val slopeOk = if (isX) a > 0.0 else a < 0.0       // rows grow downwards, y values grow upwards
        val candidate = used.size >= MIN_TICKS && v.distinct().size >= MIN_TICKS &&
            step > 0.0 && rms < MAX_RMS_OF_STEP * step && slopeOk
        return AxisFit(a, b, rms, used, candidate, worst)
    }

    /** Axis values at the plot edges. confirmedBy stays null: this is a proposal only. */
    fun propose(fit: AxisFit, plotPx: RectPx, isX: Boolean): AxisCal =
        if (isX) AxisCal(fit.a * plotPx.left + fit.b, fit.a * plotPx.right + fit.b, null)
        else AxisCal(fit.a * plotPx.bottom + fit.b, fit.a * plotPx.top + fit.b, null)

    /** No curve: RETAKE. Both axes confirmed by the teacher: VERIFIED. Everything else: SHAPE_ONLY. */
    fun decide(curveFound: Boolean, x: AxisCal?, y: AxisCal?): SceneState = when {
        !curveFound -> SceneState.RETAKE
        x?.confirmedBy == Source.TEACHER && y?.confirmedBy == Source.TEACHER -> SceneState.VERIFIED
        else -> SceneState.SHAPE_ONLY
    }
}
