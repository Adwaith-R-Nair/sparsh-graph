package app.sparsh.graph.visiontest

import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan
import org.opencv.core.Mat
import org.opencv.core.Scalar
import sparsh.curve.Pt

/** The three ways the axes sit on the page. */
enum class Layout { CORNER, MID_X, CROSS }

/**
 * Where the axes are on the 1600 x 1200 page, in page pixels. u runs along the x axis and v up the
 * y axis; one unit of u is uSpan pixels and one unit of v is vSpan pixels, both measured from the origin.
 */
class Plot(
    val ox: Double, val oy: Double, val xStart: Double, val xEnd: Double,
    val yTop: Double, val yBottom: Double, val uSpan: Double, val vSpan: Double) {
    fun x(u: Double) = ox + u * uSpan
    fun y(v: Double) = oy - v * vSpan

    companion object {
        fun of(layout: Layout, yTop: Double): Plot = when (layout) {
            Layout.CORNER -> Plot(200.0, 1020.0, 170.0, 1480.0, yTop, 1050.0, 1220.0, 1020.0 - yTop - 60.0)
            Layout.MID_X -> Plot(200.0, (yTop + 1060.0) / 2, 170.0, 1480.0, yTop, 1060.0, 1220.0, (1060.0 - yTop) / 2 - 60.0)
            Layout.CROSS -> Plot(800.0, (yTop + 1060.0) / 2, 120.0, 1480.0, yTop, 1060.0, 620.0, (1060.0 - yTop) / 2 - 60.0)
        }
    }
}

/**
 * One curve: v = f(u) for u0..u1, with the number of peaks and troughs a sighted reader would count.
 * core shapes run under every degradation; the others are probes that run under a few.
 */
class Shape(
    val name: String, val layout: Layout, val u0: Double, val u1: Double,
    val peaks: Int, val troughs: Int, val equation: String, val core: Boolean = true, val f: (Double) -> Double)

/** One way of spoiling the photo, or a realistic mix of several. */
data class Degr(
    val name: String,
    val persp: Double = 0.0, val rot: Double = 0.0,
    val defocus: Boolean = false, val motion: Boolean = false, val jpeg: Int = 0, val noise: Double = 4.0,
    val glare: Boolean = false, val shadowEdge: Boolean = false, val uneven: Boolean = false, val dim: Double = 1.0,
    val pencil: Boolean = false, val whiteboard: Boolean = false, val lowres: Boolean = false,
    val table: Int = 0,                                     // 0 none, 1 dark wood, 2 checked cloth
    val thumb: Boolean = false,
    val title: Boolean = false, val equation: Boolean = false, val xyLabels: Boolean = false,
    val tickNumbers: Boolean = false, val arrows: Boolean = false,
    val handGrid: Boolean = false, val correction: Boolean = false,
    val paper: Int = 0,                                     // 0 plain, 1 ruled, 2 graph paper
    val noAxes: Boolean = false,
    val probe: Boolean = false)                             // also run on the probe shapes

/** Photo plus ground truth, all in display-photo pixels. The receiver releases the photo. */
class Made(val photo: Mat, val truth: List<Pt>, val xAxis: Pair<Pt, Pt>, val yAxis: Pair<Pt, Pt>)

object BenchScenes {

    private fun sq(v: Double) = v * v
    private fun lineAt(deg: Double): (Double) -> Double = { u -> 0.22 + tan(Math.toRadians(deg)) * 1220.0 / 820.0 * u }
    private fun ramp(t: Double) = if (t <= 0) 0.0 else if (t >= 1) 1.0 else 0.5 - 0.5 * kotlin.math.cos(PI * t)

    val shapes: List<Shape> = listOf(
        Shape("sine", Layout.MID_X, 0.03, 0.97, 3, 2, "y = sin x") { u -> 0.75 * sin(2 * PI * 2.5 * (u - 0.03) / 0.94 + 0.6) },
        Shape("bumps", Layout.CORNER, 0.05, 0.97, 2, 1, "v (m/s)") { u -> 0.11 + 0.76 * Sketch.bump(u, 0.26, 0.09) + 0.49 * Sketch.bump(u, 0.68, 0.085) },
        Shape("parabola", Layout.CORNER, 0.03, 0.97, 1, 0, "y = 4x - x2") { u -> 0.08 + 0.85 * (1 - sq((u - 0.5) / 0.47)) },
        Shape("s_curve", Layout.CORNER, 0.04, 0.97, 0, 0, "growth") { u -> 0.08 + 0.80 / (1 + exp(-(u - 0.5) * 12)) },
        Shape("steep_rise", Layout.CORNER, 0.03, 0.85, 0, 0, "y = 2^x") { u ->
            val t = (u - 0.03) / 0.82
            0.05 + 0.06 * t + 0.84 * t.pow(5.0)
        },
        Shape("flat_slope", Layout.CORNER, 0.04, 0.96, 0, 0, "y = 0.1x + 4") { u -> 0.40 + 0.10 * u },
        Shape("line", Layout.CORNER, 0.04, 0.96, 0, 0, "y = 2x + 1") { u -> 0.12 + 0.78 * u },
        Shape("from_origin", Layout.CORNER, 0.0, 0.95, 0, 0, "s = kt") { u -> 0.85 * (1 - exp(-3.2 * u)) },
        Shape("touch_x_axis", Layout.CORNER, 0.04, 0.96, 0, 1, "y = (x-3)2") { u -> 0.85 * sq((u - 0.5) / 0.46) },
        Shape("cross_axes", Layout.CROSS, -0.95, 0.95, 1, 1, "y = x3 - x") { u -> 2.6 * (u * u * u - 0.6 * u) },
        // long level stretches, which a long-line detector can take for rulings
        Shape("saturating", Layout.CORNER, 0.02, 0.96, 0, 0, "charge") { u -> 0.80 * (1 - exp(-9.0 * u)) },
        Shape("logistic", Layout.CORNER, 0.04, 0.97, 0, 0, "logistic") { u -> 0.10 + 0.76 / (1 + exp(-(u - 0.5) * 30)) },
        Shape("step_plateau", Layout.CORNER, 0.03, 0.97, 0, 0, "step") { u -> 0.20 + 0.50 * ramp((u - 0.40) / 0.20) },
        // probes for the deskew: a long straight stroke within 20 degrees of level votes for the page angle
        Shape("line_6deg", Layout.CORNER, 0.04, 0.96, 0, 0, "y = ax", core = false, f = lineAt(6.0)),
        Shape("line_12deg", Layout.CORNER, 0.04, 0.96, 0, 0, "y = ax", core = false, f = lineAt(12.0)),
        Shape("line_18deg", Layout.CORNER, 0.04, 0.96, 0, 0, "y = ax", core = false, f = lineAt(18.0)),
        // y = kx drawn from the origin itself: it touches the y axis just as the x axis does
        Shape("origin_8deg", Layout.CORNER, 0.0, 0.96, 0, 0, "y = kx", core = false) { u -> Math.tan(Math.toRadians(8.0)) * 1220.0 / 820.0 * u })

    val degradations: List<Degr> = listOf(
        Degr("clean", probe = true),
        Degr("persp4", persp = 4.0, probe = true),
        Degr("persp8", persp = 8.0, probe = true),
        Degr("persp12", persp = 12.0),
        Degr("rot5", rot = 5.0, probe = true),
        Degr("defocus", defocus = true),
        Degr("motion", motion = true),
        Degr("jpeg30", jpeg = 30),
        Degr("jpeg60", jpeg = 60),
        Degr("noise", noise = 14.0),
        Degr("glare", glare = true),
        Degr("shadow_edge", shadowEdge = true),
        Degr("uneven", uneven = true),
        Degr("dim", dim = 0.5),
        Degr("pencil", pencil = true),
        Degr("whiteboard_glossy", whiteboard = true),
        Degr("lowres", lowres = true),
        Degr("table_dark", table = 1),
        Degr("table_pattern", table = 2),
        Degr("thumb", thumb = true),
        Degr("title", title = true),
        Degr("equation", equation = true),
        Degr("xy_labels", xyLabels = true),
        Degr("tick_numbers", tickNumbers = true, probe = true),
        Degr("arrows", arrows = true),
        Degr("hand_grid", handGrid = true),
        Degr("correction", correction = true),
        Degr("ruled", paper = 1, probe = true),
        Degr("graph_paper", paper = 2),
        Degr("no_axes", noAxes = true),
        // realistic mixes
        Degr("table_dark+persp8", table = 1, persp = 8.0),
        Degr("table_dark+persp4+shadow_edge", table = 1, persp = 4.0, shadowEdge = true),
        Degr("table_pattern+persp4", table = 2, persp = 4.0),
        Degr("table_dark+thumb", table = 1, thumb = true),
        Degr("table_dark+no_axes", table = 1, noAxes = true),
        Degr("persp8+uneven", persp = 8.0, uneven = true),
        Degr("persp4+rot5", persp = 4.0, rot = 5.0),
        Degr("ruled+persp4", paper = 1, persp = 4.0),
        Degr("graph_paper+pencil", paper = 2, pencil = true),
        Degr("lowres+jpeg50", lowres = true, jpeg = 50),
        Degr("defocus+noise", defocus = true, noise = 14.0),
        Degr("motion+jpeg60", motion = true, jpeg = 60),
        Degr("dim+noise", dim = 0.5, noise = 14.0),
        Degr("shadow_edge+uneven+noise", shadowEdge = true, uneven = true, noise = 10.0),
        Degr("whiteboard_glossy+persp8", whiteboard = true, persp = 8.0),
        Degr("all_handwriting", title = true, equation = true, xyLabels = true, tickNumbers = true, arrows = true),
        Degr("typical_phone", table = 1, persp = 4.0, title = true, equation = true, xyLabels = true,
            tickNumbers = true, arrows = true, jpeg = 60))

    /** Draws the page, spoils it and returns the photo with its ground truth. Same names give the same photo. */
    fun make(shape: Shape, d: Degr): Made {
        val seed = (shape.name + "/" + d.name).hashCode().toLong()
        val rnd = Random(seed + 99)
        val s = Sketch(seed = seed, paperColour = if (d.whiteboard) Scalar(244.0, 246.0, 246.0) else null)
        when (d.paper) { 1 -> s.ruled(); 2 -> s.grid() }
        var axisT = 5
        var curveT = 8
        var gridColour = Scalar(95.0, 90.0, 90.0)
        if (d.pencil) {
            s.pen = Scalar(150.0, 150.0, 155.0); s.marker = s.pen; axisT = 3; curveT = 3
            gridColour = Scalar(175.0, 175.0, 178.0)
        }
        if (d.whiteboard) { s.pen = Scalar(110.0, 45.0, 25.0); s.marker = s.pen; axisT = 11; curveT = 14 }
        val p = Plot.of(shape.layout, if (d.title) 240.0 else 140.0)

        if (d.handGrid) {
            var k = -6
            while (k <= 9) {
                val x = p.ox + k * 150.0
                if (k != 0 && x > p.xStart + 10 && x < p.xEnd - 40) s.handLine(x, p.yBottom - 10, x, p.yTop + 40, gridColour, 2, 2.0)
                val y = p.oy + k * 140.0
                if (k != 0 && y > p.yTop + 40 && y < p.yBottom - 10) s.handLine(p.xStart + 10, y, p.xEnd - 40, y, gridColour, 2, 2.0)
                k++
            }
        }
        if (!d.noAxes) {
            s.handLine(p.xStart, p.oy, p.xEnd, p.oy, thickness = axisT)
            s.handLine(p.ox, p.yBottom, p.ox, p.yTop, thickness = axisT)
        }
        if (d.arrows) {
            val t = maxOf(2, axisT - 1)
            s.handLine(p.xEnd, p.oy, p.xEnd - 28, p.oy - 14, thickness = t, amp = 0.5)
            s.handLine(p.xEnd, p.oy, p.xEnd - 28, p.oy + 14, thickness = t, amp = 0.5)
            s.handLine(p.ox, p.yTop, p.ox - 14, p.yTop + 28, thickness = t, amp = 0.5)
            s.handLine(p.ox, p.yTop, p.ox + 14, p.yTop + 28, thickness = t, amp = 0.5)
        }
        if (d.tickNumbers) {
            var n = 1
            var x = p.ox + 200
            while (x < p.xEnd - 60) {
                s.handLine(x, p.oy - 10, x, p.oy + 10, thickness = 3, amp = 0.3)
                s.write("${n * 2}", x - 12, p.oy + 52, 1.1, 2)
                n++
                x += 200
            }
            n = 1
            var y = p.oy - 160
            while (y > p.yTop + 60) {
                s.handLine(p.ox - 10, y, p.ox + 10, y, thickness = 3, amp = 0.3)
                s.write("${n * 10}", p.ox - 78, y + 12, 1.1, 2)
                n++
                y -= 160
            }
        }
        if (d.xyLabels) {
            s.write("x", p.xEnd - 20, p.oy + 62, 1.6, 3)
            s.write("y", p.ox - 62, p.yTop + 34, 1.6, 3)
        }

        val truth = s.curve(p.x(shape.u0), p.x(shape.u1), curveT) { x -> p.y(shape.f((x - p.ox) / p.uSpan)) }

        if (d.correction) {
            // a first try the student gave up on: a short stroke beside the curve
            val uc = shape.u0 + (shape.u1 - shape.u0) * (0.3 + 0.4 * rnd.nextDouble())
            val half = 70.0 + 30.0 * rnd.nextDouble()
            var off = 80.0 + 40.0 * rnd.nextDouble()
            if (p.y(shape.f(uc)) + off > p.yBottom - 40 || (rnd.nextBoolean() && p.y(shape.f(uc)) - off > p.yTop + 40)) off = -off
            s.curve(p.x(uc) - half, p.x(uc) + half, curveT) { x -> p.y(shape.f((x - p.ox) / p.uSpan)) + off }
        }
        if (d.title) s.title("Speed of the ball", 420.0, 110.0, 1250.0)
        if (d.equation) {
            val at = clearSpot(p, truth, 340.0, 60.0, rnd)
            s.write(shape.equation, at.first, at.second)
        }

        val shot = Shot(s.img, seed)
        if (d.table != 0) shot.onTable(d.table == 2)
        if (d.thumb) shot.thumb()
        if (d.rot != 0.0) shot.rotate(d.rot)
        if (d.persp != 0.0) shot.perspective(d.persp)
        var aim: Pt? = null
        if (d.glare || d.whiteboard) {
            // the reflection sits on the curve, somewhere in its middle three fifths
            val t = truth[truth.size / 5 + rnd.nextInt(truth.size * 3 / 5)]
            aim = shot.map(t.x.toDouble(), t.y.toDouble())
        }
        shot.expose(
            uneven = d.uneven, shadowEdge = d.shadowEdge, glare = if (d.whiteboard) 2 else if (d.glare) 1 else 0,
            glareAt = aim, defocus = d.defocus, motion = d.motion, noiseSigma = d.noise, dim = d.dim)
        if (d.lowres) shot.resize(640)
        if (d.jpeg != 0) shot.jpeg(d.jpeg)

        return Made(
            shot.img, truth.map { shot.map(it.x.toDouble(), it.y.toDouble()) },
            Pair(shot.map(p.xStart, p.oy), shot.map(p.xEnd, p.oy)),
            Pair(shot.map(p.ox, p.yBottom), shot.map(p.ox, p.yTop)))
    }

    /** Baseline of a text box tw wide and th tall that keeps clear of the curve and the axes, inside the plot if it can. */
    private fun clearSpot(p: Plot, truth: List<Pt>, tw: Double, th: Double, rnd: Random): Pair<Double, Double> {
        val ok = ArrayList<Pair<Double, Double>>()
        var y = p.yTop + 110
        while (y < p.yBottom - 40) {
            var x = p.xStart + 50
            while (x + tw < p.xEnd - 40) {
                val left = x - 55
                val right = x + tw + 55
                val top = y - th - 55
                val bottom = y + 15 + 55
                val onAxes = (p.oy > top + 20 && p.oy < bottom - 20) || (p.ox > left + 20 && p.ox < right - 20)
                if (!onAxes && truth.none { it.x > left && it.x < right && it.y > top && it.y < bottom }) ok += Pair(x, y)
                x += 60
            }
            y += 60
        }
        return if (ok.isEmpty()) Pair(p.xEnd - tw - 40, p.yTop - 15) else ok[rnd.nextInt(ok.size)]
    }
}
