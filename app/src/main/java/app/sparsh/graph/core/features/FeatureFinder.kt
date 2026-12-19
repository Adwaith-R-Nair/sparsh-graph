package app.sparsh.graph.core.features

import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import app.sparsh.graph.core.scene.PointEl
import app.sparsh.graph.core.scene.PointRole
import sparsh.curve.CurveMath
import sparsh.curve.Feature
import sparsh.curve.FeatureType
import sparsh.curve.Pt

/** Landmarks of a curve: peaks, troughs and, when the x axis is known, where the curve crosses it. */
object FeatureFinder {
    fun find(curves: List<PathEl>, xAxisYN: Float?, params: ExtractParams = ExtractParams()): List<PointEl> {
        val all = curves.filter { it.role == PathRole.CURVE }.flatMap { it.points }
        val out = ArrayList<PointEl>()
        var k = 0
        fun add(role: PointRole, x: Float, y: Float) {
            out += PointEl("k${++k}", role, Pt(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)))
        }
        for (f in distinct(all, CurveMath.findPeaks(all, params.peakProminence), 1f, params.peakProminence)) add(PointRole.PEAK, f.x, f.y)
        for (f in distinct(all, CurveMath.findPeaks(all, params.peakProminence, invert = true), -1f, params.peakProminence)) {
            add(PointRole.TROUGH, f.x, f.y)
        }
        if (xAxisYN != null) {
            for (f in CurveMath.findCrossings(all, xAxisYN, params.crossDeadband)) {
                if (f.type == FeatureType.X_CROSSING) add(PointRole.X_CROSSING, f.x, f.y)
            }
        }
        return out
    }

    /**
     * Two neighbouring peaks with no real dip between them are one peak: a flat or slightly dented top
     * gives two samples of the same height, and each of them looks prominent on its own.
     * sign is 1 for peaks and -1 for troughs. The higher of the two is kept.
     */
    private fun distinct(all: List<Pt>, found: List<Feature>, sign: Float, minDip: Float): List<Feature> {
        val out = ArrayList<Feature>()
        for (f in found.sortedBy { it.x }) {
            val last = out.lastOrNull()
            if (last == null) { out += f; continue }
            var low = Float.MAX_VALUE
            for (p in all) if (p.x > last.x && p.x < f.x) low = minOf(low, sign * p.y)
            val dip = minOf(sign * last.y, sign * f.y) - low
            if (low != Float.MAX_VALUE && dip >= minDip) { out += f; continue }
            if (sign * f.y > sign * last.y) out[out.size - 1] = f
        }
        return out
    }
}
