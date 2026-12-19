package app.sparsh.graph.visiontest

import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.scene.FrameMath
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneInvariants
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.vision.pipeline.CurvePipeline
import app.sparsh.graph.vision.pipeline.PipelineFailure
import app.sparsh.graph.vision.pipeline.PipelineHint
import app.sparsh.graph.vision.pipeline.PipelineResult
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import sparsh.curve.CurveMath
import sparsh.curve.Pt

/**
 * Runs the real extraction on drawn test photos, on the laptop, with desktop OpenCV.
 * These are drawings, not photographs: passing here means the code runs and the geometry is right,
 * not that the starting values suit real paper, real light or a real phone camera.
 */
class CurvePipelineLaptopTest {

    companion object {
        private val dir = File(System.getProperty("debugDir") ?: "build/vision-debug")
        private val results = File(dir, "results.txt")
        val params: ExtractParams = overrides(ExtractParams())

        @BeforeClass @JvmStatic
        fun load() {
            nu.pattern.OpenCV.loadLocally()
            dir.mkdirs()
            results.delete()                                // one run, one results file
        }

        /**
         * -Dparams=minPieceAreaFrac=0.002,threshC=15 lets one value be tried over the whole set.
         * Any field of ExtractParams can be named.
         */
        private fun overrides(base: ExtractParams): ExtractParams {
            val wanted = (System.getProperty("params") ?: "").split(',').filter { it.contains('=') }
                .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
            if (wanted.isEmpty()) return base
            val fields = ExtractParams::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }
            for (k in wanted.keys) require(fields.any { it.name == k }) { "unknown override $k" }
            // the data class constructor takes the fields in the order they are declared
            val ctor = ExtractParams::class.java.declaredConstructors.first { it.parameterCount == fields.size }
            val args = fields.map { f ->
                f.isAccessible = true
                val v = wanted[f.name]
                when {
                    v == null -> f.get(base)
                    f.type == Int::class.javaPrimitiveType -> v.toInt()
                    f.type == Double::class.javaPrimitiveType -> v.toDouble()
                    f.type == Float::class.javaPrimitiveType -> v.toFloat()
                    f.type == Boolean::class.javaPrimitiveType -> v.toBoolean()
                    else -> error("cannot set ${f.name}")
                }
            }
            return ctor.newInstance(*args.toTypedArray()) as ExtractParams
        }
    }

    private class Measured(val meanErr: Float, val maxErr: Float, val coverage: Float, val excess: Float)

    private fun measure(scene: Scene, truth: List<Pt>): Measured {
        val f = scene.frame
        val gt = truth.map { Pt(FrameMath.xN(f, it.x * f.workScale), FrameMath.yN(f, it.y * f.workScale)) }
        val got = scene.curvePoints
        var sum = 0f
        var worst = 0f
        var n = 0
        for (p in got) {
            if (p.x < gt.first().x || p.x > gt.last().x) continue
            val e = abs(p.y - CurveMath.yAt(gt, p.x))
            sum += e
            worst = max(worst, e)
            n++
        }
        val overlap = min(got.last().x, gt.last().x) - max(got.first().x, gt.first().x)
        // how far the curve that was found runs on beyond the one that was drawn
        val excess = max(0f, got.last().x - gt.last().x) + max(0f, gt.first().x - got.first().x)
        return Measured(if (n == 0) 1f else sum / n, worst, overlap / (gt.last().x - gt.first().x), excess)
    }

    private fun save(name: String, photo: Mat, r: PipelineResult) {
        Imgcodecs.imwrite(File(dir, "${name}_photo.png").path, photo)
        r.debug?.let {
            Imgcodecs.imwrite(File(dir, "${name}_binary.png").path, it.binary)
            Imgcodecs.imwrite(File(dir, "${name}_axes.png").path, it.axes)
            Imgcodecs.imwrite(File(dir, "${name}_ink.png").path, it.ink)
            Imgcodecs.imwrite(File(dir, "${name}_chosen.png").path, it.chosen)
        }
        val scene = r.scene ?: return
        // overlay on the photo the app would show: the turned one when the pipeline deskewed
        val shown = Mat()
        if (r.deskewDeg != 0.0) CurvePipeline.rotate(photo, shown, r.deskewDeg) else photo.copyTo(shown)
        val f = scene.frame
        fun px(p: Pt) = Point(FrameMath.photoX(f, FrameMath.col(f, p.x)).toDouble(), FrameMath.photoY(f, FrameMath.row(f, p.y)).toDouble())
        Imgproc.rectangle(shown, px(Pt(0f, 1f)), px(Pt(1f, 0f)), Scalar(0.0, 170.0, 0.0), 2)
        f.xAxisYN?.let { Imgproc.line(shown, px(Pt(0f, it)), px(Pt(1f, it)), Scalar(255.0, 160.0, 0.0), 2) }
        f.yAxisXN?.let { Imgproc.line(shown, px(Pt(it, 0f)), px(Pt(it, 1f)), Scalar(255.0, 160.0, 0.0), 2) }
        for (c in scene.curves) {
            val mp = MatOfPoint()
            mp.fromList(c.points.map { px(it) })
            Imgproc.polylines(shown, listOf(mp), false, Scalar(0.0, 0.0, 255.0), 2, Imgproc.LINE_AA)
            mp.release()
        }
        for (k in scene.landmarks) {
            val colour = when (k.role) {
                PointRole.PEAK -> Scalar(0.0, 200.0, 255.0)
                PointRole.TROUGH -> Scalar(255.0, 0.0, 255.0)
                else -> Scalar(0.0, 255.0, 0.0)
            }
            Imgproc.circle(shown, px(k.at), 12, colour, 3)
        }
        Imgcodecs.imwrite(File(dir, "${name}_overlay.png").path, shown)
        shown.release()
    }

    private fun log(line: String) {
        println(line)
        results.appendText(line + "\n")
    }

    /** Runs one Ok case and checks shape error and landmark counts. */
    private fun expectCurve(
        name: String, photo: Mat, truth: List<Pt>, peaks: Int, troughs: Int, crossings: Int?,
        hint: PipelineHint? = null, maxMeanErr: Float = 0.03f, expectDeskew: Boolean = false, maxErr: Float = 1f) {
        val r = CurvePipeline.run(photo, hint, params, keepDebug = true)
        try {
            save(name, photo, r)
            val scene = r.scene
            if (scene == null) {
                log("CASE $name: FAIL got ${r.failure} ${r.note ?: ""} ms=${r.stageMillis}")
            }
            assertNotNull("$name: expected a curve, got ${r.failure} ${r.note}", scene)
            scene!!
            val m = measure(scene, truth)
            val lm = scene.landmarks
            val pk = lm.count { it.role == PointRole.PEAK }
            val tr = lm.count { it.role == PointRole.TROUGH }
            val cr = lm.count { it.role == PointRole.X_CROSSING }
            val ok = m.meanErr < maxMeanErr && m.maxErr < maxErr && m.coverage > 0.9f && m.excess < 0.05f && pk == peaks && tr == troughs &&
                (crossings == null || cr == crossings) && SceneInvariants.validate(scene).isEmpty()
            log("CASE $name: ${if (ok) "PASS" else "FAIL"} meanErr=%.4f maxErr=%.4f coverage=%.2f paths=%d peaks=%d/%d troughs=%d/%d crossings=%d/%s deskew=%.2f xAxisYN=%s yAxisXN=%s ms=%s"
                .format(m.meanErr, m.maxErr, m.coverage, scene.curves.size, pk, peaks, tr, troughs, cr, crossings ?: "-",
                    r.deskewDeg, scene.frame.xAxisYN, scene.frame.yAxisXN, r.stageMillis))
            assertEquals("$name invariants", emptyList<String>(), SceneInvariants.validate(scene))
            assertEquals("$name state", SceneState.SHAPE_ONLY, scene.state)
            assertNull("$name x calibration", scene.frame.xAxis)
            assertNull("$name y calibration", scene.frame.yAxis)
            assertEquals("$name imageW", photo.cols(), scene.frame.imageW)
            assertEquals("$name imageH", photo.rows(), scene.frame.imageH)
            assertTrue("$name mean error ${m.meanErr}", m.meanErr < maxMeanErr)
            assertTrue("$name coverage ${m.coverage}", m.coverage > 0.9f)
            assertTrue("$name worst error ${m.maxErr}", m.maxErr < maxErr)
            assertTrue("$name runs on past the drawing by ${m.excess}", m.excess < 0.05f)
            assertEquals("$name peaks", peaks, pk)
            assertEquals("$name troughs", troughs, tr)
            if (crossings != null) assertEquals("$name crossings", crossings, cr)
            if (expectDeskew) assertTrue("$name should have been deskewed", r.deskewDeg != 0.0)
        } finally {
            r.debug?.release()
            photo.release()
        }
    }

    private fun expectFailure(name: String, photo: Mat, why: PipelineFailure, hint: PipelineHint? = null) {
        val r = CurvePipeline.run(photo, hint, params, keepDebug = true)
        try {
            save(name, photo, r)
            log("CASE $name: ${if (r.failure == why) "PASS" else "FAIL"} expected $why got ${r.failure ?: "a curve"} ${r.note ?: ""} ms=${r.stageMillis}")
            assertEquals(name, why, r.failure)
            assertNull(name, r.scene)
        } finally {
            r.debug?.release()
            photo.release()
        }
    }

    // ---- shared drawings ----

    // Sine about a mid-height x axis: 3 peaks, 2 troughs, 5 crossings.
    private fun sine(s: Sketch, thickness: Int = 8, xAxisRow: Double = 600.0): List<Pt> {
        s.axes(200.0, xAxisRow, 1480.0, 140.0, 1060.0)
        return s.curve(240.0, 240.0 + 2.5 * 460.0, thickness) { x -> xAxisRow - 300.0 * Sketch.wave(x, 240.0, 460.0, 0.6) }
    }

    // Two unequal bumps above the x axis: 2 peaks, 1 trough, no crossing.
    private fun bumps(s: Sketch): List<Pt> {
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        return s.curve(260.0, 1420.0) { x -> 1020.0 - (90.0 + 620.0 * Sketch.bump(x, 560.0, 110.0) + 400.0 * Sketch.bump(x, 1050.0, 100.0)) }
    }

    @Test fun a01_sineCrossingTheAxis() {
        val s = Sketch(seed = 1)
        val truth = sine(s)
        expectCurve("01_sine", s.photo(), truth, peaks = 3, troughs = 2, crossings = 5)
    }

    @Test fun a02_twoUnequalBumps() {
        val s = Sketch(seed = 2)
        val truth = bumps(s)
        expectCurve("02_bumps", s.photo(), truth, peaks = 2, troughs = 1, crossings = 0)
    }

    @Test fun a03_titleAboveThePlot() {
        val s = Sketch(seed = 3)
        s.title("Speed of the ball", 420.0, 110.0, 1250.0)
        s.axes(200.0, 1020.0, 1480.0, 240.0)
        val truth = s.curve(260.0, 1400.0) { x -> 1020.0 - (60.0 + 560.0 * Sketch.bump(x, 820.0, 230.0)) }
        expectCurve("03_title", s.photo(), truth, peaks = 1, troughs = 0, crossings = 0)
    }

    @Test fun a04_graphPaper() {
        val s = Sketch(seed = 4)
        s.grid()
        val truth = sine(s)
        expectCurve("04_grid", s.photo(), truth, peaks = 3, troughs = 2, crossings = 5)
    }

    @Test fun a05_ruledPaper() {
        val s = Sketch(seed = 5)
        s.ruled()
        val truth = bumps(s)
        expectCurve("05_ruled", s.photo(), truth, peaks = 2, troughs = 1, crossings = 0)
    }

    @Test fun a06_chalkOnADarkBoard() {
        val s = Sketch(board = true, seed = 6)
        val truth = sine(s, thickness = 10)
        expectCurve("06_board", s.photo(), truth, peaks = 3, troughs = 2, crossings = 5)
    }

    @Test fun a07_pageTurnedFiveDegrees() {
        val s = Sketch(seed = 7)
        val truth = sine(s)
        // truth stays in page coordinates: the pipeline is expected to turn the photo back
        expectCurve("07_rotated", s.photo(rotateDeg = 5.0), truth, peaks = 3, troughs = 2, crossings = 5, expectDeskew = true)
    }

    @Test fun a08_twoStackedCurves() {
        val s = Sketch(seed = 8)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        s.curve(260.0, 1420.0) { x -> 420.0 - 140.0 * Sketch.wave(x, 260.0, 600.0, 0.0) }
        s.curve(280.0, 1400.0) { x -> 800.0 - 120.0 * Sketch.wave(x, 260.0, 520.0, 1.0) }
        expectFailure("08_two_curves", s.photo(), PipelineFailure.TWO_SIMILAR_CURVES)
    }

    @Test fun a09_axesOnly() {
        val s = Sketch(seed = 9)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        expectFailure("09_blank", s.photo(), PipelineFailure.NO_CURVE_WIDE_ENOUGH)
    }

    @Test fun a10_fixAxesHintMidAxis() {
        val s = Sketch(seed = 10)
        val truth = sine(s)
        // taps: origin, right end of the x axis, top end of the y axis
        val hint = PipelineHint(200f, 600f, 1480f, 600f, 200f, 140f)
        expectCurve("10_hint_sine", s.photo(), truth, peaks = 3, troughs = 2, crossings = 5, hint = hint)
    }

    @Test fun a11_fixAxesHintOnATiltedPage() {
        val s = Sketch(seed = 11)
        val truth = bumps(s)
        // page turned 3 degrees and never deskewed, taps a few pixels off the true ends
        val photo = s.photo(rotateDeg = 3.0)
        fun turn(x: Double, y: Double): Pair<Float, Float> {
            val a = Math.toRadians(3.0)
            val cx = (1600 - 1) / 2.0
            val cy = (1200 - 1) / 2.0
            val dx = x - cx
            val dy = y - cy
            return Pair((cx + dx * Math.cos(a) + dy * Math.sin(a)).toFloat(), (cy - dx * Math.sin(a) + dy * Math.cos(a)).toFloat())
        }
        val o = turn(200.0, 1020.0)
        val xe = turn(1480.0, 1020.0)
        val ye = turn(200.0, 140.0)
        val hint = PipelineHint(o.first + 6, o.second - 5, xe.first - 8, xe.second + 6, ye.first + 5, ye.second + 7)
        val turnedTruth = truth.map { val t = turn(it.x.toDouble(), it.y.toDouble()); Pt(t.first, t.second) }
        expectCurve("11_hint_tilted", photo, turnedTruth, peaks = 2, troughs = 1, crossings = null, hint = hint, maxMeanErr = 0.03f)
    }

    @Test fun a12_tooDark() {
        val s = Sketch(board = true, seed = 12)
        val photo = s.photo()
        val dim = Mat()
        photo.convertTo(dim, -1, 0.25, 0.0)
        photo.release()
        expectFailure("12_too_dark", dim, PipelineFailure.TOO_DARK)
    }

    @Test fun a13_thinPenOnGraphPaper() {
        val s = Sketch(seed = 13)
        s.grid()
        val truth = bumpsThin(s)
        expectCurve("13_thin_pen_grid", s.photo(), truth, peaks = 2, troughs = 1, crossings = 0)
    }

    private fun bumpsThin(s: Sketch): List<Pt> {
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        return s.curve(260.0, 1420.0, thickness = 4) { x -> 1020.0 - (90.0 + 620.0 * Sketch.bump(x, 560.0, 110.0) + 400.0 * Sketch.bump(x, 1050.0, 100.0)) }
    }

    @Test fun a15_curveDrawnWithTheSamePenAsTheAxes() {
        // nothing tells curve from axis by thickness here, so the curve is cut at every crossing and must be chained
        val s = Sketch(seed = 15)
        val truth = sine(s, thickness = 5)
        expectCurve("15_same_pen", s.photo(), truth, peaks = 3, troughs = 2, crossings = 5)
    }

    // ---- cases from the third review: marks and writing a teacher adds to a correct curve ----

    /** A parabola thrown up from the x axis, with a line dropped from its top to the axis to show the maximum height. */
    private fun withDropLine(seed: Long, lean: Double): Pair<Sketch, List<Pt>> {
        val s = Sketch(seed = seed)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        val truth = s.curve(260.0, 1360.0, amp = 1.5) { x -> 1000.0 - 450.0 * 4.0 * ((x - 260.0) / 1100.0) * (1.0 - (x - 260.0) / 1100.0) }
        s.handLine(810.0, 552.0, 810.0 + lean, 1020.0, amp = 0.5)
        return s to truth
    }

    @Test fun a30_aLineDroppedFromThePeak() {
        val (s, truth) = withDropLine(30, 0.0)
        expectCurve("30_drop_line", s.photo(), truth, peaks = 1, troughs = 0, crossings = null, maxErr = 0.03f)
    }

    @Test fun a31_aLeaningLineDroppedFromThePeak() {
        val (s, truth) = withDropLine(31, 12.0)
        expectCurve("31_drop_line_leaning", s.photo(), truth, peaks = 1, troughs = 0, crossings = null, maxErr = 0.03f)
    }

    @Test fun a32_aNameWrittenAtTheEndOfTheLine() {
        val s = Sketch(seed = 32)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        val truth = s.curve(260.0, 1240.0, amp = 1.5) { x -> 900.0 - 560.0 * (x - 260.0) / 980.0 }
        s.write("growth", 1260.0, 350.0, scale = 1.6, thickness = 4)
        expectCurve("32_label_at_end", s.photo(), truth, peaks = 0, troughs = 0, crossings = null)
    }

    @Test fun a33_aNumberBesideTheStart() {
        val s = Sketch(seed = 33)
        s.handLine(170.0, 1020.0, 1480.0, 1020.0)
        s.handLine(200.0, 1050.0, 200.0, 140.0)
        val truth = s.curve(204.0, 1380.0, amp = 1.5) { x -> 760.0 - 480.0 * (x - 204.0) / 1176.0 }
        s.write("100", 80.0, 780.0, scale = 1.6, thickness = 4)
        expectCurve("33_number_at_start", s.photo(), truth, peaks = 0, troughs = 0, crossings = null)
    }

    @Test fun a34_aNamePastTheEndOfTheAxis() {
        val s = Sketch(seed = 34)
        s.axes(200.0, 1020.0, 1400.0, 140.0)
        val truth = s.curve(260.0, 1385.0, amp = 1.5) { x -> 900.0 - 560.0 * (x - 260.0) / 1125.0 }
        s.write("growth", 1404.0, 350.0, scale = 1.6, thickness = 4)
        expectCurve("34_label_past_axis", s.photo(), truth, peaks = 0, troughs = 0, crossings = null)
    }

    @Test fun a35_aShortTangent() {
        val s = Sketch(seed = 35)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        fun f(x: Double) = 830.0 - 560.0 * ((x - 800.0) / 560.0) * ((x - 800.0) / 560.0)
        val truth = s.curve(260.0, 1340.0, amp = 1.0) { f(it) }
        val slope = -2.0 * 560.0 * 220.0 / (560.0 * 560.0)
        s.handLine(860.0, f(1020.0) - slope * 160.0, 1180.0, f(1020.0) + slope * 160.0, amp = 0.5)
        expectCurve("35_tangent", s.photo(), truth, peaks = 0, troughs = 1, crossings = null, maxErr = 0.03f)
    }

    @Test fun a36_aDampedWave() {
        val s = Sketch(seed = 36)
        s.axes(200.0, 600.0, 1480.0, 140.0, 1060.0)
        val truth = s.curve(220.0, 1420.0) { x -> 600.0 - 380.0 * Math.exp(-(x - 220.0) / 260.0) * Sketch.wave(x, 220.0, 500.0, 0.6) }
        val photo = s.photo()
        val r = CurvePipeline.run(photo, null, params, keepDebug = true)
        try {
            save("36_damped", photo, r)
            val m = r.scene?.let { measure(it, truth) }
            log("CASE 36_damped: ${if (m == null || m.coverage > 0.9f) "PASS" else "FAIL"} ${r.failure ?: "accepted"} coverage=${m?.coverage}")
            assertTrue("a shortened wave was accepted: ${m?.coverage}", m == null || m.coverage > 0.9f)
        } finally { r.debug?.release(); photo.release() }
    }

    /** Steep strokes that belong to the curve must survive the rule that removes drop lines. */
    @Test fun a37_aSquarePulse() {
        val s = Sketch(seed = 37)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        val truth = s.curve(260.0, 1400.0, amp = 1.0) { x ->
            val up = ((x - 600.0) / 16.0).coerceIn(0.0, 1.0) - ((x - 1000.0) / 16.0).coerceIn(0.0, 1.0)
            880.0 - 480.0 * up
        }
        expectCurve("37_pulse", s.photo(), truth, peaks = 1, troughs = 0, crossings = null)
    }

    @Test fun a38_aSharpSpike() {
        val s = Sketch(seed = 38)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        val truth = s.curve(260.0, 1400.0, amp = 1.0) { x -> 800.0 - 500.0 * (1.0 - Math.abs(x - 830.0) / 40.0).coerceAtLeast(0.0) }
        expectCurveOrRefusal("38_spike", s.photo(), truth, peaks = 1, troughs = 0)
    }

    // ---- cases from the fourth review ----

    /** The end of a speed-time line marked with a line down to the time axis, upright and leaning either way. */
    @Test fun a39_aLineDroppedFromTheLastPoint() {
        for ((i, lean) in listOf(0.0, 8.0, -8.0).withIndex()) {
            val s = Sketch(seed = 39L + i)
            s.axes(200.0, 1020.0, 1480.0, 140.0)
            val truth = s.curve(260.0, 1160.0, amp = 1.0) { x -> 1000.0 - 500.0 * (x - 260.0) / 900.0 }
            s.handLine(1160.0, 502.0, 1160.0 + lean, 1020.0, amp = 0.5)
            expectCurve("39_drop_at_end_$i", s.photo(), truth, peaks = 0, troughs = 0, crossings = null, maxErr = 0.04f)
        }
    }

    @Test fun a40_aLineDroppedFromTheFirstPoint() {
        val s = Sketch(seed = 40)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        val truth = s.curve(420.0, 1380.0, amp = 1.0) { x -> 500.0 + 420.0 * (x - 420.0) / 960.0 }
        s.handLine(420.0, 502.0, 414.0, 1020.0, amp = 0.5)
        expectCurve("40_drop_at_start", s.photo(), truth, peaks = 0, troughs = 0, crossings = null, maxErr = 0.04f)
    }

    /** A gentle line in the axis pen that crosses the x axis and ends in an arrow. The part below must not vanish. */
    @Test fun a41_anArrowedLineThatCrossesTheAxisNearItsEnd() {
        for (seed in 41L..48L) {
            val s = Sketch(seed = seed)
            s.axes(200.0, 700.0, 1480.0, 140.0, 1060.0)
            val slope = if (seed % 2 == 0L) 0.35 else 0.5
            val end = 1000.0 + 90.0 + 5.0 * (seed - 41)
            fun f(x: Double) = 700.0 + slope * (x - 1000.0)
            val truth = s.curve(350.0, end, thickness = 5, amp = 1.0) { f(it) }
            val a = Math.atan(slope)
            for (b in listOf(-0.5, 0.5)) s.handLine(end, f(end), end - 32.0 * Math.cos(a + b), f(end) - 32.0 * Math.sin(a + b), amp = 0.3)
            val photo = s.photo()
            val r = CurvePipeline.run(photo, null, params, keepDebug = true)
            try {
                val m = r.scene?.let { measure(it, truth) }
                val ok = m == null || m.coverage > 0.93f
                log("CASE 41_arrowed_tail_$seed: ${if (ok) "PASS" else "FAIL"} ${r.failure ?: "accepted"} coverage=${m?.coverage}")
                save("41_arrowed_tail_$seed", photo, r)
                assertTrue("a shortened line was accepted, seed $seed: ${m?.coverage}", ok)
            } finally { r.debug?.release(); photo.release() }
        }
    }

    // ---- cases from the second review: each used to give a wrong or partial curve without a word ----

    /** The app may refuse this drawing, but it must not accept a curve that is wrong or only part of the line. */
    private fun expectCurveOrRefusal(name: String, photo: Mat, truth: List<Pt>, peaks: Int, troughs: Int, hint: PipelineHint? = null) {
        val r = CurvePipeline.run(photo, hint, params, keepDebug = true)
        try {
            save(name, photo, r)
            val scene = r.scene
            if (scene == null) {
                log("CASE $name: PASS refused with ${r.failure} ${r.note ?: ""}")
                assertTrue(name, r.failure != PipelineFailure.INTERNAL_ERROR)
                return
            }
            val m = measure(scene, truth)
            val pk = scene.landmarks.count { it.role == PointRole.PEAK }
            val tr = scene.landmarks.count { it.role == PointRole.TROUGH }
            val ok = m.meanErr < 0.03f && m.coverage > 0.9f && m.excess < 0.05f && pk == peaks && tr == troughs
            log("CASE $name: ${if (ok) "PASS" else "FAIL"} accepted meanErr=%.4f coverage=%.2f excess=%.2f peaks=%d/%d troughs=%d/%d"
                .format(m.meanErr, m.coverage, m.excess, pk, peaks, tr, troughs))
            assertTrue("$name: a wrong curve was accepted", ok)
        } finally {
            r.debug?.release()
            photo.release()
        }
    }

    @Test fun a22_twoLinesThatCross() {
        val s = Sketch(seed = 22)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        s.curve(280.0, 1400.0) { x -> 900.0 - 620.0 * (x - 280.0) / 1120.0 }
        s.curve(280.0, 1400.0) { x -> 280.0 + 620.0 * (x - 280.0) / 1120.0 }
        expectFailure("22_crossing_lines", s.photo(), PipelineFailure.TWO_SIMILAR_CURVES)
    }

    @Test fun a23_aClosedShapeIsNotACurve() {
        val s = Sketch(seed = 23)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        Imgproc.ellipse(s.img, Point(840.0, 560.0), Size(480.0, 300.0), 0.0, 0.0, 360.0, s.marker, 8, Imgproc.LINE_AA)
        expectFailure("23_ellipse", s.photo(), PipelineFailure.TWO_SIMILAR_CURVES)
    }

    /** Axes that cross in the middle of the page, with the curve on both sides of the y axis. */
    private fun fourQuadrants(s: Sketch): List<Pt> {
        s.handLine(180.0, 900.0, 1500.0, 900.0)
        s.handLine(840.0, 1080.0, 840.0, 120.0)
        return s.curve(300.0, 1380.0) { x -> 840.0 - 620.0 * ((x - 840.0) / 540.0) * ((x - 840.0) / 540.0) }
    }

    @Test fun a24_originInTheMiddle() {
        val s = Sketch(seed = 24)
        val truth = fourQuadrants(s)
        expectCurve("24_middle_origin", s.photo(), truth, peaks = 0, troughs = 1, crossings = 0)
    }

    @Test fun a25_fixAxesHintWithTheOriginInTheMiddle() {
        val s = Sketch(seed = 24)
        val truth = fourQuadrants(s)
        val hint = PipelineHint(840f, 900f, 1500f, 900f, 840f, 120f)
        expectCurve("25_hint_middle_origin", s.photo(), truth, peaks = 0, troughs = 1, crossings = 0, hint = hint)
    }

    @Test fun a26_fixAxesHintDoesNotEraseAPlateau() {
        val s = Sketch(seed = 26)
        s.handLine(200.0, 1050.0, 200.0, 140.0)
        var x = 170.0
        while (x < 1480.0) { s.handLine(x, 1020.0, x + 34.0, 1020.0, thickness = 3, amp = 0.3); x += 70.0 }     // a dashed x axis
        val truth = s.curve(260.0, 1420.0, thickness = 10, amp = 1.5) { c -> if (c < 860.0) 940.0 - 540.0 * (c - 260.0) / 600.0 else 400.0 }
        val hint = PipelineHint(200f, 1020f, 1480f, 1020f, 200f, 140f)
        expectCurveOrRefusal("26_hint_plateau", s.photo(), truth, peaks = 0, troughs = 0, hint = hint)
    }

    @Test fun a27_aSolidArrowheadIsNotPartOfTheCurve() {
        val s = Sketch(seed = 27)
        s.handLine(170.0, 1000.0, 1460.0, 1000.0)
        s.handLine(200.0, 1050.0, 200.0, 140.0)
        val head = MatOfPoint(Point(1425.0, 974.0), Point(1425.0, 1026.0), Point(1482.0, 1000.0))
        Imgproc.fillConvexPoly(s.img, head, s.pen)
        head.release()
        val truth = s.curve(215.0, 1135.0) { x -> 1000.0 - 760.0 * 4.0 * ((x - 215.0) / 920.0) * (1.0 - (x - 215.0) / 920.0) }
        expectCurveOrRefusal("27_arrowhead", s.photo(), truth, peaks = 1, troughs = 0)
    }

    @Test fun a28_anAxisThatBendsAway() {
        val s = Sketch(seed = 28)
        s.handLine(200.0, 1060.0, 200.0, 140.0)
        s.handLine(170.0, 600.0, 840.0, 600.0)
        s.handLine(840.0, 600.0, 1480.0, 634.0)
        val truth = s.curve(240.0, 240.0 + 2.5 * 460.0) { x -> 600.0 - 300.0 * Sketch.wave(x, 240.0, 460.0, 0.6) }
        expectCurveOrRefusal("28_bent_axis", s.photo(), truth, peaks = 3, troughs = 2)
    }

    @Test fun a29_aThumbOverTheSecondStroke() {
        val s = Sketch(seed = 29)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        val truth = s.curve(260.0, 1420.0, liftsAt = listOf(900.0), liftPx = 14.0) { x -> 900.0 - 560.0 * (x - 260.0) / 1160.0 }
        Imgproc.circle(s.img, Point(1610.0, 420.0), 250, Scalar(120.0, 140.0, 190.0), -1, Imgproc.LINE_AA)
        expectCurveOrRefusal("29_thumb", s.photo(), truth, peaks = 0, troughs = 0)
    }

    @Test fun a16_veryWobblyAxes() {
        val s = Sketch(seed = 16)
        s.axes(200.0, 600.0, 1480.0, 140.0, 1060.0, amp = 6.0)
        val truth = s.curve(240.0, 240.0 + 2.5 * 460.0) { x -> 600.0 - 300.0 * Sketch.wave(x, 240.0, 460.0, 0.6) }
        expectCurve("16_wobbly_axes", s.photo(), truth, peaks = 3, troughs = 2, crossings = 5)
    }

    @Test fun a17_ruledPaperTurnedTheOtherWay() {
        val s = Sketch(seed = 17)
        s.ruled()
        val truth = sine(s)
        expectCurve("17_ruled_rotated", s.photo(rotateDeg = -4.0), truth, peaks = 3, troughs = 2, crossings = 5, expectDeskew = true)
    }

    @Test fun a18_shadowAcrossThePage() {
        val s = Sketch(seed = 18)
        val truth = bumps(s)
        s.castShadow()
        expectCurve("18_shadow", s.photo(), truth, peaks = 2, troughs = 1, crossings = 0)
    }

    @Test fun a19_thinPenOnRuledPaper() {
        val s = Sketch(seed = 19)
        s.ruled()
        s.axes(200.0, 600.0, 1480.0, 140.0, 1060.0)
        val truth = s.curve(240.0, 240.0 + 2.5 * 460.0, thickness = 4) { x -> 600.0 - 300.0 * Sketch.wave(x, 240.0, 460.0, 0.6) }
        expectCurve("19_thin_pen_ruled", s.photo(), truth, peaks = 3, troughs = 2, crossings = 5)
    }

    @Test fun a20_smallPhotoIsNotScaledUp() {
        val s = Sketch(w = 1000, h = 750, seed = 20)
        s.axes(120.0, 640.0, 930.0, 80.0)
        val truth = s.curve(160.0, 880.0, thickness = 6) { x -> 640.0 - (50.0 + 420.0 * Sketch.bump(x, 520.0, 150.0)) }
        expectCurve("20_small", s.photo(), truth, peaks = 1, troughs = 0, crossings = 0)
    }

    @Test fun a21_curveDrawnInFourStrokes() {
        // the pen is lifted three times, leaving breaks too wide for the closing step: the pieces must be chained
        val s = Sketch(seed = 21)
        s.axes(200.0, 1020.0, 1480.0, 140.0)
        val truth = s.curve(260.0, 1420.0, liftsAt = listOf(480.0, 800.0, 1130.0), liftPx = 34.0) { x ->
            1020.0 - (90.0 + 620.0 * Sketch.bump(x, 560.0, 110.0) + 400.0 * Sketch.bump(x, 1050.0, 100.0))
        }
        expectCurve("21_pen_lifts", s.photo(), truth, peaks = 2, troughs = 1, crossings = 0)
    }

    @Test fun a14_greyAndRgbaInputsAgree() {
        val s = Sketch(seed = 14)
        val truth = bumps(s)
        val bgr = s.photo()
        val rgba = Mat()
        Imgproc.cvtColor(bgr, rgba, Imgproc.COLOR_BGR2RGBA)
        val grey = Mat()
        Imgproc.cvtColor(bgr, grey, Imgproc.COLOR_BGR2GRAY)
        bgr.release()
        expectCurve("14_rgba", rgba, truth, peaks = 2, troughs = 1, crossings = 0)
        expectCurve("14_grey", grey, truth, peaks = 2, troughs = 1, crossings = 0)
    }
}
