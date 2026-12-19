package app.sparsh.graph.core.gate

import app.sparsh.graph.core.scene.AxisCal
import app.sparsh.graph.core.scene.RectPx
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import java.math.BigDecimal
import kotlin.math.abs
import sparsh.curve.CurveMath

/** Turns numbers read next to an axis into a proposed scale. A proposal is never spoken until a teacher confirms it. */
object ScaleGate {
    private const val MIN_TICKS = 3
    private const val MAX_RMS_OF_STEP = 0.15
    /** How far a gap between two neighbouring ticks may be from what the other ticks predict, in tick steps. */
    private const val MAX_GAP_ERROR = 0.2
    const val MIN_MARK_GAP = 0.1f

    /**
     * Straight-line fit value = a * pixel + b (pixel is cx for the x axis, cy for the y axis).
     * Returns null with fewer than 2 ticks at distinct positions. The returned ticks are sorted by
     * position with repeats dropped, and worstTick is an index into that list.
     *
     * candidate is true only when the ticks pass every one of these:
     * at least three ticks with three different values; the fit runs the usual way (values grow to the
     * right or upwards); the scatter around the fit is small against the smallest step between
     * neighbouring values; and the values are evenly stepped along their positions, see [evenlyStepped].
     * The fit alone is not enough: with three or four ticks a straight line bends to follow one misread
     * number, so the scatter stays small while the scale is far off.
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

        // One tick step: the smallest difference between neighbouring values. A misread can only make it
        // smaller, never larger, so judging against it errs towards "not a candidate".
        val step = (1 until used.size).map { abs(v[it] - v[it - 1]).toDouble() }.filter { it > 0.0 }.minOrNull() ?: 0.0
        val slopeOk = if (isX) a > 0.0 else a < 0.0       // rows grow downwards, y values grow upwards
        val candidate = used.size >= MIN_TICKS && v.distinct().size >= MIN_TICKS &&
            step > 0.0 && rms < MAX_RMS_OF_STEP * step && slopeOk && evenlyStepped(p, v, isX)
        return AxisFit(a, b, rms, used, candidate, worst)
    }

    /**
     * True when the values, taken in order of position, look like numbers written at even steps along an
     * axis. pos must be sorted and free of repeats, with at least three entries. Three rules:
     *
     * 1. Every value is larger than the one before it (going right for x, going up for y).
     * 2. Every step between neighbours is a whole multiple of the smallest step. This is checked in exact
     *    decimal arithmetic on the numbers as written, so 100, 200, 308 fails although 308 is close to 300.
     *    A multiple above one is a tick the reader skipped (0, 2, 6 has a step of two and a step of four).
     * 3. Every gap in pixels matches its multiple: the pixels per step are worked out from all the OTHER
     *    gaps, and the gap must be within [MAX_GAP_ERROR] of a step of what they predict. Leaving the gap
     *    itself out matters: one wrong value cannot then pull the yardstick towards itself.
     *
     * With ticks at even spacing no single misread value passes: rule 3 needs all steps equal, and an
     * evenly stepped row is fixed by any two of its numbers. With skipped ticks a misread still fails,
     * unless five or more numbers in a row were skipped beside it and it lands exactly on the value that
     * makes the steps look even. (Checked by trying every one-character misread of three or four numbers
     * read from axes of up to twenty numbers: the few that pass leave the scale under a tenth off.)
     * Uneven handwriting can fail rule 3 once a number sits about a twentieth of a tick spacing off its
     * place. That is the safe side: the teacher then types the values.
     */
    internal fun evenlyStepped(pos: FloatArray, values: FloatArray, isX: Boolean): Boolean {
        val n = pos.size
        if (n < MIN_TICKS || values.size != n) return false
        // Walk in the direction the values should grow: left to right for x, bottom to top for y.
        val order = if (isX) (0 until n).toList() else (n - 1 downTo 0).toList()
        val written = order.map { BigDecimal(values[it].toString()) }      // the shortest decimal that gives this float
        val steps = (1 until n).map { written[it].subtract(written[it - 1]) }
        if (steps.any { it.signum() <= 0 }) return false
        val smallest = steps.minOrNull() ?: return false
        if (steps.any { it.remainder(smallest).signum() != 0 }) return false
        val multiple = steps.map { it.divideToIntegralValue(smallest).toDouble() }
        val gap = (1 until n).map { abs(pos[order[it]].toDouble() - pos[order[it - 1]]) }
        val span = gap.sum()
        val total = multiple.sum()
        for (i in gap.indices) {
            val pxPerStep = (span - gap[i]) / (total - multiple[i])
            if (!(pxPerStep > 0.0) || !(abs(gap[i] - multiple[i] * pxPerStep) < MAX_GAP_ERROR * pxPerStep)) return false
        }
        return true
    }

    /** Axis values at the plot edges. confirmedBy stays null: this is a proposal only. */
    fun propose(fit: AxisFit, plotPx: RectPx, isX: Boolean): AxisCal =
        if (isX) AxisCal(fit.a * plotPx.left + fit.b, fit.a * plotPx.right + fit.b, null)
        else AxisCal(fit.a * plotPx.bottom + fit.b, fit.a * plotPx.top + fit.b, null)

    /**
     * The scale of one axis from two marks the teacher has given values to. Positions are working pixels
     * along the axis (columns for x, rows for y); edge0 and edge1 are the plot edges that valueAt0 and
     * valueAt1 belong to (left and right, or bottom and top). Returns null when the marks are too close
     * together to carry a scale (under [MIN_MARK_GAP] of the plot), share a value, or are not finite.
     * confirmedBy stays null: the caller records who confirmed.
     */
    fun fromMarks(p1: Float, v1: Double, p2: Float, v2: Double, edge0: Float, edge1: Float): AxisCal? {
        val extent = abs(edge1 - edge0)
        if (!(p1.isFinite() && p2.isFinite() && v1.isFinite() && v2.isFinite()) || extent <= 0f) return null
        if (abs(p2 - p1) < MIN_MARK_GAP * extent || v1 == v2) return null
        val perPx = (v2 - v1) / (p2 - p1)
        return AxisCal(v1 + (edge0 - p1) * perPx, v1 + (edge1 - p1) * perPx, null)
    }

    /**
     * The read ticks that a scale does not agree with: a second opinion on the values a teacher typed.
     * A tick is returned when its value differs from what [cal] gives at the tick's own position (cx
     * between plotPx.left and plotPx.right for x, cy between plotPx.bottom and plotPx.top for y) by more
     * than half of the smallest step between the read values. The ticks do not have to be a candidate
     * fit: this is most useful exactly when they are not, for example numbers at uneven steps (1, 10,
     * 100) under a scale that can only be a straight line. Ticks come back in the order given. Fewer
     * than two ticks say nothing about a scale, so the result is then empty.
     */
    fun mismatchedTicks(cal: AxisCal, ticks: List<Tick>, plotPx: RectPx, isX: Boolean): List<Tick> {
        fun pos(t: Tick) = if (isX) t.cx else t.cy
        val edge0 = if (isX) plotPx.left else plotPx.bottom
        val edge1 = if (isX) plotPx.right else plotPx.top
        val extent = (edge1 - edge0).toDouble()
        val range = cal.valueAt1 - cal.valueAt0
        if (!extent.isFinite() || extent == 0.0 || !cal.valueAt0.isFinite() || !range.isFinite()) return emptyList()
        val read = ticks.filter { it.value.isFinite() && pos(it).isFinite() }
        if (read.size < 2) return emptyList()
        val values = read.map { it.value.toDouble() }.distinct().sorted()
        val step = (1 until values.size).minOfOrNull { values[it] - values[it - 1] }
        // The same number read at two places has no step: then anything beyond rounding counts.
        val limit = if (step != null) step / 2 else abs(range) * 1e-6
        return read.filter { t ->
            val predicted = cal.valueAt0 + (pos(t) - edge0) / extent * range
            abs(t.value - predicted) > limit
        }
    }

    /**
     * The 0 in the corner of a graph is written once for both axes, below and to the left of where they cross.
     * Its place on an axis is the crossing itself, not the middle of the written digit. pos is where the digit (or
     * a mark on it) is along the axis and crossing is where the other axis cuts it, both in working pixels. The
     * result is crossing for a 0 written within reach on the outer side, and pos for everything else.
     */
    fun atCrossing(value: Double?, pos: Float, crossing: Float?, reach: Float, isX: Boolean): Float {
        if (value != 0.0 || crossing == null) return pos
        val outside = if (isX) crossing - pos else pos - crossing
        return if (outside > 0f && outside <= reach) crossing else pos
    }

    /** [atCrossing] for every read tick of one axis. */
    fun cornerZero(ticks: List<Tick>, crossing: Float?, reach: Float, isX: Boolean): List<Tick> = ticks.map { t ->
        if (isX) t.copy(cx = atCrossing(t.value.toDouble(), t.cx, crossing, reach, true))
        else t.copy(cy = atCrossing(t.value.toDouble(), t.cy, crossing, reach, false))
    }

    /** How far outside the crossing the corner 0 may be written, as a share of the photo height. */
    const val ZERO_REACH_FRAC = 0.12f

    /**
     * Whether a typed scale needs a second look. [odd] is what [mismatchedTicks] returned for one axis and
     * [marks] are the two mark positions on it. Two disagreeing numbers are enough. One is enough when it sits
     * at a mark: the teacher typed a value for that very number, so it is a typing slip or a misread.
     */
    fun needsSecondLook(odd: List<Tick>, marks: List<Float>, plotPx: RectPx, isX: Boolean): Boolean {
        if (odd.size >= 2) return true
        val near = AT_MARK_FRAC * if (isX) plotPx.right - plotPx.left else plotPx.bottom - plotPx.top
        return odd.any { t -> marks.any { abs((if (isX) t.cx else t.cy) - it) <= near } }
    }

    private const val AT_MARK_FRAC = 0.02f

    /** True when values grow to the right (x) or upwards (y), as on every school graph. */
    fun growsTheUsualWay(cal: AxisCal): Boolean = cal.valueAt1 > cal.valueAt0

    /** No curve: RETAKE. Both axes confirmed by the teacher: VERIFIED. Everything else: SHAPE_ONLY. */
    fun decide(curveFound: Boolean, x: AxisCal?, y: AxisCal?): SceneState = when {
        !curveFound -> SceneState.RETAKE
        x?.confirmedBy == Source.TEACHER && y?.confirmedBy == Source.TEACHER -> SceneState.VERIFIED
        else -> SceneState.SHAPE_ONLY
    }
}
