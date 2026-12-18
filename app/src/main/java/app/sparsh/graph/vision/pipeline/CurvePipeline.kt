// Curve extraction on an OpenCV Mat. No Android types here, so the same code runs on a laptop.
// OpenCV 4.x Java API only (nothing from 5.x, nothing from ximgproc).
package app.sparsh.graph.vision.pipeline

import app.sparsh.graph.core.extract.ChainOutcome
import app.sparsh.graph.core.extract.Chaining
import app.sparsh.graph.core.extract.Columns
import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.extract.LineEraser
import app.sparsh.graph.core.extract.Piece
import app.sparsh.graph.core.features.FeatureFinder
import app.sparsh.graph.core.scene.Element
import app.sparsh.graph.core.scene.Frame
import app.sparsh.graph.core.scene.FrameMath
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import app.sparsh.graph.core.scene.RectPx
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneInvariants
import app.sparsh.graph.core.scene.SceneKind
import app.sparsh.graph.core.scene.SceneState
import app.sparsh.graph.vision.Mats
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import sparsh.curve.CurveMath
import sparsh.curve.Pt
import sparsh.curve.Thinning

/** Three taps in display-photo pixels: origin, end of the x axis, end of the y axis. Same fields as AxesHint. */
data class PipelineHint(
    val originX: Float, val originY: Float,
    val xEndX: Float, val xEndY: Float,
    val yEndX: Float, val yEndY: Float)

/** Same names as RetakeReason, kept here so this package needs no Android type. */
enum class PipelineFailure { NO_CURVE_WIDE_ENOUGH, TWO_SIMILAR_CURVES, TOO_DARK, INTERNAL_ERROR }

/** Single-channel working-size images for the debug view. The receiver must call release(). */
class PipelineDebug(val work: Mat, val binary: Mat, val axes: Mat, val ink: Mat, val chosen: Mat) {
    fun release() { work.release(); binary.release(); axes.release(); ink.release(); chosen.release() }
}

/**
 * Exactly one of scene and failure is set.
 * deskewDeg is the angle the photo was turned by before extraction, in the sense of
 * Imgproc.getRotationMatrix2D (positive = counter-clockwise on screen), 0.0 when it was not turned.
 * The scene describes the turned photo, so the caller must show CurvePipeline.rotate(photo, deskewDeg).
 */
class PipelineResult(
    val scene: Scene?, val failure: PipelineFailure?, val deskewDeg: Double,
    val stageMillis: Map<String, Long>, val debug: PipelineDebug?, val note: String? = null) {
    val isOk: Boolean get() = scene != null
}

object CurvePipeline {

    /**
     * photo: the upright display photo, 8-bit, grey, BGR (3 channels) or RGBA (4 channels). It is not changed.
     * hint: three taps from "Fix axes". With a hint the photo is never deskewed.
     */
    fun run(
        photo: Mat, hint: PipelineHint? = null, params: ExtractParams = ExtractParams(),
        keepDebug: Boolean = false, nowMillis: Long = System.currentTimeMillis()): PipelineResult {
        val clock = StageClock()
        var debug: PipelineDebug? = null
        var deskew = 0.0
        try {
            Mats().use { m ->
                // Steps 0 to 3
                var work = workGrey(m, photo, params)
                val w = work.cols()
                val h = work.rows()
                val workScale = w.toFloat() / photo.cols()
                if (tooDark(m, work, params)) {
                    clock.mark("prep")
                    return PipelineResult(null, PipelineFailure.TOO_DARK, 0.0, clock.done(), null)
                }
                var bin = binarise(m, work, params)
                clock.mark("prep")

                // Step 3b
                if (hint == null) {
                    val angle = skewAngle(m, bin, params)
                    if (angle != null && abs(angle) >= params.deskewMinDeg && abs(angle) <= params.deskewMaxDeg) {
                        val turned = m.mat()
                        rotate(work, turned, angle)
                        work = turned
                        bin = binarise(m, work, params)
                        deskew = angle
                    }
                }
                clock.mark("deskew")

                // Steps 4 and 5: find the axes, then take every long line out of the ink
                val axes = findAxes(m, bin, hint, workScale, params)
                val inkPx = ByteArray(w * h)
                bin.get(0, 0, inkPx)
                val linePx = ByteArray(w * h)
                axes.linesH.get(0, 0, linePx)
                LineEraser.erase(inkPx, linePx, w, h, true, axes.minLineH, params.lineSlack)
                axes.linesV.get(0, 0, linePx)
                LineEraser.erase(inkPx, linePx, w, h, false, axes.minLineV, params.lineSlack)
                var cut = m.own(Mat(h, w, CvType.CV_8U))
                cut.put(0, 0, inkPx)
                val removed = m.mat()                       // what was taken out, for the debug view
                Core.subtract(bin, cut, removed)
                axes.tapped?.let { tapped ->
                    val grown = m.mat()
                    Imgproc.dilate(tapped, grown, rect(m, params.axisDilate, params.axisDilate))
                    val less = m.mat()
                    Core.subtract(cut, grown, less)
                    cut = less
                    Core.bitwise_or(removed, tapped, removed)
                }
                val ink = m.mat()
                Imgproc.morphologyEx(cut, ink, Imgproc.MORPH_CLOSE, ellipse(m, params.bridgeClose))
                clock.mark("axes")

                // Step 6
                val labels = m.mat()
                val stats = m.mat()
                val centroids = m.mat()
                val count = Imgproc.connectedComponentsWithStats(ink, labels, stats, centroids, 8, CvType.CV_32S)
                val labelPx = IntArray(w * h)
                labels.get(0, 0, labelPx)
                val pieces = readPieces(stats, count, labelPx, w, h, params)
                val refWidth = axes.x?.let { it.to - it.from + 1 } ?: w
                val outcome = Chaining.pick(pieces, w, h, axes.candidateBox, params, refWidth)
                clock.mark("chain")

                val chain = when (outcome) {
                    is ChainOutcome.Curve -> outcome
                    else -> {
                        if (keepDebug) debug = PipelineDebug(work.clone(), bin.clone(), removed.clone(), ink.clone(),
                            Mat.zeros(h, w, CvType.CV_8U))
                        val why = if (outcome is ChainOutcome.TwoSimilarCurves) PipelineFailure.TWO_SIMILAR_CURVES
                                  else PipelineFailure.NO_CURVE_WIDE_ENOUGH
                        return PipelineResult(null, why, deskew, clock.done(), debug)
                    }
                }

                // Step 7: thin only the chain's own box, with a 1 px empty border
                val ids = chain.pieces.map { it.id }.toHashSet()
                val x0 = chain.left
                val x1 = chain.right
                val y0 = chain.pieces.minOf { it.top }
                val y1 = chain.pieces.maxOf { it.bottom }
                val cw = x1 - x0 + 3
                val ch = y1 - y0 + 3
                val crop = ByteArray(cw * ch)
                for (y in y0..y1) {
                    val src = y * w
                    val dst = (y - y0 + 1) * cw + 1 - x0
                    for (x in x0..x1) if (labelPx[src + x] in ids) crop[dst + x] = 1
                }
                if (keepDebug) {
                    val chosen = Mat.zeros(h, w, CvType.CV_8U)
                    val px = ByteArray(w * h)
                    for (i in labelPx.indices) if (labelPx[i] in ids) px[i] = 255.toByte()
                    chosen.put(0, 0, px)
                    debug = PipelineDebug(work.clone(), bin.clone(), removed.clone(), ink.clone(), chosen)
                }
                Thinning.zhangSuen(crop, cw, ch)
                val medians = Thinning.columnMedians(crop, cw, ch)
                clock.mark("thin")

                // Step 8
                val rows = FloatArray(w) { -1f }
                for (cx in 1 until cw - 1) if (medians[cx] >= 0) rows[cx - 1 + x0] = (medians[cx] - 1 + y0).toFloat()
                val runs = Columns.fillGaps(rows, (params.gapFillFrac * w).toInt()).filter { it.last - it.first >= 2 }
                if (runs.isEmpty()) {
                    return PipelineResult(null, PipelineFailure.NO_CURVE_WIDE_ENOUGH, deskew, clock.done(), debug)
                }
                val frame = buildFrame(photo, workScale, axes, runs, rows)
                val curves = buildCurves(frame, runs, rows, params)
                val points = FeatureFinder.find(curves, frame.xAxisYN, params)
                val elements = ArrayList<Element>(curves.size + points.size)
                elements += curves
                elements += points
                val scene = Scene(
                    kind = SceneKind.GRAPH, frame = frame, elements = elements,
                    state = SceneState.SHAPE_ONLY, createdAtMillis = nowMillis)
                clock.mark("scene")

                val broken = SceneInvariants.validate(scene)
                if (broken.isNotEmpty()) {
                    return PipelineResult(null, PipelineFailure.INTERNAL_ERROR, deskew, clock.done(), debug,
                        broken.joinToString("; "))
                }
                return PipelineResult(scene, null, deskew, clock.done(), debug)
            }
        } catch (e: Exception) {
            debug?.release()
            return PipelineResult(null, PipelineFailure.INTERNAL_ERROR, deskew, clock.done(), null, e.toString())
        }
    }

    /**
     * Turns src about its centre by deg (positive = counter-clockwise on screen), same size, edges repeated.
     * The pipeline uses this on the working image; the caller uses it on the display photo, so both agree.
     */
    fun rotate(src: Mat, dst: Mat, deg: Double) {
        val centre = Point((src.cols() - 1) / 2.0, (src.rows() - 1) / 2.0)
        val rot = Imgproc.getRotationMatrix2D(centre, deg, 1.0)
        try {
            Imgproc.warpAffine(src, dst, rot, src.size(), Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE)
        } finally {
            rot.release()
        }
    }

    // ---- steps 0 to 3 ----

    private fun workGrey(m: Mats, photo: Mat, p: ExtractParams): Mat {
        require(!photo.empty()) { "empty photo" }
        var src = photo
        if (photo.depth() != CvType.CV_8U) {
            src = m.mat()
            photo.convertTo(src, CvType.CV_8U)
        }
        val channels = src.channels()
        val grey = m.mat()
        when {
            channels == 1 -> src.copyTo(grey)
            channels != 3 && channels != 4 -> throw IllegalArgumentException("photo has $channels channels")
            p.useMinRgb -> {
                // darkest of the three colour channels: a blue or red pen reads as dark as a black one
                val planes = ArrayList<Mat>()
                Core.split(src, planes)
                planes.forEach { m.own(it) }
                Core.min(planes[0], planes[1], grey)
                Core.min(grey, planes[2], grey)
            }
            else -> Imgproc.cvtColor(src, grey, if (channels == 3) Imgproc.COLOR_BGR2GRAY else Imgproc.COLOR_RGBA2GRAY)
        }
        val longSide = max(grey.cols(), grey.rows())
        if (longSide <= p.workLongSide) return grey
        val s = p.workLongSide.toDouble() / longSide
        val work = m.mat()
        val size = Size(max(1.0, Math.rint(grey.cols() * s)), max(1.0, Math.rint(grey.rows() * s)))
        Imgproc.resize(grey, work, size, 0.0, 0.0, Imgproc.INTER_AREA)
        return work
    }

    private fun centreHistogram(m: Mats, grey: Mat): IntArray {
        val w = grey.cols()
        val h = grey.rows()
        val box = Rect(w / 4, h / 4, max(1, w / 2), max(1, h / 2))
        val crop = m.own(grey.submat(box))
        val copy = m.mat()
        crop.copyTo(copy)                                   // a submat is not continuous
        val px = ByteArray(copy.rows() * copy.cols())
        copy.get(0, 0, px)
        val hist = IntArray(256)
        for (b in px) hist[b.toInt() and 0xFF]++
        return hist
    }

    private fun tooDark(m: Mats, grey: Mat, p: ExtractParams): Boolean =
        Columns.percentile(centreHistogram(m, grey), 0.995) < p.tooDarkBelow

    /** Steps 1 to 3: polarity, flat background, adaptive threshold. Result: ink = 255. */
    private fun binarise(m: Mats, grey: Mat, p: ExtractParams): Mat {
        var norm = grey
        if (Columns.percentile(centreHistogram(m, grey), 0.5) < p.polarityMedianBelow) {
            norm = m.mat()
            Core.bitwise_not(grey, norm)                    // chalk on a board becomes dark on light
        }
        val bg = m.mat()
        Imgproc.morphologyEx(norm, bg, Imgproc.MORPH_CLOSE, ellipse(m, p.bgKernel))
        val flat = m.mat()
        Core.divide(norm, bg, flat, 255.0)
        val soft = m.mat()
        val k = odd(p.blur)
        Imgproc.GaussianBlur(flat, soft, Size(k.toDouble(), k.toDouble()), 0.0)
        val raw = m.mat()
        Imgproc.adaptiveThreshold(soft, raw, 255.0, Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
            Imgproc.THRESH_BINARY_INV, max(3, odd(p.threshBlock)), p.threshC)
        if (p.openSize < 2) return raw
        val bin = m.mat()
        Imgproc.morphologyEx(raw, bin, Imgproc.MORPH_OPEN, rect(m, p.openSize, p.openSize))
        return bin
    }

    // ---- step 3b ----

    /** Tilt of the long near-horizontal lines, as the angle rotate() needs to level them. Null: no long lines. */
    private fun skewAngle(m: Mats, bin: Mat, p: ExtractParams): Double? {
        val lines = m.mat()
        Imgproc.HoughLinesP(bin, lines, 1.0, Math.toRadians(p.houghThetaDeg), p.houghThreshold,
            bin.cols() * p.houghMinLenFrac, p.houghMaxGap)
        val n = lines.rows()
        if (n == 0) return null
        val seg = IntArray(n * 4)
        lines.get(0, 0, seg)
        val angles = ArrayList<Double>()
        val weights = ArrayList<Double>()
        for (i in 0 until n) {
            val dx = (seg[i * 4 + 2] - seg[i * 4]).toDouble()
            val dy = (seg[i * 4 + 3] - seg[i * 4 + 1]).toDouble()
            var a = Math.toDegrees(atan2(dy, dx))
            if (a > 90.0) a -= 180.0
            if (a <= -90.0) a += 180.0
            if (abs(a) <= p.deskewNearDeg) { angles += a; weights += hypot(dx, dy) }
        }
        // rows grow downwards, so a line that drops to the right has a positive angle here and
        // needs a counter-clockwise turn, which is also positive for getRotationMatrix2D
        return Columns.weightedMedian(angles.toDoubleArray(), weights.toDoubleArray())
    }

    // ---- step 4 ----

    /** pos is the row of an x axis or the column of a y axis; from and to are its extent along the axis. */
    private class Axis(val pos: Float, val from: Int, val to: Int)

    private class Axes(
        val linesH: Mat, val linesV: Mat,   // long straight lines along rows and along columns
        val minLineH: Int, val minLineV: Int,
        val tapped: Mat?,              // the two tapped lines, only with a hint
        val x: Axis?, val y: Axis?,
        val box: RectPx?,              // bounding box of the two axis segments
        val candidateBox: RectPx?)     // where a curve piece may be centred

    private fun findAxes(m: Mats, bin: Mat, hint: PipelineHint?, workScale: Float, p: ExtractParams): Axes {
        val w = bin.cols()
        val h = bin.rows()
        val linesH = m.own(Mat.zeros(h, w, CvType.CV_8U))
        val linesV = m.own(Mat.zeros(h, w, CvType.CV_8U))
        val foundX = addLines(m, bin, linesH, true, p)
        val foundY = addLines(m, bin, linesV, false, p)
        val minH = minLinePx(w, p)
        val minV = minLinePx(h, p)

        if (hint == null) {
            val box = when {
                foundX != null && foundY != null -> RectPx(
                    min(foundX.from.toFloat(), foundY.pos), min(foundY.from.toFloat(), foundX.pos),
                    max(foundX.to.toFloat(), foundY.pos), max(foundY.to.toFloat(), foundX.pos))
                else -> null
            }
            // one axis only: it still bounds the candidates along its own direction
            val cand = box ?: when {
                foundX != null -> RectPx(foundX.from.toFloat(), 0f, foundX.to.toFloat(), (h - 1).toFloat())
                foundY != null -> RectPx(0f, foundY.from.toFloat(), (w - 1).toFloat(), foundY.to.toFloat())
                else -> null
            }
            return Axes(linesH, linesV, minH, minV, null, foundX, foundY, box, cand)
        }

        // "Fix axes": the tapped lines are the axes, whatever was or was not found above
        val ox = hint.originX * workScale
        val oy = hint.originY * workScale
        val xx = hint.xEndX * workScale
        val xy = hint.xEndY * workScale
        val yx = hint.yEndX * workScale
        val yy = hint.yEndY * workScale
        val tapped = m.own(Mat.zeros(h, w, CvType.CV_8U))
        val white = Scalar(255.0)
        Imgproc.line(tapped, Point(ox.toDouble(), oy.toDouble()), Point(xx.toDouble(), xy.toDouble()), white, p.hintLineThickness)
        Imgproc.line(tapped, Point(ox.toDouble(), oy.toDouble()), Point(yx.toDouble(), yy.toDouble()), white, p.hintLineThickness)
        val xRow = ((oy + xy) / 2f).coerceIn(0f, (h - 1).toFloat())
        val yCol = ((ox + yx) / 2f).coerceIn(0f, (w - 1).toFloat())
        val xAxis = Axis(xRow, min(ox, xx).roundToInt().coerceIn(0, w - 1), max(ox, xx).roundToInt().coerceIn(0, w - 1))
        val yAxis = Axis(yCol, min(oy, yy).roundToInt().coerceIn(0, h - 1), max(oy, yy).roundToInt().coerceIn(0, h - 1))
        val left = min(ox, min(xx, yx)).coerceIn(0f, (w - 1).toFloat())
        val right = max(ox, max(xx, yx)).coerceIn(0f, (w - 1).toFloat())
        val top = min(oy, min(xy, yy)).coerceIn(0f, (h - 1).toFloat())
        val bottom = max(oy, max(xy, yy)).coerceIn(0f, (h - 1).toFloat())
        val box = RectPx(left, top, right, bottom)
        // three taps show one quadrant; mirror it below the x axis so a curve that dips under it stays a candidate
        val mirrored = RectPx(left, top, right, min((h - 1).toFloat(), max(bottom, xRow + (xRow - top))))
        return Axes(linesH, linesV, minH, minV, tapped, xAxis, yAxis, box, mirrored)
    }

    /** A row (or column) is part of a line when it holds at least this many line pixels. */
    private fun minLinePx(along: Int, p: ExtractParams): Int = max(8, (along * p.axisKernelFracFallback / 2).toInt())

    /**
     * Finds long straight lines in one direction, adds them to mask and returns the strongest as the axis.
     * The ink is first thickened across the line so a slightly wavy hand-drawn axis still counts as straight.
     * Lines are grouped into bands of neighbouring rows; the axis is the band with the most ink, which
     * prefers a thick drawn axis to a thin printed ruling even when the ruling is longer.
     */
    private fun addLines(m: Mats, bin: Mat, mask: Mat, horizontal: Boolean, p: ExtractParams): Axis? {
        val along = if (horizontal) bin.cols() else bin.rows()
        val across = if (horizontal) bin.rows() else bin.cols()
        val minLen = (p.axisMinLenFrac * along).toInt()
        val minRow = minLinePx(along, p)

        val thick = m.mat()
        if (p.axisWobble > 0) {
            val t = 2 * p.axisWobble + 1
            Imgproc.dilate(bin, thick, if (horizontal) rect(m, 1, t) else rect(m, t, 1))
        } else {
            bin.copyTo(thick)
        }

        for ((attempt, frac) in doubleArrayOf(p.axisKernelFrac, p.axisKernelFracFallback).withIndex()) {
            val len = max(3, (along * frac).toInt())
            val opened = m.mat()
            Imgproc.morphologyEx(thick, opened, Imgproc.MORPH_OPEN, if (horizontal) rect(m, len, 1) else rect(m, 1, len))
            val lines = m.mat()
            Core.bitwise_and(opened, bin, lines)

            val sums = m.mat()
            Core.reduce(lines, sums, if (horizontal) 1 else 0, Core.REDUCE_SUM, CvType.CV_32S)
            val px = IntArray(across)
            sums.get(0, 0, px)
            for (i in 0 until across) px[i] /= 255

            // bands: first row, last row, ink
            val bands = ArrayList<IntArray>()
            var i = 0
            while (i < across) {
                if (px[i] < minRow) { i++; continue }
                var j = i
                var ink = 0
                while (j < across && px[j] >= minRow) { ink += px[j]; j++ }
                bands += intArrayOf(i, j - 1, ink)
                i = j
            }

            for (b in bands.sortedByDescending { it[2] }) {
                if (b[2] < minLen) break
                val lo = b[0]
                val hi = b[1]
                // how much of the length this band covers
                val strip = m.own(if (horizontal) lines.submat(lo, hi + 1, 0, along) else lines.submat(0, along, lo, hi + 1))
                val seen = m.mat()
                Core.reduce(strip, seen, if (horizontal) 0 else 1, Core.REDUCE_MAX, -1)
                val present = ByteArray(along)
                seen.get(0, 0, present)
                var covered = 0
                var from = -1
                var to = -1
                for (k in 0 until along) if (present[k].toInt() != 0) { covered++; if (from < 0) from = k; to = k }
                if (covered < minLen) continue

                var weight = 0.0
                var moment = 0.0
                for (k in lo..hi) { weight += px[k]; moment += px[k].toDouble() * k }
                if (attempt == 0) {
                    Core.bitwise_or(mask, lines, mask)      // long kernel: everything it found is a line
                } else {
                    // the short kernel also catches flat stretches of the curve, so keep only the axis band
                    val part = m.own(if (horizontal) mask.submat(lo, hi + 1, 0, along) else mask.submat(0, along, lo, hi + 1))
                    Core.bitwise_or(part, strip, part)
                }
                return Axis((moment / weight).toFloat(), from, to)
            }
        }
        return null
    }

    // ---- step 6 ----

    private fun readPieces(stats: Mat, count: Int, labelPx: IntArray, w: Int, h: Int, p: ExtractParams): List<Piece> {
        val st = IntArray(count * 5)
        stats.get(0, 0, st)
        val minArea = p.minPieceAreaFrac * w * h
        val out = ArrayList<Piece>()
        for (id in 1 until count) {                         // label 0 is the background
            val area = st[id * 5 + Imgproc.CC_STAT_AREA]
            if (area < minArea) continue
            val left = st[id * 5 + Imgproc.CC_STAT_LEFT]
            val top = st[id * 5 + Imgproc.CC_STAT_TOP]
            val right = left + st[id * 5 + Imgproc.CC_STAT_WIDTH] - 1
            val bottom = top + st[id * 5 + Imgproc.CC_STAT_HEIGHT] - 1
            val leftRow = medianRow(labelPx, w, id, left, top, bottom)
            val rightRow = medianRow(labelPx, w, id, right, top, bottom)
            // slope at each end, from the median row a few columns in
            val k = min(SLOPE_SPAN, right - left)
            var leftSlope = 0f
            var rightSlope = 0f
            if (k >= 3) {
                leftSlope = ((medianRow(labelPx, w, id, left + k, top, bottom) - leftRow) / k).coerceIn(-MAX_SLOPE, MAX_SLOPE)
                rightSlope = ((rightRow - medianRow(labelPx, w, id, right - k, top, bottom)) / k).coerceIn(-MAX_SLOPE, MAX_SLOPE)
            }
            out += Piece(id, left, top, right, bottom, area, leftRow, rightRow, leftSlope, rightSlope)
        }
        return out
    }

    private fun medianRow(labelPx: IntArray, w: Int, id: Int, col: Int, top: Int, bottom: Int): Float {
        val rows = ArrayList<Int>()
        for (y in top..bottom) if (labelPx[y * w + col] == id) rows += y
        return if (rows.isEmpty()) (top + bottom) / 2f else rows[rows.size / 2].toFloat()
    }

    // ---- step 8 ----

    private fun buildFrame(photo: Mat, workScale: Float, axes: Axes, runs: List<Columns.Run>, rows: FloatArray): Frame {
        var left = runs.first().first.toFloat()
        var right = runs.last().last.toFloat()
        var top = Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        for (r in runs) for (x in r.first..r.last) { top = min(top, rows[x]); bottom = max(bottom, rows[x]) }
        // plot rectangle = axes box joined with the curve's box, so no curve point can leave [0, 1]
        axes.box?.let { left = min(left, it.left); right = max(right, it.right); top = min(top, it.top); bottom = max(bottom, it.bottom) }
        if (axes.box == null) {
            axes.x?.let { top = min(top, it.pos); bottom = max(bottom, it.pos) }
            axes.y?.let { left = min(left, it.pos); right = max(right, it.pos) }
        }
        if (right - left < MIN_PLOT_PX) { val c = (left + right) / 2f; left = c - MIN_PLOT_PX / 2f; right = c + MIN_PLOT_PX / 2f }
        if (bottom - top < MIN_PLOT_PX) { val c = (top + bottom) / 2f; top = c - MIN_PLOT_PX / 2f; bottom = c + MIN_PLOT_PX / 2f }
        val bare = Frame(photo.cols(), photo.rows(), workScale, RectPx(left, top, right, bottom), null, null, null, null)
        return bare.copy(
            xAxisYN = axes.x?.let { FrameMath.yN(bare, it.pos).coerceIn(0f, 1f) },
            yAxisXN = axes.y?.let { FrameMath.xN(bare, it.pos).coerceIn(0f, 1f) })
    }

    private fun buildCurves(frame: Frame, runs: List<Columns.Run>, rows: FloatArray, p: ExtractParams): List<PathEl> {
        val totalSpan = runs.sumOf { it.last - it.first }.toFloat()
        val out = ArrayList<PathEl>()
        for (r in runs) {
            val raw = (r.first..r.last).map { x -> Pt(FrameMath.xN(frame, x.toFloat()), FrameMath.yN(frame, rows[x])) }
            val n = max(2, (p.resampleN * (r.last - r.first) / totalSpan).roundToInt())
            val even = CurveMath.resampleByX(raw, n)
            var ys = FloatArray(n) { even[it].y }
            var window = min(odd(p.sgWindow), if (n % 2 == 1) n else n - 1)
            if (window % 2 == 0) window--
            if (window >= 5) ys = CurveMath.savitzkyGolay(ys, window)
            val pts = ArrayList<Pt>(n)
            for (i in 0 until n) {
                val x = even[i].x.coerceIn(0f, 1f)
                if (pts.isNotEmpty() && x <= pts.last().x) continue     // keep x strictly increasing
                pts += Pt(x, ys[i].coerceIn(0f, 1f))
            }
            if (pts.size >= 2) out += PathEl("c${out.size + 1}", PathRole.CURVE, pts)
        }
        return out
    }

    // ---- small helpers ----

    private const val MIN_PLOT_PX = 8f
    private const val SLOPE_SPAN = 8
    private const val MAX_SLOPE = 6f

    private fun odd(v: Int): Int = if (v % 2 == 1) v else v + 1
    private fun rect(m: Mats, w: Int, h: Int): Mat =
        m.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(w.toDouble(), h.toDouble())))
    private fun ellipse(m: Mats, size: Int): Mat =
        m.own(Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, Size(size.toDouble(), size.toDouble())))

    private class StageClock {
        private val start = System.nanoTime()
        private var last = start
        private val out = LinkedHashMap<String, Long>()
        fun mark(name: String) {
            val now = System.nanoTime()
            out[name] = (now - last) / 1_000_000
            last = now
        }
        fun done(): Map<String, Long> {
            out["total"] = (System.nanoTime() - start) / 1_000_000
            return out
        }
    }
}
