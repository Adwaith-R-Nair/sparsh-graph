package app.sparsh.graph.core.features

import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import app.sparsh.graph.core.scene.PointEl
import app.sparsh.graph.core.scene.PointRole
import sparsh.curve.CurveMath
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
        for (f in CurveMath.findPeaks(all, params.peakProminence)) add(PointRole.PEAK, f.x, f.y)
        for (f in CurveMath.findPeaks(all, params.peakProminence, invert = true)) add(PointRole.TROUGH, f.x, f.y)
        if (xAxisYN != null) {
            for (f in CurveMath.findCrossings(all, xAxisYN, params.crossDeadband)) {
                if (f.type == FeatureType.X_CROSSING) add(PointRole.X_CROSSING, f.x, f.y)
            }
        }
        return out
    }
}
