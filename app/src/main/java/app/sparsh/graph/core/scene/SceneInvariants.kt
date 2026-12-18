package app.sparsh.graph.core.scene

import sparsh.curve.Pt

/** Structural checks on a Scene. An empty list means the scene is valid. */
object SceneInvariants {
    private const val EPS = 1e-4f
    private fun in01(v: Float) = v >= -EPS && v <= 1f + EPS
    private fun in01(p: Pt) = in01(p.x) && in01(p.y)

    fun validate(scene: Scene): List<String> {
        val errors = ArrayList<String>()
        val ids = scene.elements.map { it.id }
        if (ids.toSet().size != ids.size) errors += "element ids are not unique"
        val idSet = ids.toSet()

        val f = scene.frame
        if (f.plotPx.right - f.plotPx.left <= 0f || f.plotPx.bottom - f.plotPx.top <= 0f) {
            errors += "plotPx has no positive width and height"
        }
        if (!(f.workScale > 0f && f.workScale <= 1f)) errors += "workScale is outside (0, 1]"
        f.xAxisYN?.let { if (!in01(it)) errors += "xAxisYN is outside [0, 1]" }
        f.yAxisXN?.let { if (!in01(it)) errors += "yAxisXN is outside [0, 1]" }

        var lastCurveEndX = Float.NEGATIVE_INFINITY
        for (e in scene.elements) {
            when (e) {
                is PathEl -> {
                    if (e.points.size < 2) errors += "path ${e.id} has fewer than 2 points"
                    if (e.points.any { !in01(it) }) errors += "path ${e.id} has a point outside [0, 1]"
                    if (e.role == PathRole.CURVE && e.points.size >= 2) {
                        for (i in 1 until e.points.size) {
                            if (e.points[i].x <= e.points[i - 1].x) {
                                errors += "curve ${e.id} is not strictly increasing in x"
                                break
                            }
                        }
                        if (e.points.first().x < lastCurveEndX) {
                            errors += "curve ${e.id} overlaps the previous curve in x or is out of order"
                        }
                        lastCurveEndX = e.points.last().x
                    }
                    e.from?.let { if (it !in idSet) errors += "path ${e.id} starts at unknown id $it" }
                    e.to?.let { if (it !in idSet) errors += "path ${e.id} ends at unknown id $it" }
                }
                is RegionEl -> {
                    val b = e.bbox
                    if (!in01(b.left) || !in01(b.right) || !in01(b.bottom) || !in01(b.top)) {
                        errors += "region ${e.id} lies outside [0, 1]"
                    }
                }
                is PointEl -> if (!in01(e.at)) errors += "point ${e.id} lies outside [0, 1]"
            }
        }
        for (id in scene.order) if (id !in idSet) errors += "order names unknown id $id"

        if (scene.state == SceneState.VERIFIED) {
            val ok = f.xAxis?.confirmedBy == Source.TEACHER && f.yAxis?.confirmedBy == Source.TEACHER
            if (!ok) errors += "state is VERIFIED without two teacher-confirmed axes"
        }
        return errors
    }
}
