// Curve extraction on an OpenCV Mat. No Android types here, so the same code runs on a laptop.
// OpenCV 4.x Java API only (nothing from 5.x, nothing from ximgproc).
package app.sparsh.graph.vision.pipeline

import app.sparsh.graph.core.extract.AxisLine
import app.sparsh.graph.core.extract.ChainOutcome
import app.sparsh.graph.core.extract.Chaining
import app.sparsh.graph.core.extract.Columns
import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.extract.HintCheck
import app.sparsh.graph.core.extract.LineEraser
import app.sparsh.graph.core.extract.Piece
import app.sparsh.graph.core.extract.Skew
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
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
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
                // taps that cannot be two axes would give a frame of nonsense: ask again instead
                if (hint != null && params.hintMinFrac > 0.0 && !HintCheck.plausible(
                        hint.originX, hint.originY, hint.xEndX, hint.xEndY, hint.yEndX, hint.yEndY,
                        photo.cols(), photo.rows(), params.hintMinFrac)) {
                    return PipelineResult(null, PipelineFailure.NO_CURVE_WIDE_ENOUGH, 0.0, clock.done(), null,
                        "the three taps do not look like an origin, an x axis end and a y axis end")
                }
                // Steps 0 to 3
                var work = workGrey(m, photo, params)
                var white = whiteness(m, photo, work, params)
                val w = work.cols()
                val h = work.rows()
                val workScale = w.toFloat() / photo.cols()
                if (tooDark(m, work, params)) {
                    clock.mark("prep")
                    return PipelineResult(null, PipelineFailure.TOO_DARK, 0.0, clock.done(), null)
                }
                var bin = binarise(m, work, white, params)
                clock.mark("prep")

                // Step 3b
                var lean = 0.0                              // how far upright lines still lean once the photo is level
                if (hint == null) {
                    val tilt = skewAngle(m, bin, params)
                    if (tilt != null) {
                        val angle = tilt.level
                        if (abs(angle) >= params.deskewMinDeg && abs(angle) <= params.deskewMaxDeg) {
                            val turned = m.mat()
                            rotate(work, turned, angle)
                            if (white !== work) {
                                val turnedWhite = m.mat()
                                rotate(white, turnedWhite, angle)
                                white = turnedWhite
                            } else {
                                white = turned
                            }
                            work = turned
                            bin = binarise(m, work, white, params)
                            deskew = angle
                        }
                        tilt.upright?.let { lean = it - deskew }
                    }
                }
                clock.mark("deskew")

                // Steps 4 and 5: find the axes, then take every long line out of the ink
                val axes = findAxes(m, bin, hint, workScale, lean, params)
                if (hint == null && params.requireAnAxis && axes.x == null && axes.y == null) {
                    clock.mark("axes")
                    if (keepDebug) debug = PipelineDebug(work.clone(), bin.clone(), Mat.zeros(h, w, CvType.CV_8U),
                        Mat.zeros(h, w, CvType.CV_8U), Mat.zeros(h, w, CvType.CV_8U))
                    return PipelineResult(null, PipelineFailure.NO_CURVE_WIDE_ENOUGH, deskew, clock.done(), debug,
                        "no axis was found, so there is no plot to place a curve in")
                }
                if (axes.apart) {
                    clock.mark("axes")
                    if (keepDebug) debug = PipelineDebug(work.clone(), bin.clone(), Mat.zeros(h, w, CvType.CV_8U),
                        Mat.zeros(h, w, CvType.CV_8U), Mat.zeros(h, w, CvType.CV_8U))
                    return PipelineResult(null, PipelineFailure.NO_CURVE_WIDE_ENOUGH, deskew, clock.done(), debug,
                        "two long lines were found but they do not meet like axes")
                }
                val inkPx = ByteArray(w * h)
                bin.get(0, 0, inkPx)
                val linePx = ByteArray(w * h)
                axes.linesH.get(0, 0, linePx)
                LineEraser.erase(inkPx, linePx, w, h, true, axes.minLineH, params.lineSlack)
                axes.linesV.get(0, 0, linePx)
                val shifts = axes.shiftV
                if (shifts == null) {
                    LineEraser.erase(inkPx, linePx, w, h, false, axes.minLineV, params.lineSlack)
                } else {
                    // the upright lines were found in an image with its rows shifted to stand them up:
                    // erase there, then take the same pixels out of the real image
                    val stood = Skew.shiftRows(inkPx, w, h, shifts, 1)
                    val before = stood.copyOf()
                    LineEraser.erase(stood, linePx, w, h, false, axes.minLineV, params.lineSlack)
                    for (i in stood.indices) before[i] = if (before[i].toInt() != 0 && stood[i].toInt() == 0) 1 else 0
                    val gone = Skew.shiftRows(before, w, h, shifts, -1)
                    for (i in gone.indices) if (gone[i].toInt() != 0) inkPx[i] = 0
                }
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
                val outcome = Chaining.pick(pieces, w, h, axes.candidateBox, params, refWidth, axes.x?.let { AxisLine(it.pos, it.from, it.to) })
                clock.mark("chain")

                val chain = when (outcome) {
                    is ChainOutcome.Curve -> outcome
                    else -> {
                        if (keepDebug) debug = PipelineDebug(work.clone(), bin.clone(), removed.clone(), ink.clone(),
                            Mat.zeros(h, w, CvType.CV_8U))
                        val why = if (outcome is ChainOutcome.TwoSimilarCurves) PipelineFailure.TWO_SIMILAR_CURVES
                                  else PipelineFailure.NO_CURVE_WIDE_ENOUGH
                        val note = if (outcome is ChainOutcome.BrokenCurve) "a curve was found but more of it lies beside it, unjoined" else null
                        return PipelineResult(null, why, deskew, clock.done(), debug, note)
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
                if (params.doubleShareMax > 0.0 &&
                    Columns.doubleShare(crop, cw, ch, (params.doubleGapFrac * h).toInt()) > params.doubleShareMax) {
                    // lines that cross are one blob of ink, so the chain step cannot tell them apart
                    clock.mark("thin")
                    return PipelineResult(null, PipelineFailure.TWO_SIMILAR_CURVES, deskew, clock.done(), debug,
                        "the ink holds two lines over a good part of its width")
                }
                val medians = if (params.tallRunFrac <= 0.0) Thinning.columnMedians(crop, cw, ch) else
                    Columns.traceRows(crop, cw, ch, axes.x?.let { it.pos - y0 + 1 }, (params.tallRunFrac * h).toInt(), (params.tallRunFrac * h).toInt())
                clock.mark("thin")

                // Step 8
                val rows = FloatArray(w) { -1f }
                for (cx in 1 until cw - 1) if (medians[cx] >= 0) rows[cx - 1 + x0] = (medians[cx] - 1 + y0).toFloat()
                axes.x?.let { Columns.fillAlongAxis(rows, it.pos, (params.axisJoinTolFrac * h).toFloat(), (params.axisJoinGapFrac * w).toInt()) }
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

    private fun eightBit(m: Mats, photo: Mat): Mat {
        require(!photo.empty()) { "empty photo" }
        if (photo.depth() == CvType.CV_8U) return photo
        val src = m.mat()
        photo.convertTo(src, CvType.CV_8U)
        return src
    }

    /** The darkest of the three colour channels. */
    private fun minChannel(m: Mats, src: Mat): Mat {
        val planes = ArrayList<Mat>()
        Core.split(src, planes)
        planes.forEach { m.own(it) }
        val out = m.mat()
        Core.min(planes[0], planes[1], out)
        Core.min(out, planes[2], out)
        return out
    }

    private fun shrink(m: Mats, full: Mat, p: ExtractParams): Mat {
        val longSide = max(full.cols(), full.rows())
        if (longSide <= p.workLongSide) return full
        val s = p.workLongSide.toDouble() / longSide
        val work = m.mat()
        val size = Size(max(1.0, Math.rint(full.cols() * s)), max(1.0, Math.rint(full.rows() * s)))
        Imgproc.resize(full, work, size, 0.0, 0.0, Imgproc.INTER_AREA)
        return work
    }

    private fun workGrey(m: Mats, photo: Mat, p: ExtractParams): Mat {
        val src = eightBit(m, photo)
        val channels = src.channels()
        val grey = when {
            channels == 1 -> m.mat().also { src.copyTo(it) }
            channels != 3 && channels != 4 -> throw IllegalArgumentException("photo has $channels channels")
            // darkest of the three colour channels: a blue or red pen reads as dark as a black one
            p.useMinRgb -> minChannel(m, src)
            else -> m.mat().also { Imgproc.cvtColor(src, it, if (channels == 3) Imgproc.COLOR_BGR2GRAY else Imgproc.COLOR_RGBA2GRAY) }
        }
        return shrink(m, grey, p)
    }

    /**
     * How white each working pixel is: the darkest colour channel. Paper stays light in it even in shadow,
     * while wood, cloth and skin, which have a colour, come out darker than in grey. Used to find the sheet.
     * A grey photo has nothing more to offer than work itself.
     */
    private fun whiteness(m: Mats, photo: Mat, work: Mat, p: ExtractParams): Mat {
        if (photo.channels() == 1 || p.useMinRgb) return work
        return shrink(m, minChannel(m, eightBit(m, photo)), p)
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
    private fun binarise(m: Mats, grey: Mat, white: Mat, p: ExtractParams): Mat {
        var norm = grey
        if (Columns.percentile(centreHistogram(m, grey), 0.5) < p.polarityMedianBelow &&
            (!p.polarityByDetail || lightOnDark(m, grey, p))) {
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
        var bin = raw
        if (p.openSize >= 2) {
            bin = m.mat()
            Imgproc.morphologyEx(raw, bin, Imgproc.MORPH_OPEN, rect(m, p.openSize, p.openSize))
        }
        if (norm === grey) {
            // pen on paper: when the sheet lies on a table, nothing outside it is part of the drawing
            sheetMask(m, white, bin, p)?.let { Core.bitwise_and(bin, it, bin) }
        }
        return bin
    }

    /**
     * A sheet of paper lying on something darker shows as one big bright region that is surrounded, inside the
     * photo, by darker material. Returns a mask of the sheet, a little in from its edge so the edge and its
     * shadow are left out, or null when the paper fills the photo or nothing sheet-like is found.
     * Light falling off across a page or a shadow over half of it also gives a bright region, but that one
     * has a soft edge or runs along the outline of the photo, and so does not count.
     */
    private fun sheetMask(m: Mats, white: Mat, bin: Mat, p: ExtractParams): Mat? {
        if (p.sheetMinFrac <= 0.0) return null
        val w = white.cols()
        val h = white.rows()
        val sw = max(8, w / SHEET_SHRINK)
        val sh = max(8, h / SHEET_SHRINK)
        val small = m.mat()
        Imgproc.resize(white, small, Size(sw.toDouble(), sh.toDouble()), 0.0, 0.0, Imgproc.INTER_AREA)
        val smooth = m.mat()                                 // pen strokes closed over, so the sheet is one solid region
        Imgproc.morphologyEx(small, smooth, Imgproc.MORPH_CLOSE, ellipse(m, odd(max(3, p.bgKernel / SHEET_SHRINK))))
        Imgproc.GaussianBlur(smooth, smooth, Size(5.0, 5.0), 0.0)
        val px = ByteArray(sw * sh)
        smooth.get(0, 0, px)
        val hist = IntArray(256)
        for (v in px) hist[v.toInt() and 0xFF]++
        // Two cuts: bright against the rest, and within the rest once more. With a shadow across the sheet the
        // second cut separates shadowed paper from table, so "above the second cut" is the whole sheet.
        val high = Columns.otsu(hist)
        val low = Columns.otsu(hist, 0, high)
        for (cut in intArrayOf(low, high)) {
            val above = m.mat()
            Imgproc.threshold(smooth, above, cut.toDouble(), 255.0, Imgproc.THRESH_BINARY)
            // bright patches of the table that hang on to the sheet (the light squares of a checked cloth) come off
            val bright = m.mat()
            val k = odd(max(3, sw / SHEET_OPEN))
            Imgproc.morphologyEx(above, bright, Imgproc.MORPH_OPEN, rect(m, k, k))
            val mask = sheetFrom(m, smooth, bright, w, h, p) ?: continue
            if (cutsInk(m, bin, mask, p)) continue
            return mask
        }
        return null
    }

    /** The largest bright region, if it looks like a sheet: its outline filled, at working size, shrunk by the margin. */
    private fun sheetFrom(m: Mats, smooth: Mat, bright: Mat, w: Int, h: Int, p: ExtractParams): Mat? {
        val sw = smooth.cols()
        val sh = smooth.rows()
        val labels = m.mat()
        val stats = m.mat()
        val centroids = m.mat()
        val count = Imgproc.connectedComponentsWithStats(bright, labels, stats, centroids, 8, CvType.CV_32S)
        val st = IntArray(count * 5)
        stats.get(0, 0, st)
        var best = -1
        for (id in 1 until count) if (best < 0 || st[id * 5 + Imgproc.CC_STAT_AREA] > st[best * 5 + Imgproc.CC_STAT_AREA]) best = id
        if (best < 0) return null
        val area = st[best * 5 + Imgproc.CC_STAT_AREA].toDouble()
        if (area < p.sheetMinFrac * sw * sh || area > p.sheetMaxFrac * sw * sh) return null

        val lab = IntArray(sw * sh)
        labels.get(0, 0, lab)
        var onBorder = 0
        for (x in 0 until sw) { if (lab[x] == best) onBorder++; if (lab[(sh - 1) * sw + x] == best) onBorder++ }
        for (y in 0 until sh) { if (lab[y * sw] == best) onBorder++; if (lab[y * sw + sw - 1] == best) onBorder++ }
        if (onBorder > p.sheetMaxBorderFrac * 2 * (sw + sh)) return null

        val region = m.mat()
        Core.compare(labels, Scalar(best.toDouble()), region, Core.CMP_EQ)
        // a sheet edge is a sharp step: compare a thin ring just inside the region with one just outside it.
        // Where the light merely falls off, or under a soft shadow, the two rings are nearly alike.
        val near = rect(m, 5, 5)
        val far = rect(m, 11, 11)
        val a = m.mat()
        val b = m.mat()
        val insideRing = m.mat()
        Imgproc.erode(region, a, near)
        Imgproc.erode(region, b, far)
        Core.subtract(a, b, insideRing)
        val outsideRing = m.mat()
        Imgproc.dilate(region, a, far)
        Imgproc.dilate(region, b, near)
        Core.subtract(a, b, outsideRing)
        if (Core.countNonZero(insideRing) == 0 || Core.countNonZero(outsideRing) == 0) return null
        if (Core.mean(smooth, insideRing).`val`[0] < p.sheetMinContrast * Core.mean(smooth, outsideRing).`val`[0]) return null

        val contours = ArrayList<MatOfPoint>()
        val hierarchy = m.mat()
        val scratch = m.mat()
        region.copyTo(scratch)
        Imgproc.findContours(scratch, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        contours.forEach { m.own(it) }
        val outline = contours.maxByOrNull { Imgproc.contourArea(it) } ?: return null
        val hullIdx = m.own(MatOfInt())
        Imgproc.convexHull(outline, hullIdx)
        val pts = outline.toArray()
        val scale = w.toDouble() / sw
        val hull = hullIdx.toArray().map { Point(pts[it].x * scale, pts[it].y * scale) }
        val hullSmall = m.own(MatOfPoint(*hullIdx.toArray().map { pts[it] }.toTypedArray()))
        if (area < p.sheetMinSolidity * Imgproc.contourArea(hullSmall)) return null

        val mask = m.own(Mat.zeros(h, w, CvType.CV_8U))
        val poly = m.own(MatOfPoint(*hull.toTypedArray()))
        Imgproc.fillConvexPoly(mask, poly, Scalar(255.0))
        val margin = odd(max(3, (2 * p.sheetMarginFrac * w).toInt()))
        val inner = m.mat()
        // the photo's own outline is not a sheet edge, so the mask is not shrunk away from it
        Imgproc.erode(mask, inner, rect(m, margin, margin), Point(-1.0, -1.0), 1, Core.BORDER_CONSTANT, Scalar(255.0))
        return inner
    }

    /**
     * True when a pen stroke runs from well inside the mask to well outside it. The drawing never crosses the
     * edge of its sheet, so such a mask follows something else, most often the edge of a shadow on the page.
     */
    private fun cutsInk(m: Mats, bin: Mat, inner: Mat, p: ExtractParams): Boolean {
        val w = bin.cols()
        val h = bin.rows()
        val margin = odd(max(3, (4 * p.sheetMarginFrac * w).toInt()))
        val grown = m.mat()
        Imgproc.dilate(inner, grown, rect(m, margin, margin))         // back out to the sheet edge and the same again beyond
        val labels = m.mat()
        val count = Imgproc.connectedComponents(bin, labels, 8, CvType.CV_32S)
        val lab = IntArray(w * h)
        labels.get(0, 0, lab)
        val inPx = ByteArray(w * h)
        inner.get(0, 0, inPx)
        val grownPx = ByteArray(w * h)
        grown.get(0, 0, grownPx)
        val inside = IntArray(count)
        val outside = IntArray(count)
        for (i in lab.indices) {
            val id = lab[i]
            if (id == 0) continue
            if (inPx[i].toInt() != 0) inside[id]++ else if (grownPx[i].toInt() == 0) outside[id]++
        }
        val enough = max(8, (p.sheetMarginFrac * w).toInt())
        for (id in 1 until count) if (inside[id] >= enough && outside[id] >= enough) return true
        return false
    }

    /**
     * A dark photo is either chalk on a board or pen on paper in a dim room. The thin detail tells them apart:
     * chalk strokes are brighter than what surrounds them, pen strokes darker. Noise adds the same to both sums.
     */
    private fun lightOnDark(m: Mats, grey: Mat, p: ExtractParams): Boolean {
        val k = ellipse(m, p.bgKernel)
        val closed = m.mat()
        Imgproc.morphologyEx(grey, closed, Imgproc.MORPH_CLOSE, k)
        val opened = m.mat()
        Imgproc.morphologyEx(grey, opened, Imgproc.MORPH_OPEN, k)
        val dark = m.mat()
        Core.subtract(closed, grey, dark)
        val bright = m.mat()
        Core.subtract(grey, opened, bright)
        return Core.sumElems(bright).`val`[0] > Core.sumElems(dark).`val`[0]
    }

    // ---- step 3b ----

    /** Tilt of the long near-horizontal lines, as the angle rotate() needs to level them. Null: no long lines. */
    private fun skewAngle(m: Mats, bin: Mat, p: ExtractParams): Skew.Tilt? {
        val lines = m.mat()
        Imgproc.HoughLinesP(bin, lines, 1.0, Math.toRadians(p.houghThetaDeg), p.houghThreshold,
            bin.cols() * p.houghMinLenFrac, p.houghMaxGap)
        val n = lines.rows()
        if (n == 0) return null
        val seg = IntArray(n * 4)
        lines.get(0, 0, seg)
        // rows grow downwards, so a line that drops to the right has a positive angle here and
        // needs a counter-clockwise turn, which is also positive for getRotationMatrix2D
        if (p.skewMinShare <= 0.0) {
            // the first rule: one length-weighted median over everything within deskewNearDeg of level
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
            return Columns.weightedMedian(angles.toDoubleArray(), weights.toDoubleArray())?.let { Skew.Tilt(it, null) }
        }
        return Skew.pageTilt(seg, p.deskewNearDeg, p.skewClusterGapDeg, p.skewMinShare, p.axesMeetFrac * bin.cols())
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
        val candidateBox: RectPx?,     // where a curve piece may be centred
        val apart: Boolean,            // both axes were found but they neither cross nor touch
        val shiftV: IntArray?)         // row shifts under which linesV was found (Skew.rowShifts), null = none

    private fun findAxes(m: Mats, bin: Mat, hint: PipelineHint?, workScale: Float, lean: Double, p: ExtractParams): Axes {
        val w = bin.cols()
        val h = bin.rows()
        val linesH = m.own(Mat.zeros(h, w, CvType.CV_8U))
        val linesV = m.own(Mat.zeros(h, w, CvType.CV_8U))
        val binPx = ByteArray(w * h)
        bin.get(0, 0, binPx)
        val setH = findLines(m, bin, binPx, true, p)
        // In a photo taken at an angle the y axis leans even when the x axis is level. Shifting each row
        // sideways stands it up, and the long-line search, which only knows rows and columns, finds it again.
        val shifts = if (hint == null && abs(lean) >= p.shearMinDeg && abs(lean) <= p.shearMaxDeg) Skew.rowShifts(h, lean) else null
        val setV = if (shifts == null) {
            findLines(m, bin, binPx, false, p)
        } else {
            val stoodPx = Skew.shiftRows(binPx, w, h, shifts, 1)
            val stood = m.own(Mat(h, w, CvType.CV_8U))
            stood.put(0, 0, stoodPx)
            findLines(m, stood, stoodPx, false, p)
        }
        // column of an upright band in the real image at a given row
        fun colAt(y: Band, row: Float): Float =
            if (shifts == null) y.centre else y.centre - shifts[row.roundToInt().coerceIn(0, h - 1)]
        val minH = minLinePx(w, p)
        val minV = minLinePx(h, p)

        // The axis in each direction is the band with the most ink, which prefers a thick drawn axis to a thin
        // printed ruling even when the ruling is longer. With both directions there is one more test: the two
        // axes cross or at least touch. A title underline or a levelled stroke of the curve does not reach the y axis.
        var bandX = setH?.candidates?.firstOrNull()
        var bandY = setV?.candidates?.firstOrNull()
        var apart = false
        if (hint == null && bandX != null && bandY != null && p.axesMeetFrac > 0.0) {
            val tol = (p.axesMeetFrac * w).toFloat()
            fun meet(x: Band, y: Band): Boolean {
                val col = colAt(y, x.centre)
                return col >= x.from - tol && col <= x.to + tol && x.centre >= y.from - tol && x.centre <= y.to + tol
            }
            var best: Pair<Band, Band>? = null
            for (x in setH!!.candidates.take(AXIS_TRIES)) for (y in setV!!.candidates.take(AXIS_TRIES)) {
                if (meet(x, y) && (best == null || x.ink + y.ink > best.first.ink + best.second.ink)) best = Pair(x, y)
            }
            if (best != null) { bandX = best.first; bandY = best.second } else apart = true
        }
        if (hint != null) {
            // The teacher has pointed the axes out, so a line counts as one only where it was tapped. Anything
            // else that is long and level may be a flat stretch of the curve.
            bandX = setH?.let { onTapped(it.bands, hint.originY * workScale, hint.xEndY * workScale, hint.originX * workScale, hint.xEndX * workScale, h, p) }
            bandY = setV?.let { onTapped(it.bands, hint.originX * workScale, hint.yEndX * workScale, hint.yEndY * workScale, hint.originY * workScale, w, p) }
        }
        setH?.addTo(m, linesH, bandX, true, p, if (hint == null) 0f else abs(hint.xEndX - hint.originX) * workScale)
        setV?.addTo(m, linesV, bandY, false, p, if (hint == null) 0f else abs(hint.yEndY - hint.originY) * workScale)
        val foundX = bandX?.let { Axis(it.centre, it.from, it.to) }
        // a leaning y axis is reported where it meets the x axis: that is the origin
        val foundY = bandY?.let { Axis(colAt(it, foundX?.pos ?: ((h - 1) / 2f)).coerceIn(0f, (w - 1).toFloat()), it.from, it.to) }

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
            return Axes(linesH, linesV, minH, minV, null, foundX, foundY, box, cand, apart, shifts)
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
        // The taps mark the right half of the x axis only. When the line in the photo runs on to the left of the
        // origin, as with axes that cross in the middle, the curve may be there too.
        val onLeft = bandX?.from?.toFloat()?.takeIf { min(ox, xx) - it > HINT_LEFT_FRAC * abs(xx - ox) }
        val xFrom = min(min(ox, xx), onLeft ?: Float.MAX_VALUE)
        val xAxis = Axis(xRow, xFrom.roundToInt().coerceIn(0, w - 1), max(ox, xx).roundToInt().coerceIn(0, w - 1))
        val yAxis = Axis(yCol, min(oy, yy).roundToInt().coerceIn(0, h - 1), max(oy, yy).roundToInt().coerceIn(0, h - 1))
        val left = min(xFrom, yx).coerceIn(0f, (w - 1).toFloat())
        val right = max(ox, max(xx, yx)).coerceIn(0f, (w - 1).toFloat())
        val top = min(oy, min(xy, yy)).coerceIn(0f, (h - 1).toFloat())
        val bottom = max(oy, max(xy, yy)).coerceIn(0f, (h - 1).toFloat())
        val box = RectPx(left, top, right, bottom)
        // three taps show one quadrant; mirror it below the x axis so a curve that dips under it stays a candidate
        val mirrored = RectPx(left, top, right, min((h - 1).toFloat(), max(bottom, xRow + (xRow - top))))
        return Axes(linesH, linesV, minH, minV, tapped, xAxis, yAxis, box, mirrored, false, null)
    }

    /**
     * The band that is the tapped axis: close to the line between the two taps and covering a good part of it.
     * c0 and c1 are the taps' positions across the line, from and to along it, size the image size across it.
     */
    private fun onTapped(bands: List<Band>, c0: Float, c1: Float, from: Float, to: Float, size: Int, p: ExtractParams): Band? {
        val tol = p.hintAxisTolFrac * size + abs(c1 - c0) / 2f
        val lo = min(from, to)
        val hi = max(from, to)
        return bands.filter { abs(it.centre - (c0 + c1) / 2f) <= tol && min(it.to.toFloat(), hi) - max(it.from.toFloat(), lo) >= 0.3f * (hi - lo) }
            .maxByOrNull { it.ink }
    }

    /** A row (or column) is part of a line when it holds at least this many line pixels. */
    private fun minLinePx(along: Int, p: ExtractParams): Int = max(8, (along * p.axisKernelFracFallback / 2).toInt())

    /**
     * One group of neighbouring rows (or columns) that hold a long straight line. lo and hi are its first and
     * last row, ink its line pixels, covered how many positions along the line it fills between from and to,
     * centre its ink-weighted row and thickness the median thickness of the stroke itself.
     */
    private class Band(
        val lo: Int, val hi: Int, val ink: Int, val covered: Int, val from: Int, val to: Int,
        val centre: Float, val thickness: Int)

    /** The long lines of one direction. candidates are the bands long enough to be an axis, most ink first. */
    private class LineSet(val lines: Mat, val bands: List<Band>, val candidates: List<Band>, val longKernel: Boolean) {
        /**
         * Puts the axis band into mask, and with it every other band that is a ruling, a grid line or a sheet edge.
         * Without an axis band (tapped axes that no line was found for) only lines about as long as the tapped
         * axis are rulings. tappedLen is that length, 0 when nothing was tapped.
         */
        fun addTo(m: Mats, mask: Mat, axis: Band?, horizontal: Boolean, p: ExtractParams, tappedLen: Float) {
            if (axis == null && tappedLen <= 0f) return
            val along = if (horizontal) mask.cols() else mask.rows()
            for (b in bands) {
                val take = when {
                    b === axis -> true
                    // the short kernel also catches flat stretches of the curve, so only the axis band counts
                    !longKernel -> false
                    p.lineKeepFrac <= 0.0 -> true
                    axis == null -> b.covered >= RULING_OF_TAPPED * tappedLen
                    // Long kernel: a ruling runs about as far as the axis does or is clearly thinner than it.
                    // A shorter level run as thick as a pen stroke is more likely a flat stretch of the curve
                    // (a plateau, a step); erasing it would leave half a curve that still looks complete.
                    else -> b.covered >= p.lineKeepFrac * axis.covered || b.thickness < p.lineThinFrac * axis.thickness
                }
                if (!take) continue
                val strip = m.own(if (horizontal) lines.submat(b.lo, b.hi + 1, 0, along) else lines.submat(0, along, b.lo, b.hi + 1))
                val part = m.own(if (horizontal) mask.submat(b.lo, b.hi + 1, 0, along) else mask.submat(0, along, b.lo, b.hi + 1))
                Core.bitwise_or(part, strip, part)
            }
        }
    }

    /**
     * Finds the long straight lines in one direction. The ink is first thickened across the line so a slightly
     * wavy hand-drawn axis still counts as straight. Lines are grouped into bands of neighbouring rows.
     * The long kernel is tried first; the short one only when the long one finds nothing that could be an axis.
     * Null: no axis candidate with either kernel.
     */
    private fun findLines(m: Mats, bin: Mat, binPx: ByteArray, horizontal: Boolean, p: ExtractParams): LineSet? {
        val w = bin.cols()
        val h = bin.rows()
        val along = if (horizontal) w else h
        val across = if (horizontal) h else w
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
            val linePx = ByteArray(w * h)
            lines.get(0, 0, linePx)

            val bands = ArrayList<Band>()
            var i = 0
            while (i < across) {
                if (px[i] < minRow) { i++; continue }
                var j = i
                var ink = 0
                var moment = 0.0
                while (j < across && px[j] >= minRow) { ink += px[j]; moment += px[j].toDouble() * j; j++ }
                val lo = i
                val hi = j - 1
                i = j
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
                bands += Band(lo, hi, ink, covered, from, to, (moment / ink).toFloat(),
                    LineEraser.thickness(binPx, linePx, w, h, horizontal, lo, hi))
            }
            val candidates = bands.filter { it.ink >= minLen && it.covered >= minLen }.sortedByDescending { it.ink }
            if (candidates.isNotEmpty()) return LineSet(lines, bands, candidates, attempt == 0)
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
            out += Piece(id, left, top, right, bottom, area, leftRow, rightRow, leftSlope, rightSlope, splitShare(labelPx, w, id, left, top, right, bottom),
                Columns.swings(strokeHeights(labelPx, w, id, left, top, right, bottom)))
        }
        return out
    }

    /** Share of the piece's columns that hold two or more separate strokes. */
    private fun splitShare(labelPx: IntArray, w: Int, id: Int, left: Int, top: Int, right: Int, bottom: Int): Float {
        var split = 0
        for (x in left..right) {
            var strokes = 0
            var inside = false
            for (y in top..bottom) {
                val on = labelPx[y * w + x] == id
                if (on && !inside) strokes++
                inside = on
            }
            if (strokes > 1) split++
        }
        return split.toFloat() / (right - left + 1)
    }

    /** Height of the piece in each of its columns, from its first inked row to its last. */
    private fun strokeHeights(labelPx: IntArray, w: Int, id: Int, left: Int, top: Int, right: Int, bottom: Int) = IntArray(right - left + 1) { i ->
        var y0 = top
        var y1 = bottom
        while (y0 < bottom && labelPx[y0 * w + left + i] != id) y0++
        while (y1 > y0 && labelPx[y1 * w + left + i] != id) y1--
        y1 - y0 + 1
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
    private const val HINT_LEFT_FRAC = 0.1f          // an axis line this much longer to the left than tapped belongs to a graph with its origin inside
    private const val RULING_OF_TAPPED = 0.95f
    private const val AXIS_TRIES = 6                        // how many of the strongest bands per direction may pair up as axes
    private const val SLOPE_SPAN = 8
    private const val SHEET_SHRINK = 4                      // the sheet is looked for on a quarter-size image
    private const val SHEET_OPEN = 12                       // bright patches narrower than a twelfth of the width are not the sheet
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
