// The hard benchmark: about 600 pretend phone photos, every one scored against its ground truth.
//
// How to run (from the repo root; it is NOT part of the fast "test" task, it takes a few minutes):
//   ./gradlew -p tools/vision-check bench
//   ./gradlew -p tools/vision-check bench -Dbench.only=table_dark,persp      (only names containing one of these)
//   ./gradlew -p tools/vision-check bench -Dbench.save=all                    (keep the mask pictures of every photo)
//   ./gradlew -p tools/vision-check bench -Dparams=threshC=15                 (try a parameter over the whole set)
//   ./gradlew -p tools/vision-check bench -Dbench.maxWrongOk=0                (fail the task above this many wrong Ok)
// Output, in tools/vision-check/build/vision-debug/bench:
//   table.txt     outcome counts per degradation and per shape, then every photo that was not correct
//   results.txt   one line per photo with all the measurements
//   <shape>__<degradation>_overlay.jpg   what was extracted (red) over the ground truth (green), half size
//
// Every photo ends in exactly one of three outcomes:
//   correct       Ok, mean error at most 0.03 of the plot height, at least 0.9 of the curve covered,
//                 no more than 0.1 of extra length beyond its ends, right number of peaks and troughs
//   honest retake a Retake result
//   wrong Ok      Ok, but outside those limits. This is the number that matters: the student cannot see it is wrong.
//
// All of this is synthetic. The photos are drawings pushed through a camera model, not photographs.
package app.sparsh.graph.visiontest

import app.sparsh.graph.core.scene.FrameMath
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.vision.pipeline.CurvePipeline
import app.sparsh.graph.vision.pipeline.PipelineResult
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import sparsh.curve.CurveMath
import sparsh.curve.Pt

class RobustnessBenchmarkTest {

    companion object {
        private val dir = File(System.getProperty("debugDir") ?: "build/vision-debug", "bench")
        const val MAX_MEAN_ERR = 0.03f
        const val MIN_COVERAGE = 0.9f
        const val MAX_EXCESS = 0.1f
        const val AXIS_OFF = 0.03f

        @BeforeClass @JvmStatic
        fun load() {
            nu.pattern.OpenCV.loadLocally()
            dir.deleteRecursively()
            dir.mkdirs()
        }
    }

    private enum class Outcome { CORRECT, RETAKE, WRONG_OK }

    private class Row(
        val shape: String, val degr: String, val outcome: Outcome, val why: String,
        val axesOff: Boolean, val line: String)

    /** The deskew turn the pipeline made, applied to a display-photo point. */
    private class Turn(deg: Double, photoW: Int, photoH: Int, private val workScale: Float) {
        private val a = Math.toRadians(deg)
        private val cx = (Math.rint(photoW.toDouble() * workScale) - 1) / 2.0
        private val cy = (Math.rint(photoH.toDouble() * workScale) - 1) / 2.0
        fun of(p: Pt): Pt {
            if (a == 0.0) return p
            val dx = p.x * workScale - cx
            val dy = p.y * workScale - cy
            return Pt(((cx + dx * cos(a) + dy * sin(a)) / workScale).toFloat(), ((cy - dx * sin(a) + dy * cos(a)) / workScale).toFloat())
        }
    }

    private fun runOne(shape: Shape, d: Degr, saveAll: Boolean): Row {
        val made = BenchScenes.make(shape, d)
        val name = "${shape.name}__${d.name}"
        val r = CurvePipeline.run(made.photo, null, CurvePipelineLaptopTest.params, keepDebug = true)
        try {
            val scene = r.scene
            if (scene == null) {
                save(name, made, r, null, true)
                val line = "%-14s %-30s RETAKE   %s %s ms=%d".format(shape.name, d.name, r.failure, r.note ?: "", r.stageMillis["total"])
                return Row(shape.name, d.name, Outcome.RETAKE, r.failure.toString(), false, line)
            }
            val f = scene.frame
            val turn = Turn(r.deskewDeg, made.photo.cols(), made.photo.rows(), f.workScale)
            // ground truth in the turned photo, as a function of x
            val gt = ArrayList<Pt>()
            for (p in made.truth) {
                val t = turn.of(p)
                if (gt.isEmpty() || t.x > gt.last().x) gt += t
            }
            val yTop = turn.of(made.yAxis.second)
            val yBottom = turn.of(made.yAxis.first)
            val plotH = hypot(yTop.x - yBottom.x, yTop.y - yBottom.y)
            val span = gt.last().x - gt.first().x

            var sum = 0f
            var worst = 0f
            var n = 0
            var covered = 0f
            var extra = 0f
            for (c in scene.curves) {
                val xs = c.points.map { FrameMath.photoX(f, FrameMath.col(f, it.x)) }
                val ys = c.points.map { FrameMath.photoY(f, FrameMath.row(f, it.y)) }
                for (i in xs.indices) {
                    if (xs[i] < gt.first().x || xs[i] > gt.last().x) continue
                    val e = abs(ys[i] - CurveMath.yAt(gt, xs[i])) / plotH
                    sum += e
                    worst = max(worst, e)
                    n++
                }
                val inside = max(0f, min(xs.last(), gt.last().x) - max(xs.first(), gt.first().x))
                covered += inside
                extra += (xs.last() - xs.first()) - inside
            }
            val meanErr = if (n == 0) 1f else sum / n
            val coverage = covered / span
            val excess = extra / span
            val pk = scene.landmarks.count { it.role == PointRole.PEAK }
            val tr = scene.landmarks.count { it.role == PointRole.TROUGH }

            // how far the reported axes are from the drawn ones, as a fraction of the plot height (diagnostic only)
            val xa = turn.of(made.xAxis.first)
            val xb = turn.of(made.xAxis.second)
            val xAxisErr = f.xAxisYN?.let { abs(FrameMath.photoY(f, FrameMath.row(f, it)) - (xa.y + xb.y) / 2f) / plotH }
            val yAxisErr = f.yAxisXN?.let { abs(FrameMath.photoX(f, FrameMath.col(f, it)) - (yTop.x + yBottom.x) / 2f) / plotH }
            val axesOff = !d.noAxes && (xAxisErr == null || yAxisErr == null || xAxisErr > AXIS_OFF || yAxisErr > AXIS_OFF)

            val faults = ArrayList<String>()
            if (meanErr > MAX_MEAN_ERR) faults += "err"
            if (coverage < MIN_COVERAGE) faults += "coverage"
            if (excess > MAX_EXCESS) faults += "excess"
            if (pk != shape.peaks) faults += "peaks"
            if (tr != shape.troughs) faults += "troughs"
            val outcome = if (faults.isEmpty()) Outcome.CORRECT else Outcome.WRONG_OK
            save(name, made, r, gt, outcome != Outcome.CORRECT || saveAll)
            val line = "%-14s %-30s %-8s meanErr=%.4f maxErr=%.4f coverage=%.2f excess=%.2f peaks=%d/%d troughs=%d/%d paths=%d deskew=%.2f xAxisErr=%s yAxisErr=%s ms=%d %s"
                .format(shape.name, d.name, outcome, meanErr, worst, coverage, excess, pk, shape.peaks, tr, shape.troughs,
                    scene.curves.size, r.deskewDeg, xAxisErr?.let { "%.3f".format(it) } ?: "none",
                    yAxisErr?.let { "%.3f".format(it) } ?: "none", r.stageMillis["total"], faults.joinToString(","))
            return Row(shape.name, d.name, outcome, faults.joinToString(","), axesOff && outcome == Outcome.CORRECT, line)
        } finally {
            r.debug?.release()
            made.photo.release()
        }
    }

    /** Half-size overlay for every photo; the pipeline's masks as well when asked. gt is in turned-photo pixels. */
    private fun save(name: String, made: Made, r: PipelineResult, gt: List<Pt>?, masks: Boolean) {
        val shown = Mat()
        if (r.deskewDeg != 0.0) CurvePipeline.rotate(made.photo, shown, r.deskewDeg) else made.photo.copyTo(shown)
        // lines are drawn on the full photo scaled so they come out about 2 px wide at half size
        val k = max(1, Math.round(shown.cols() / 800f))
        if (gt != null) polyline(shown, gt.map { Point(it.x.toDouble(), it.y.toDouble()) }, Scalar(0.0, 190.0, 0.0), 5 * k)
        val scene: Scene? = r.scene
        if (scene != null) {
            val f = scene.frame
            fun px(p: Pt) = Point(FrameMath.photoX(f, FrameMath.col(f, p.x)).toDouble(), FrameMath.photoY(f, FrameMath.row(f, p.y)).toDouble())
            Imgproc.rectangle(shown, px(Pt(0f, 1f)), px(Pt(1f, 0f)), Scalar(200.0, 120.0, 0.0), k)
            f.xAxisYN?.let { Imgproc.line(shown, px(Pt(0f, it)), px(Pt(1f, it)), Scalar(255.0, 160.0, 0.0), 2 * k) }
            f.yAxisXN?.let { Imgproc.line(shown, px(Pt(it, 0f)), px(Pt(it, 1f)), Scalar(255.0, 160.0, 0.0), 2 * k) }
            for (c in scene.curves) polyline(shown, c.points.map { px(it) }, Scalar(0.0, 0.0, 255.0), 2 * k)
            for (m in scene.landmarks) {
                val colour = when (m.role) {
                    PointRole.PEAK -> Scalar(0.0, 200.0, 255.0)
                    PointRole.TROUGH -> Scalar(255.0, 0.0, 255.0)
                    else -> Scalar(0.0, 255.0, 0.0)
                }
                Imgproc.circle(shown, px(m.at), 12 * k, colour, 3 * k)
            }
        }
        val half = Mat()
        val s = min(1.0, 800.0 / shown.cols())
        Imgproc.resize(shown, half, Size(Math.rint(shown.cols() * s), Math.rint(shown.rows() * s)), 0.0, 0.0, Imgproc.INTER_AREA)
        val q = MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 85)
        Imgcodecs.imwrite(File(dir, "${name}_overlay.jpg").path, half, q)
        shown.release(); half.release(); q.release()
        if (!masks) return
        r.debug?.let {
            Imgcodecs.imwrite(File(dir, "${name}_binary.png").path, it.binary)
            Imgcodecs.imwrite(File(dir, "${name}_axes.png").path, it.axes)
            Imgcodecs.imwrite(File(dir, "${name}_ink.png").path, it.ink)
            Imgcodecs.imwrite(File(dir, "${name}_chosen.png").path, it.chosen)
        }
    }

    private fun polyline(img: Mat, pts: List<Point>, colour: Scalar, thickness: Int) {
        val mp = MatOfPoint()
        mp.fromList(pts)
        Imgproc.polylines(img, listOf(mp), false, colour, thickness, Imgproc.LINE_AA)
        mp.release()
    }

    private fun table(title: String, keys: List<String>, rows: List<Row>, key: (Row) -> String): String {
        val sb = StringBuilder()
        sb.append("%-32s %5s %8s %7s %9s %9s\n".format(title, "n", "correct", "retake", "WRONG_OK", "axes_off"))
        for (k in keys + "TOTAL") {
            val g = if (k == "TOTAL") rows else rows.filter { key(it) == k }
            if (g.isEmpty()) continue
            sb.append("%-32s %5d %8d %7d %9d %9d\n".format(k, g.size, g.count { it.outcome == Outcome.CORRECT },
                g.count { it.outcome == Outcome.RETAKE }, g.count { it.outcome == Outcome.WRONG_OK }, g.count { it.axesOff }))
        }
        return sb.toString()
    }

    /** The drawn shapes must really have the peak and trough counts the scoring expects of them. */
    @Test fun declaredPeakCountsMatchTheDrawnShapes() {
        for (shape in BenchScenes.shapes) {
            val p = Plot.of(shape.layout, 140.0)
            val pts = (0..511).map { i ->
                val u = shape.u0 + (shape.u1 - shape.u0) * i / 511.0
                Pt(i / 511f, ((p.yBottom - p.y(shape.f(u))) / (p.yBottom - p.yTop)).toFloat())
            }
            assertEquals("${shape.name} peaks", shape.peaks, CurveMath.findPeaks(pts, 0.05f).size)
            assertEquals("${shape.name} troughs", shape.troughs, CurveMath.findPeaks(pts, 0.05f, invert = true).size)
            assertTrue("${shape.name} leaves the plot", pts.all { it.y > 0f && it.y < 1f })
        }
    }

    @Test fun benchmark() {
        val only = (System.getProperty("bench.only") ?: "").split(',').filter { it.isNotBlank() }
        val saveAll = System.getProperty("bench.save") == "all"
        val threads = System.getProperty("bench.threads")?.toIntOrNull() ?: 4
        val jobs = ArrayList<Pair<Shape, Degr>>()
        for (d in BenchScenes.degradations) for (s in BenchScenes.shapes) {
            if (!s.core && !d.probe) continue
            if (only.isNotEmpty() && only.none { d.name.contains(it) || s.name.contains(it) }) continue
            jobs += Pair(s, d)
        }
        val pool = Executors.newFixedThreadPool(threads)
        val rows = try {
            jobs.map { j -> pool.submit(Callable { runOne(j.first, j.second, saveAll) }) }.map { it.get() }
        } finally {
            pool.shutdown()
        }

        File(dir, "results.txt").writeText(rows.joinToString("\n") { it.line } + "\n")
        val sb = StringBuilder()
        sb.append("Synthetic benchmark: ${rows.size} drawn photos, params ${System.getProperty("params") ?: ""}\n")
        sb.append("correct = Ok within limits, retake = honest Retake, WRONG_OK = Ok outside limits, ")
        sb.append("axes_off = correct curve but an axis missing or more than $AXIS_OFF of the plot height away\n\n")
        sb.append(table("degradation", BenchScenes.degradations.map { it.name }, rows) { it.degr })
        sb.append("\n")
        sb.append(table("shape", BenchScenes.shapes.map { it.name }, rows) { it.shape })
        sb.append("\nWRONG_OK photos:\n")
        rows.filter { it.outcome == Outcome.WRONG_OK }.forEach { sb.append(it.line).append("\n") }
        sb.append("\nRETAKE photos:\n")
        rows.filter { it.outcome == Outcome.RETAKE }.forEach { sb.append(it.line).append("\n") }
        File(dir, "table.txt").writeText(sb.toString())
        println(sb)

        val limit = System.getProperty("bench.maxWrongOk")?.toIntOrNull()
        if (limit != null) {
            val wrong = rows.count { it.outcome == Outcome.WRONG_OK }
            assertTrue("$wrong wrong Ok results, the limit is $limit; see ${File(dir, "table.txt")}", wrong <= limit)
        }
    }
}
