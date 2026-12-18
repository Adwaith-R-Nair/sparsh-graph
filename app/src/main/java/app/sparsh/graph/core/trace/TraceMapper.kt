package app.sparsh.graph.core.trace

import kotlin.math.pow
import kotlin.math.sqrt

/** Turns one finger position into a band, a pitch, a pan and a landmark. No allocation. */
object TraceMapper {

    fun map(p: PreparedScene, xPx: Float, yPx: Float, prevBand: Int, cfg: TraceConfig, out: TraceFrame) {
        val xN = p.xN(xPx).coerceIn(0f, 1f)
        val yN = p.yN(yPx).coerceIn(0f, 1f)
        out.xN = xN
        out.yN = yN
        out.pan = pan(xN, cfg)

        // Band from the distance to the nearest segment, in millimetres.
        val radii = cfg.radiiMm
        val nb = radii.size
        val reachPx = radii[nb - 1] * cfg.hysteresis * p.pxPerMm
        val d2 = nearestSegmentSq(p, xPx, yPx, reachPx)
        val dMm = if (d2 == Float.MAX_VALUE) Float.MAX_VALUE else sqrt(d2) / p.pxPerMm
        var band = 0
        for (k in 0 until nb) {
            if (dMm <= radii[k]) { band = nb - k; break }
        }
        // Hysteresis: a band already held is left only beyond 1.2 times its radius.
        if (band < prevBand && prevBand <= nb && dMm <= radii[nb - prevBand] * cfg.hysteresis) band = prevBand
        out.band = band

        // Pitch from the curve's height at the finger's x, not from the finger's own height.
        val sorted = p.sortedX && p.vxN.isNotEmpty()
        val inGap = p.isGap(xN)
        val h = if (sorted) p.heightAt(xN) else yN
        out.inGap = inGap
        out.freqHz = cfg.fMinHz * 2f.pow(cfg.octaves * h)
        out.gain = if (inGap) 0f else cfg.gainBase + cfg.gainSpan * band / nb

        // Nearest landmark inside the radius.
        val lmR = cfg.landmarkRadiusMm * p.pxPerMm
        var bestLm = -1
        var bestLmD = lmR * lmR
        for (i in p.lmX.indices) {
            val dx = p.lmX[i] - xPx
            val dy = p.lmY[i] - yPx
            val d = dx * dx + dy * dy
            if (d <= bestLmD) { bestLmD = d; bestLm = i }
        }
        out.landmarkIndex = bestLm

        var region = -1
        val rp = p.regionPx
        var r = 0
        while (r < p.regionIds.size) {
            val o = r * 4
            if (xPx >= rp[o] && xPx <= rp[o + 2] && yPx >= rp[o + 1] && yPx <= rp[o + 3]) { region = r; break }
            r++
        }
        out.regionIndex = region
    }

    /**
     * Stereo position for a normalised x: -panLimit at the left edge of the plot, +panLimit at the right.
     * It never reaches a full -1 or +1, so neither channel ever goes silent (see TraceConfig.panLimit).
     */
    fun pan(xN: Float, cfg: TraceConfig): Float = (2f * xN - 1f) * cfg.panLimit.coerceIn(0f, 1f)

    /** Squared distance in px to the nearest segment within reachPx of the finger's x; MAX_VALUE when none. */
    private fun nearestSegmentSq(p: PreparedScene, x: Float, y: Float, reachPx: Float): Float {
        val vx = p.vx
        val vy = p.vy
        val n = vx.size
        if (n < 2) return Float.MAX_VALUE
        val sorted = p.sortedX
        var i = 1
        if (sorted) {
            // First vertex at or right of the window's left edge; the segment ending there may reach in.
            val leftEdge = x - reachPx
            var lo = 0
            var hi = n
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (vx[mid] < leftEdge) lo = mid + 1 else hi = mid
            }
            i = if (lo < 1) 1 else lo
        }
        val rightEdge = x + reachPx
        var best = Float.MAX_VALUE
        while (i < n) {
            if (sorted && vx[i - 1] > rightEdge) break
            if (!p.startsPath[i]) {
                val d = segDistSq(x, y, vx[i - 1], vy[i - 1], vx[i], vy[i])
                if (d < best) best = d
            }
            i++
        }
        return best
    }

    private fun segDistSq(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val abx = bx - ax
        val aby = by - ay
        val len2 = abx * abx + aby * aby
        var t = if (len2 <= 0f) 0f else ((px - ax) * abx + (py - ay) * aby) / len2
        if (t < 0f) t = 0f else if (t > 1f) t = 1f
        val dx = px - (ax + t * abx)
        val dy = py - (ay + t * aby)
        return dx * dx + dy * dy
    }
}
