package app.sparsh.graph.core.scene

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import sparsh.curve.CurveMath
import sparsh.curve.FeatureType
import sparsh.curve.Pt

/**
 * Built-in practice shapes. They are not photos: they let the trace surface be built and tried
 * without the vision pipeline, and let an evaluator with no paper try tracing in 30 seconds.
 */
object FakeScenes {
    private const val N = 256
    private val frame = Frame(
        imageW = 1200, imageH = 900, workScale = 1f,
        plotPx = RectPx(100f, 80f, 1100f, 820f),
        xAxis = null, yAxis = null, xAxisYN = null, yAxisXN = 0f)

    private fun curve(x0: Float, x1: Float, n: Int = N, f: (Float) -> Float): List<Pt> =
        List(n) { i -> val x = x0 + (x1 - x0) * i / (n - 1); Pt(x, f(x).coerceIn(0f, 1f)) }

    /** A built-in graph from curves in 0-to-1 plot coordinates (y up). Used by equations as well as the shapes below. */
    /**
     * [groups] gives each path the number of the line it belongs to (two equations drawn together); peaks,
     * dips and crossings are found per line, and each path is labelled with [groupNames] when given.
     * [crossings] are the points where lines meet, with the words to say there.
     */
    fun fromPaths(title: String, paths: List<List<Pt>>, xAxisYN: Float?, yAxisXN: Float? = 0f,
                  groups: List<Int>? = null, groupNames: List<String>? = null, crossings: List<Pair<Pt, String>> = emptyList()): Scene =
        scene(title, paths, xAxisYN, groups, groupNames, crossings).let { it.copy(frame = it.frame.copy(yAxisXN = yAxisXN)) }

    private fun scene(title: String, paths: List<List<Pt>>, xAxisYN: Float?, groups: List<Int>? = null,
                      groupNames: List<String>? = null, crossings: List<Pair<Pt, String>> = emptyList()): Scene {
        val els = ArrayList<Element>()
        val g = groups ?: List(paths.size) { 0 }
        paths.forEachIndexed { i, p -> els += PathEl("c${i + 1}", PathRole.CURVE, p, label = groupNames?.getOrNull(g[i])?.let { Label(it, "en", Source.SYNTHETIC) }) }
        var k = 0
        for (grp in g.distinct()) {
            val all = paths.filterIndexed { i, _ -> g[i] == grp }.flatten()
            for (pk in CurveMath.findPeaks(all, 0.05f)) els += PointEl("k${++k}", PointRole.PEAK, Pt(pk.x, pk.y))
            for (tr in CurveMath.findPeaks(all, 0.05f, invert = true)) els += PointEl("k${++k}", PointRole.TROUGH, Pt(tr.x, tr.y))
            if (xAxisYN != null) {
                for (cr in CurveMath.findCrossings(all, xAxisYN, 0.01f)) {
                    if (cr.type == FeatureType.X_CROSSING) els += PointEl("k${++k}", PointRole.X_CROSSING, Pt(cr.x, cr.y))
                }
            }
        }
        for ((at, words) in crossings) els += PointEl("k${++k}", PointRole.INTERSECTION, at, Label(words, "en", Source.SYNTHETIC))
        return Scene(
            kind = SceneKind.GRAPH, title = Label(title, "en", Source.SYNTHETIC),
            frame = frame.copy(xAxisYN = xAxisYN), elements = els, state = SceneState.SHAPE_ONLY)
    }

    /** Two full waves around the middle of the plot. Crosses the x axis four times. */
    fun sine(): Scene = scene(
        "Sine wave",
        listOf(curve(0.04f, 0.96f) { x -> 0.5f + 0.38f * sin(4f * PI.toFloat() * (x - 0.04f) / 0.92f) }),
        xAxisYN = 0.5f)

    /** Two unequal peaks with a dip between them: the demo shape. */
    fun twoBumps(): Scene = scene(
        "Two bumps",
        listOf(curve(0.04f, 0.96f) { x ->
            0.12f + 0.74f * bump(x, 0.30f, 0.11f) + 0.48f * bump(x, 0.72f, 0.09f)
        }),
        xAxisYN = 0.05f)

    /** A straight rising line that crosses the x axis once. */
    fun lineThroughZero(): Scene = scene(
        "Straight line",
        listOf(curve(0.05f, 0.95f, n = 64) { x -> 0.1f + 0.8f * (x - 0.05f) / 0.9f }),
        xAxisYN = 0.4f)

    /** One arch drawn with a break in the middle, stored as two paths. */
    fun withGap(): Scene {
        val f = { x: Float -> 0.15f + 0.7f * sin(PI.toFloat() * x) }
        return scene("Arch with a gap", listOf(curve(0.05f, 0.42f, 110, f), curve(0.58f, 0.95f, 110, f)), xAxisYN = 0.05f)
    }

    fun all(): List<Scene> = listOf(twoBumps(), sine(), lineThroughZero(), withGap())

    private fun bump(x: Float, centre: Float, width: Float): Float {
        val d = (x - centre) / width
        return exp(-0.5f * d * d)
    }
}
