package app.sparsh.graph.core.extract

import app.sparsh.graph.core.scene.RectPx
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One connected blob of ink. Box edges are inclusive working pixels.
 * leftRow and rightRow are the median ink rows in the blob's first and last column.
 * leftSlope and rightSlope say how fast the stroke is climbing or falling at those ends, in rows per column.
 */
data class Piece(
    val id: Int, val left: Int, val top: Int, val right: Int, val bottom: Int,
    val area: Int, val leftRow: Float, val rightRow: Float,
    val leftSlope: Float = 0f, val rightSlope: Float = 0f)

sealed interface ChainOutcome {
    /** The pieces of the chosen curve, left to right. */
    data class Curve(val pieces: List<Piece>) : ChainOutcome {
        val left: Int get() = pieces.minOf { it.left }
        val right: Int get() = pieces.maxOf { it.right }
    }
    data object NoCurveWideEnough : ChainOutcome
    data object TwoSimilarCurves : ChainOutcome
}

/** Picks the curve out of the ink blobs: a curve cut by an axis or grid line is several blobs in a row. */
object Chaining {

    /** Big enough, and centred inside the axes box grown by the margin. No axes box: size only. */
    fun candidates(pieces: List<Piece>, w: Int, h: Int, axesBox: RectPx?, p: ExtractParams): List<Piece> {
        val minArea = p.minPieceAreaFrac * w * h
        val mx = (p.axesBoxMarginFrac * w).toFloat()
        val my = (p.axesBoxMarginFrac * h).toFloat()
        return pieces.filter { pc ->
            if (pc.area < minArea) return@filter false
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
    fun chains(cands: List<Piece>, w: Int, h: Int, p: ExtractParams): List<List<Piece>> {
        val gapMax = p.chainGapFrac * w
        val dyMax = p.chainDyFrac * h
        val out = ArrayList<ArrayList<Piece>>()
        for (b in cands.sortedBy { it.left }) {
            var best: ArrayList<Piece>? = null
            var bestCost = Double.MAX_VALUE
            for (c in out) {
                val a = c.last()
                val gap = (b.left - a.right).toDouble()
                val heading = if (gap > 0) (a.rightSlope + b.leftSlope) / 2f * gap.toFloat() else 0f
                val dy = abs(b.leftRow - (a.rightRow + heading)).toDouble()
                // a small overlap is normal where a steep stroke is cut by a horizontal line
                if (gap > gapMax || gap < -gapMax || dy > dyMax) continue
                val cost = abs(gap) + dy
                if (cost < bestCost) { bestCost = cost; best = c }
            }
            if (best != null) best.add(b) else out.add(arrayListOf(b))
        }
        return out
    }

    private fun left(c: List<Piece>) = c.minOf { it.left }
    private fun right(c: List<Piece>) = c.maxOf { it.right }
    private fun width(c: List<Piece>) = right(c) - left(c) + 1

    /** Widest chain wins, unless it is too narrow or another chain over the same x range is nearly as wide. */
    fun choose(chains: List<List<Piece>>, refWidth: Int, p: ExtractParams): ChainOutcome {
        val best = chains.maxByOrNull { width(it) } ?: return ChainOutcome.NoCurveWideEnough
        val bw = width(best)
        if (bw < p.minChainWidthFrac * refWidth) return ChainOutcome.NoCurveWideEnough
        for (c in chains) {
            if (c === best) continue
            val overlap = min(right(c), right(best)) - max(left(c), left(best)) + 1
            if (overlap > p.twoCurveOverlap * bw && width(c) > p.twoCurveRatio * bw) return ChainOutcome.TwoSimilarCurves
        }
        return ChainOutcome.Curve(best)
    }

    /** Steps 1 to 4 in one call. refWidth is the width the curve is measured against. */
    fun pick(pieces: List<Piece>, w: Int, h: Int, axesBox: RectPx?, p: ExtractParams, refWidth: Int = w): ChainOutcome =
        choose(chains(candidates(pieces, w, h, axesBox, p), w, h, p), refWidth, p)
}
