package app.sparsh.graph.core.extract

import app.sparsh.graph.core.scene.RectPx
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One connected blob of ink. Box edges are inclusive working pixels.
 * leftRow and rightRow are the median ink rows in the blob's first and last column.
 * leftSlope and rightSlope say how fast the stroke is climbing or falling at those ends, in rows per column.
 * split is the share of its columns that hold two or more strokes, and swings counts how often its height goes up
 * and down (see Columns.swings): both are high for writing and near zero for a curve.
 */
data class Piece(
    val id: Int, val left: Int, val top: Int, val right: Int, val bottom: Int,
    val area: Int, val leftRow: Float, val rightRow: Float,
    val leftSlope: Float = 0f, val rightSlope: Float = 0f, val split: Float = 0f, val swings: Int = 0)

/** The x axis as found in the photo: its row and its first and last column, in working pixels. */
data class AxisLine(val row: Float, val from: Int, val to: Int)

sealed interface ChainOutcome {
    /** The pieces of the chosen curve, left to right. */
    data class Curve(val pieces: List<Piece>) : ChainOutcome {
        val left: Int get() = pieces.minOf { it.left }
        val right: Int get() = pieces.maxOf { it.right }
    }
    data object NoCurveWideEnough : ChainOutcome
    data object TwoSimilarCurves : ChainOutcome
    /** A curve was found, but more ink of the same kind lies beside it: probably the rest of it, cut off. */
    data object BrokenCurve : ChainOutcome
}

/** Picks the curve out of the ink blobs: a curve cut by an axis or grid line is several blobs in a row. */
object Chaining {

    /** Big enough, and centred inside the axes box grown by the margin. No axes box: size only. */
    fun candidates(pieces: List<Piece>, w: Int, h: Int, axesBox: RectPx?, p: ExtractParams, axis: AxisLine? = null): List<Piece> {
        val minArea = p.minPieceAreaFrac * w * h
        val mx = (p.axesBoxMarginFrac * w).toFloat()
        val my = (p.axesBoxMarginFrac * h).toFloat()
        return pieces.filter { pc ->
            if (pc.area < minArea || isWriting(pc, pieces, w, h, p, axis)) return@filter false
            // a thumb, the table or the cut-off edge of the sheet: the drawing itself lies inside the photo
            if (p.dropBorderPieces && (pc.left <= 0 || pc.top <= 0 || pc.right >= w - 1 || pc.bottom >= h - 1)) return@filter false
            if (axesBox == null) return@filter true
            val cx = (pc.left + pc.right) / 2f
            val cy = (pc.top + pc.bottom) / 2f
            cx >= axesBox.left - mx && cx <= axesBox.right + mx && cy >= axesBox.top - my && cy <= axesBox.bottom + my
        }
    }

    /**
     * Greedy left-to-right joining. B joins the chain ending in A when the gap is small and B starts
     * where A was heading: across a break in a steep stroke the end rows themselves can be far apart.
     */
    fun chains(cands: List<Piece>, w: Int, h: Int, p: ExtractParams, axis: AxisLine? = null): List<List<Piece>> {
        val axisRow = axis?.row
        val gapMax = p.chainGapFrac * w
        val dyMax = p.chainDyFrac * h
        val axisGapMax = p.axisJoinGapFrac * w
        val axisTol = p.axisJoinTolFrac * h
        val out = ArrayList<ArrayList<Piece>>()
        for (b in cands.sortedBy { it.left }) {
            var best: ArrayList<Piece>? = null
            var bestCost = Double.MAX_VALUE
            for (c in out) {
                val a = c.last()
                val gap = (b.left - a.right).toDouble()
                val heading = if (gap > 0) (a.rightSlope + b.leftSlope) / 2f * gap.toFloat() else 0f
                val dy = abs(b.leftRow - (a.rightRow + heading)).toDouble()
                // A curve that comes down to the x axis and runs along it for a while (a parabola touching it)
                // is erased with the axis there: both pieces end on the axis row, however far apart.
                // The arrowhead at the end of the axis also sits on that row, but it is no part of the curve.
                val alongAxis = axisRow != null && gap > 0 && gap <= axisGapMax &&
                    abs(a.rightRow - axisRow) <= axisTol && abs(b.leftRow - axisRow) <= axisTol &&
                    !besideAxis(a, axis, w, h, p) && !besideAxis(b, axis, w, h, p)
                // a small overlap is normal where a steep stroke is cut by a horizontal line
                if (!alongAxis && (gap > gapMax || gap < -gapMax || dy > dyMax)) continue
                val cost = abs(gap) + if (alongAxis) abs(b.leftRow - a.rightRow).toDouble() else dy
                if (cost < bestCost) { bestCost = cost; best = c }
            }
            if (best != null) best.add(b) else out.add(arrayListOf(b))
        }
        return out
    }

    /**
     * True for small ink that belongs to the x axis and not to the curve: the arrowhead at its end, or a number
     * below it. Both stay close to the axis. So does the tail of a dying wave, but that starts or ends on the
     * axis row itself and is not at the very end of the axis.
     */
    private fun besideAxis(pc: Piece, axis: AxisLine, w: Int, h: Int, p: ExtractParams): Boolean {
        if (max(abs(pc.top - axis.row), abs(pc.bottom - axis.row)) > p.axisLeaveFrac * h) return false
        val centre = (pc.left + pc.right) / 2
        val arrowhead = pc.right - pc.left < ARROWHEAD_FRAC * w &&
            min(abs(centre - axis.from), abs(centre - axis.to)) <= ARROWHEAD_FRAC * w
        val onAxis = min(abs(pc.leftRow - axis.row), abs(pc.rightRow - axis.row)) <= p.axisJoinTolFrac * h
        return arrowhead || !onAxis
    }

    /** A word or a number beside the curve: strokes stand over each other, or the ink swells and shrinks letter by letter. */
    private fun isWriting(pc: Piece, all: List<Piece>, w: Int, h: Int, p: ExtractParams, axis: AxisLine?): Boolean {
        val columns = pc.right - pc.left + 1
        if (p.writingSplit <= 0.0 || columns >= p.writingWidthFrac * w) return false
        if (pc.split >= p.writingSplit) return true
        return pc.swings >= MIN_SWINGS && pc.swings * w >= p.writingSwings * columns && !carriesOnAcrossAxis(pc, all, w, h, p, axis)
    }

    /**
     * True for the short end of a line that was cut where it crosses the x axis. Its cut end and an arrowhead can
     * make it swell and shrink as a word does, but it starts on the axis, right where a wide piece stopped, and on
     * the way that piece was going.
     */
    private fun carriesOnAcrossAxis(pc: Piece, all: List<Piece>, w: Int, h: Int, p: ExtractParams, axis: AxisLine?): Boolean {
        if (axis == null) return false
        val tol = p.axisJoinTolFrac * h
        val gapMax = p.chainGapFrac * w
        return all.any { q ->
            if (q.id == pc.id || q.right - q.left < p.writingWidthFrac * w) return@any false
            val after = pc.left - q.right
            val before = q.left - pc.right
            (abs(after) <= gapMax && abs(pc.leftRow - axis.row) <= tol && abs(q.rightRow - axis.row) <= tol &&
                abs(pc.leftRow - (q.rightRow + q.rightSlope * after)) <= tol) ||
                (abs(before) <= gapMax && abs(pc.rightRow - axis.row) <= tol && abs(q.leftRow - axis.row) <= tol &&
                    abs(pc.rightRow - (q.leftRow - q.leftSlope * before)) <= tol)
        }
    }

    private const val MIN_SWINGS = 4

    private const val ARROWHEAD_FRAC = 0.05

    private fun left(c: List<Piece>) = c.minOf { it.left }
    private fun right(c: List<Piece>) = c.maxOf { it.right }
    private fun width(c: List<Piece>) = right(c) - left(c) + 1

    /**
     * Widest chain wins, unless it is too narrow or another chain over the same x range is nearly as wide.
     * A chain that is not small and lies beside the winner's x range is taken as the rest of the same curve
     * that could not be joined (washed out by glare, erased with a line): better to ask again than to return half.
     */
    fun choose(
        chains: List<List<Piece>>, refWidth: Int, p: ExtractParams, h: Int = 0, axis: AxisLine? = null,
        dropped: List<Piece> = emptyList(), w: Int = 0): ChainOutcome {
        val best = chains.maxByOrNull { width(it) } ?: return ChainOutcome.NoCurveWideEnough
        val bw = width(best)
        if (bw < p.minChainWidthFrac * refWidth) return ChainOutcome.NoCurveWideEnough
        for (c in chains) {
            if (c === best) continue
            val overlap = min(right(c), right(best)) - max(left(c), left(best)) + 1
            if (overlap > p.twoCurveOverlap * bw && width(c) > p.twoCurveRatio * bw) return ChainOutcome.TwoSimilarCurves
        }
        if (p.strayWidthFrac > 0.0) {
            for (c in chains) {
                if (c === best) continue
                if (axis != null && h > 0 && c.all { besideAxis(it, axis, w, h, p) }) continue      // an arrowhead or an axis number
                val wc = width(c)
                val overlap = max(0, min(right(c), right(best)) - max(left(c), left(best)) + 1)
                if (overlap > p.strayOverlap * wc) continue
                if (wc >= p.strayWidthFrac * refWidth) return ChainOutcome.BrokenCurve
                // a short piece counts only when it sits where the curve was heading when it stopped
                if (h > 0 && wc >= p.strayAlignedWidthFrac * refWidth) {
                    val first = best.minBy { it.left }
                    val last = best.maxBy { it.right }
                    val a = c.minBy { it.left }
                    val b = c.maxBy { it.right }
                    val dy = if (a.left > last.right) {
                        abs(a.leftRow - (last.rightRow + last.rightSlope * (a.left - last.right)))
                    } else if (b.right < first.left) {
                        abs(b.rightRow - (first.leftRow - first.leftSlope * (first.left - b.right)))
                    } else continue
                    if (dy <= p.strayAlignedDyFrac * h) return ChainOutcome.BrokenCurve
                }
            }
        }
        if (w > 0 && h > 0 && dropped.any { continues(best, it, w, h, p) }) return ChainOutcome.BrokenCurve
        return ChainOutcome.Curve(best)
    }

    /**
     * True when a piece that was left out (outside the axes, or touching the edge of the photo) starts within a
     * joining gap of an end of the curve, at the row the curve was heading for: it is the rest of the curve.
     */
    private fun continues(best: List<Piece>, d: Piece, w: Int, h: Int, p: ExtractParams): Boolean {
        val gapMax = p.chainGapFrac * w
        val dyMax = p.chainDyFrac * h
        val last = best.maxBy { it.right }
        val first = best.minBy { it.left }
        val after = d.left - last.right
        if (after > 0 && after <= gapMax && abs(d.leftRow - (last.rightRow + last.rightSlope * after)) <= dyMax) return true
        val before = first.left - d.right
        return before > 0 && before <= gapMax && abs(d.rightRow - (first.leftRow - first.leftSlope * before)) <= dyMax
    }

    /** Steps 1 to 4 in one call. refWidth is the width the curve is measured against. */
    fun pick(
        pieces: List<Piece>, w: Int, h: Int, axesBox: RectPx?, p: ExtractParams, refWidth: Int = w,
        axis: AxisLine? = null): ChainOutcome =
        candidates(pieces, w, h, axesBox, p, axis).let { cands ->
            val minArea = p.minPieceAreaFrac * w * h
            val kept = cands.mapTo(HashSet()) { it.id }
            val dropped = pieces.filter { it.area >= minArea && it.id !in kept && !isWriting(it, pieces, w, h, p, axis) }
            choose(chains(cands, w, h, p, axis), refWidth, p, h, axis, dropped, w)
        }
}
