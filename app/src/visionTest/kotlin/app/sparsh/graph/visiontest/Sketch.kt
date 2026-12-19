package app.sparsh.graph.visiontest

import app.sparsh.graph.vision.pipeline.CurvePipeline
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import sparsh.curve.Pt

/**
 * Draws a pretend photo of a hand-drawn graph: uneven light, sensor noise, wavy pen lines.
 * Everything is in display-photo pixels. Not a real photo: it only shows the pipeline runs end to end.
 */
class Sketch(
    val w: Int = 1600, val h: Int = 1200, private val board: Boolean = false, private val seed: Long = 7,
    paperColour: Scalar? = null) {
    private val rnd = Random(seed)
    private val paper = paperColour ?: if (board) Scalar(52.0, 60.0, 48.0) else Scalar(232.0, 238.0, 240.0)
    var pen: Scalar = if (board) Scalar(225.0, 232.0, 232.0) else Scalar(45.0, 40.0, 40.0)
    var marker: Scalar = if (board) Scalar(235.0, 240.0, 240.0) else Scalar(130.0, 45.0, 30.0)
    val img: Mat = Mat(h, w, CvType.CV_8UC3, paper)

    private fun wobble(amp: Double): (Double) -> Double {
        val p1 = rnd.nextDouble() * 2 * PI
        val p2 = rnd.nextDouble() * 2 * PI
        val l1 = 180 + rnd.nextDouble() * 120
        val l2 = 60 + rnd.nextDouble() * 50
        return { t -> amp * (0.7 * sin(2 * PI * t / l1 + p1) + 0.3 * sin(2 * PI * t / l2 + p2)) }
    }

    private fun polyline(pts: List<Point>, colour: Scalar, thickness: Int) {
        val mp = MatOfPoint()
        mp.fromList(pts)
        Imgproc.polylines(img, listOf(mp), false, colour, thickness, Imgproc.LINE_AA)
        mp.release()
    }

    /** A straight stroke drawn by a slightly unsteady hand. */
    fun handLine(x0: Double, y0: Double, x1: Double, y1: Double, colour: Scalar = pen, thickness: Int = 5, amp: Double = 2.0) {
        val len = Math.hypot(x1 - x0, y1 - y0)
        val nx = -(y1 - y0) / len
        val ny = (x1 - x0) / len
        val wob = wobble(amp)
        val pts = ArrayList<Point>()
        var t = 0.0
        while (t <= len) {
            val o = wob(t)
            pts += Point(x0 + (x1 - x0) * t / len + nx * o, y0 + (y1 - y0) * t / len + ny * o)
            t += 4.0
        }
        polyline(pts, colour, thickness)
    }

    /** Axes with arrowheads, tick marks and numbers. originY is the row of the x axis. */
    fun axes(originX: Double, originY: Double, xEnd: Double, yTop: Double, yBottom: Double = originY, amp: Double = 2.0) {
        handLine(originX - 30, originY, xEnd, originY, amp = amp)
        handLine(originX, yBottom + (if (yBottom == originY) 30 else 0), originX, yTop, amp = amp)
        handLine(xEnd, originY, xEnd - 28, originY - 14, thickness = 4, amp = 0.5)
        handLine(xEnd, originY, xEnd - 28, originY + 14, thickness = 4, amp = 0.5)
        handLine(originX, yTop, originX - 14, yTop + 28, thickness = 4, amp = 0.5)
        handLine(originX, yTop, originX + 14, yTop + 28, thickness = 4, amp = 0.5)
        var n = 1
        var x = originX + 200
        while (x < xEnd - 60) {
            handLine(x, originY - 10, x, originY + 10, thickness = 3, amp = 0.3)
            Imgproc.putText(img, "${n * 2}", Point(x - 12, originY + 52), Imgproc.FONT_HERSHEY_SIMPLEX, 1.0, pen, 2, Imgproc.LINE_AA)
            n++
            x += 200
        }
        n = 1
        var y = originY - 160
        while (y > yTop + 60) {
            handLine(originX - 10, y, originX + 10, y, thickness = 3, amp = 0.3)
            Imgproc.putText(img, "${n * 10}", Point(originX - 75, y + 12), Imgproc.FONT_HERSHEY_SIMPLEX, 1.0, pen, 2, Imgproc.LINE_AA)
            n++
            y -= 160
        }
    }

    /** The curve y = f(x) for x0..x1, drawn with a thick wavy marker. Returns the line as actually drawn. */
    fun curve(
        x0: Double, x1: Double, thickness: Int = 8, amp: Double = 3.0,
        liftsAt: List<Double> = emptyList(), liftPx: Double = 0.0, f: (Double) -> Double): List<Pt> {
        val wob = wobble(amp)
        var pts = ArrayList<Point>()
        val truth = ArrayList<Pt>()
        var x = x0
        while (x <= x1) {
            val y = f(x) + wob(x)
            truth += Pt(x.toFloat(), y.toFloat())
            // the pen leaves the paper for liftPx after each lift position
            if (liftsAt.any { x > it && x < it + liftPx }) {
                if (pts.size > 1) polyline(pts, marker, thickness)
                pts = ArrayList()
            } else {
                pts += Point(x, y)
            }
            x += 2.0
        }
        if (pts.size > 1) polyline(pts, marker, thickness)
        return truth
    }

    fun title(text: String, x: Double, y: Double, underlineTo: Double) {
        Imgproc.putText(img, text, Point(x, y), Imgproc.FONT_HERSHEY_SIMPLEX, 1.6, pen, 4, Imgproc.LINE_AA)
        val wob = wobble(5.0)
        val pts = ArrayList<Point>()
        var t = x
        while (t <= underlineTo) { pts += Point(t, y + 28 + wob(t)); t += 4.0 }
        polyline(pts, pen, 6)
    }

    /** Handwriting in a script font. (x, y) is the left end of the baseline. Returns the text width in pixels. */
    fun write(text: String, x: Double, y: Double, scale: Double = 1.4, thickness: Int = 3, colour: Scalar = pen): Double {
        Imgproc.putText(img, text, Point(x, y), Imgproc.FONT_HERSHEY_SCRIPT_SIMPLEX, scale, colour, thickness, Imgproc.LINE_AA)
        return Imgproc.getTextSize(text, Imgproc.FONT_HERSHEY_SCRIPT_SIMPLEX, scale, thickness, IntArray(1)).width
    }

    /** Printed graph paper: thin light lines both ways, every fifth a little stronger. Call before drawing ink. */
    fun grid(step: Int = 40) {
        val light = Scalar(205.0, 214.0, 200.0)
        val strong = Scalar(180.0, 194.0, 176.0)
        var i = 0
        var x = step
        while (x < w) { i++; Imgproc.line(img, Point(x.toDouble(), 0.0), Point(x.toDouble(), h.toDouble()), if (i % 5 == 0) strong else light, if (i % 5 == 0) 2 else 1); x += step }
        i = 0
        var y = step
        while (y < h) { i++; Imgproc.line(img, Point(0.0, y.toDouble()), Point(w.toDouble(), y.toDouble()), if (i % 5 == 0) strong else light, if (i % 5 == 0) 2 else 1); y += step }
    }

    /** Ruled notebook paper: blue horizontal lines and a red margin. Call before drawing ink. */
    fun ruled(step: Int = 46) {
        var y = step + 20
        while (y < h) { Imgproc.line(img, Point(0.0, y.toDouble()), Point(w.toDouble(), y.toDouble()), Scalar(215.0, 190.0, 160.0), 2); y += step }
        Imgproc.line(img, Point(90.0, 0.0), Point(90.0, h.toDouble()), Scalar(170.0, 170.0, 225.0), 2)
    }

    private var shadow = false

    /** A soft-edged shadow over the lower right part of the page, like a hand or the phone itself. */
    fun castShadow() { shadow = true }

    /** Adds uneven lighting and noise, then turns the page if asked. The Sketch must not be used afterwards. */
    fun photo(rotateDeg: Double = 0.0): Mat {
        // lighting: a coarse random gain map blown up smoothly, brighter towards one corner
        val small = Mat(3, 4, CvType.CV_32F)
        val g = FloatArray(12) { i -> (0.62 + 0.30 * ((i % 4) / 3.0) + 0.08 * rnd.nextDouble()).toFloat() }
        small.put(0, 0, g)
        val gain = Mat()
        Imgproc.resize(small, gain, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_CUBIC)
        if (shadow) {
            val dark = Mat(h, w, CvType.CV_32F, Scalar(1.0))
            val corner = MatOfPoint(Point(w * 0.45, h.toDouble()), Point(w.toDouble(), h * 0.25), Point(w.toDouble(), h.toDouble()))
            Imgproc.fillConvexPoly(dark, corner, Scalar(0.62))
            Imgproc.GaussianBlur(dark, dark, Size(61.0, 61.0), 0.0)
            Core.multiply(gain, dark, gain)
            dark.release(); corner.release()
        }
        val gain3 = Mat()
        Core.merge(listOf(gain, gain, gain), gain3)
        val f = Mat()
        img.convertTo(f, CvType.CV_32FC3)
        Core.multiply(f, gain3, f)
        val noise = Mat(h, w, CvType.CV_32FC3)
        Core.setRNGSeed((seed and 0x7fffffffL).toInt())           // OpenCV's own generator, so every run draws the same noise
        Core.randn(noise, 0.0, 4.0)
        Core.add(f, noise, f)
        val lit = Mat()
        f.convertTo(lit, CvType.CV_8UC3)
        Imgproc.GaussianBlur(lit, lit, Size(3.0, 3.0), 0.0)       // a lens is never pixel sharp
        listOf(small, gain, gain3, f, noise, img).forEach { it.release() }
        if (rotateDeg == 0.0) return lit
        val turned = Mat()
        CurvePipeline.rotate(lit, turned, rotateDeg)
        lit.release()
        return turned
    }

    companion object {
        fun bump(x: Double, centre: Double, width: Double): Double {
            val d = (x - centre) / width
            return Math.exp(-0.5 * d * d)
        }
        fun wave(x: Double, x0: Double, lambda: Double, phase: Double): Double = sin(2 * PI * (x - x0) / lambda + phase)
        @Suppress("unused") fun cosine(x: Double): Double = cos(x)
    }
}
