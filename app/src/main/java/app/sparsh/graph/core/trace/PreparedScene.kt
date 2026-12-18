package app.sparsh.graph.core.trace

import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.RegionEl
import app.sparsh.graph.core.scene.Scene
import kotlin.math.abs
import kotlin.math.max

/** A scene laid out for one view size. Built once in attach(); read-only afterwards. */
class PreparedScene(
    val scene: Scene,
    val plotLeft: Float, val plotTop: Float, val plotW: Float, val plotH: Float,   // view px, after the inset
    val pxPerMm: Float,
    val vx: FloatArray, val vy: FloatArray,       // every CURVE (or EDGE) vertex in view px, paths concatenated in x order
    val startsPath: BooleanArray,                 // true where vertex i begins a new path, so no segment joins i-1 to i
    val vxN: FloatArray, val vyN: FloatArray,     // the same vertices, normalised, for pitch
    val lmX: FloatArray, val lmY: FloatArray, val lmRole: Array<PointRole>,   // landmarks in view px
    val regionPx: FloatArray, val regionIds: Array<String>) {                // 4 floats per region; empty for graphs

    /** True when the vertices never step back in x (always so for CURVE paths). Allows a windowed search. */
    val sortedX: Boolean = run {
        var ok = true
        for (i in 1 until vxN.size) if (vxN[i] < vxN[i - 1]) { ok = false; break }
        ok
    }

    fun xPx(xN: Float): Float = plotLeft + xN * plotW
    fun yPx(yN: Float): Float = plotTop + (1f - yN) * plotH
    fun xN(xPx: Float): Float = (xPx - plotLeft) / plotW
    fun yN(yPx: Float): Float = 1f - (yPx - plotTop) / plotH

    /** Index of the last vertex with x <= xN, or -1 when xN is left of every vertex. Needs sortedX. */
    private fun floorIndex(xN: Float): Int {
        var lo = -1
        var hi = vxN.size
        while (hi - lo > 1) {
            val mid = (lo + hi) ushr 1
            if (vxN[mid] <= xN) lo = mid else hi = mid
        }
        return lo
    }

    /** True when xN is outside the curve's x range or between two paths. Always false for unsorted (EDGE) scenes. */
    fun isGap(xN: Float): Boolean {
        val n = vxN.size
        if (n == 0) return true
        if (!sortedX) return false
        if (xN < vxN[0] || xN > vxN[n - 1]) return true
        val i = floorIndex(xN)
        if (i >= n - 1) return false
        return startsPath[i + 1] && xN > vxN[i]
    }

    /** Curve height (normalised) at xN. Clamped at the ends and bridged in a straight line across gaps. */
    fun heightAt(xN: Float): Float {
        val n = vxN.size
        if (n == 0) return 0f
        if (xN <= vxN[0]) return vyN[0]
        if (xN >= vxN[n - 1]) return vyN[n - 1]
        val i = floorIndex(xN)
        val dx = vxN[i + 1] - vxN[i]
        val t = if (dx <= 0f) 0f else (xN - vxN[i]) / dx
        return vyN[i] + t * (vyN[i + 1] - vyN[i])
    }

    companion object {
        /** Plot rectangle inside a view: left, top, width, height in px. The drawing code uses this too. */
        fun plotRect(viewW: Int, viewH: Int, density: Float, cfg: TraceConfig, out: FloatArray) {
            val inset = cfg.insetDp * density
            out[0] = inset
            out[1] = inset
            out[2] = max(1f, viewW - 2f * inset)
            out[3] = max(1f, viewH - 2f * inset)
        }

        /** Some phones report a bad xdpi; fall back to the density bucket when it is more than 30 percent off. */
        fun dpiInUse(xdpi: Float, densityDpi: Int): Float {
            val bucket = if (densityDpi > 0) densityDpi.toFloat() else 160f
            return if (xdpi <= 0f || abs(xdpi - bucket) / bucket > 0.30f) bucket else xdpi
        }

        fun pxPerMm(xdpi: Float, densityDpi: Int): Float = dpiInUse(xdpi, densityDpi) / 25.4f

        // ydpi is accepted for the diagnostics line; band distances use one scale (xdpi) for both directions.
        @Suppress("UNUSED_PARAMETER")
        fun build(scene: Scene, viewW: Int, viewH: Int, xdpi: Float, ydpi: Float,
                  densityDpi: Int, density: Float, cfg: TraceConfig): PreparedScene {
            val r = FloatArray(4)
            plotRect(viewW, viewH, density, cfg, r)
            val left = r[0]; val top = r[1]; val w = r[2]; val h = r[3]

            val allPaths = scene.elements.filterIsInstance<PathEl>()
            val curves = allPaths.filter { it.role == PathRole.CURVE && it.points.size >= 2 }
                .sortedBy { it.points.first().x }
            val paths = if (curves.isNotEmpty()) curves
                        else allPaths.filter { it.role == PathRole.EDGE && it.points.size >= 2 }

            val n = paths.sumOf { it.points.size }
            val vx = FloatArray(n); val vy = FloatArray(n)
            val vxN = FloatArray(n); val vyN = FloatArray(n)
            val starts = BooleanArray(n)
            var k = 0
            for (p in paths) {
                starts[k] = true
                for (pt in p.points) {
                    vxN[k] = pt.x; vyN[k] = pt.y
                    vx[k] = left + pt.x * w
                    vy[k] = top + (1f - pt.y) * h
                    k++
                }
            }

            val lms = scene.landmarks
            val lmX = FloatArray(lms.size) { left + lms[it].at.x * w }
            val lmY = FloatArray(lms.size) { top + (1f - lms[it].at.y) * h }
            val lmRole = Array(lms.size) { lms[it].role }

            val regions = scene.elements.filterIsInstance<RegionEl>()
            val regionPx = FloatArray(regions.size * 4)
            for ((i, rg) in regions.withIndex()) {
                regionPx[i * 4] = left + rg.bbox.left * w               // left
                regionPx[i * 4 + 1] = top + (1f - rg.bbox.top) * h      // top
                regionPx[i * 4 + 2] = left + rg.bbox.right * w          // right
                regionPx[i * 4 + 3] = top + (1f - rg.bbox.bottom) * h   // bottom
            }
            val regionIds = Array(regions.size) { regions[it].id }

            return PreparedScene(scene, left, top, w, h, pxPerMm(xdpi, densityDpi),
                vx, vy, starts, vxN, vyN, lmX, lmY, lmRole, regionPx, regionIds)
        }
    }
}
