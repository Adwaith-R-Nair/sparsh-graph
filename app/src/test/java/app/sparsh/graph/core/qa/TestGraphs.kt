package app.sparsh.graph.core.qa

import app.sparsh.graph.core.scene.AxisCal
import app.sparsh.graph.core.scene.Element
import app.sparsh.graph.core.scene.Frame
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import app.sparsh.graph.core.scene.PointEl
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.RectPx
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneKind
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.core.scene.Source
import sparsh.curve.CurveMath
import sparsh.curve.FeatureType
import sparsh.curve.Pt

/** Small hand-made graphs for the question tests. Landmarks are found the way the app finds them. */
internal object TestGraphs {
    /** The prominence the app uses for peak and trough landmarks unless a tuning file says otherwise. */
    const val PROMINENCE = 0.05f

    fun pts(vararg xy: Float): List<Pt> {
        require(xy.size % 2 == 0)
        return List(xy.size / 2) { Pt(xy[2 * it], xy[2 * it + 1]) }
    }

    /** A SHAPE_ONLY graph with no axis values, made of one or more lines given left to right. */
    fun graph(vararg paths: List<Pt>, xAxisYN: Float? = null): Scene {
        val els = ArrayList<Element>()
        paths.forEachIndexed { i, p -> els += PathEl("c${i + 1}", PathRole.CURVE, p) }
        val all = paths.flatMap { it }
        var k = 0
        for (f in CurveMath.findPeaks(all, PROMINENCE)) els += PointEl("k${++k}", PointRole.PEAK, Pt(f.x, f.y))
        for (f in CurveMath.findPeaks(all, PROMINENCE, invert = true)) els += PointEl("k${++k}", PointRole.TROUGH, Pt(f.x, f.y))
        if (xAxisYN != null) {
            for (f in CurveMath.findCrossings(all, xAxisYN, 0.01f)) {
                if (f.type == FeatureType.X_CROSSING) els += PointEl("k${++k}", PointRole.X_CROSSING, Pt(f.x, f.y))
            }
        }
        val frame = Frame(
            imageW = 1200, imageH = 900, workScale = 1f, plotPx = RectPx(100f, 80f, 1100f, 820f),
            xAxis = null, yAxis = null, xAxisYN = xAxisYN, yAxisXN = 0f)
        return Scene(kind = SceneKind.GRAPH, frame = frame, elements = els, state = SceneState.SHAPE_ONLY)
    }

    /** The same graph after a teacher confirmed both axes: x runs x0 to x1, y runs y0 to y1 across the plot. */
    fun verified(s: Scene, x0: Double, x1: Double, y0: Double, y1: Double): Scene = s.copy(
        state = SceneState.VERIFIED,
        frame = s.frame.copy(xAxis = AxisCal(x0, x1, Source.TEACHER), yAxis = AxisCal(y0, y1, Source.TEACHER)))
}
