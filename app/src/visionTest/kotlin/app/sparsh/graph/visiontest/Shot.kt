package app.sparsh.graph.visiontest

import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import sparsh.curve.Pt

/**
 * Turns a drawn page into a pretend phone photo, one step at a time, and remembers where every page
 * point ended up so the ground truth can follow. Every random choice comes from the seed.
 * Call order: onTable, thumb, rotate, perspective (geometry), then expose (light, blur, noise),
 * then resize and jpeg. Still a drawing, not a photograph.
 */
class Shot(page: Mat, private val seed: Long) {
    var img: Mat = page
        private set
    private var hom = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)
    private val rnd = Random(seed * 2654435761L + 11)

    /** Where the page point (x, y) is in the photo now. */
    fun map(x: Double, y: Double): Pt {
        val d = hom[6] * x + hom[7] * y + hom[8]
        return Pt(((hom[0] * x + hom[1] * y + hom[2]) / d).toFloat(), ((hom[3] * x + hom[4] * y + hom[5]) / d).toFloat())
    }

    private fun mul(a: DoubleArray, b: DoubleArray): DoubleArray {
        val o = DoubleArray(9)
        for (r in 0..2) for (c in 0..2) {
            var s = 0.0
            for (k in 0..2) s += a[r * 3 + k] * b[k * 3 + c]
            o[r * 3 + c] = s
        }
        return o
    }

    private fun then(m: DoubleArray) { hom = mul(m, hom) }
    private fun affine(a: DoubleArray) = doubleArrayOf(a[0], a[1], a[2], a[3], a[4], a[5], 0.0, 0.0, 1.0)
    private fun swap(next: Mat) { img.release(); img = next }

    // ---- geometry ----

    /** The sheet, a little smaller and slightly turned, lying on a table: all four edges and its shadow are in frame. */
    fun onTable(patterned: Boolean) {
        val w = img.cols()
        val h = img.rows()
        val table = if (patterned) gingham(w, h) else wood(w, h)
        val scale = 0.74 + 0.08 * rnd.nextDouble()
        val deg = (1.0 + 3.0 * rnd.nextDouble()) * (if (rnd.nextBoolean()) 1.0 else -1.0)
        val rot = Imgproc.getRotationMatrix2D(Point((w - 1) / 2.0, (h - 1) / 2.0), deg, scale)
        val a = DoubleArray(6)
        rot.get(0, 0, a)
        a[2] += (rnd.nextDouble() - 0.5) * 0.06 * w
        a[5] += (rnd.nextDouble() - 0.5) * 0.06 * h
        rot.put(0, 0, *a)
        then(affine(a))
        val size = Size(w.toDouble(), h.toDouble())
        val sheet = Mat()
        Imgproc.warpAffine(img, sheet, rot, size, Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE)
        val white = Mat(h, w, CvType.CV_8U, Scalar(255.0))
        val mask = Mat()
        Imgproc.warpAffine(white, mask, rot, size, Imgproc.INTER_NEAREST)
        // the sheet's shadow falls down and to the right
        a[2] += 7.0
        a[5] += 9.0
        rot.put(0, 0, *a)
        val shadow = Mat()
        Imgproc.warpAffine(white, shadow, rot, size, Imgproc.INTER_NEAREST)
        Imgproc.GaussianBlur(shadow, shadow, Size(15.0, 15.0), 0.0)
        val shadow3 = Mat()
        Imgproc.cvtColor(shadow, shadow3, Imgproc.COLOR_GRAY2BGR)
        Core.addWeighted(table, 1.0, shadow3, -0.3, 0.0, table)
        sheet.copyTo(table, mask)
        listOf(rot, sheet, white, mask, shadow, shadow3).forEach { it.release() }
        swap(table)
    }

    private fun wood(w: Int, h: Int): Mat {
        val table = Mat(h, w, CvType.CV_8UC3, Scalar(52.0, 74.0, 108.0))
        val small = Mat(h / 3, 6, CvType.CV_8U)
        val px = ByteArray((h / 3) * 6)
        rnd.nextBytes(px)
        small.put(0, 0, px)
        val streak = Mat()
        Imgproc.resize(small, streak, Size(w.toDouble(), h.toDouble()), 0.0, 0.0, Imgproc.INTER_CUBIC)
        val streak3 = Mat()
        Imgproc.cvtColor(streak, streak3, Imgproc.COLOR_GRAY2BGR)
        Core.addWeighted(table, 1.0, streak3, 0.22, -28.0, table)
        // a few darker grain lines running the length of the table
        for (i in 0 until 22) {
            val y0 = rnd.nextDouble() * h
            val amp = 2.0 + 5.0 * rnd.nextDouble()
            val len = 300.0 + 500.0 * rnd.nextDouble()
            val pts = ArrayList<Point>()
            var x = 0.0
            while (x <= w) { pts += Point(x, y0 + amp * sin(x / len * 6.28)); x += 16.0 }
            val mp = MatOfPoint()
            mp.fromList(pts)
            Imgproc.polylines(table, listOf(mp), false, Scalar(30.0, 45.0, 70.0), 1 + rnd.nextInt(2), Imgproc.LINE_AA)
            mp.release()
        }
        listOf(small, streak, streak3).forEach { it.release() }
        return table
    }

    /** A checked table cloth: three brightness levels in 70 px squares. */
    private fun gingham(w: Int, h: Int): Mat {
        val table = Mat(h, w, CvType.CV_8UC3, Scalar(225.0, 228.0, 235.0))
        val cell = 70
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val n = (x / cell) % 2 + (y / cell) % 2
                if (n > 0) {
                    val colour = if (n == 1) Scalar(150.0, 150.0, 220.0) else Scalar(95.0, 95.0, 200.0)
                    Imgproc.rectangle(table, Point(x.toDouble(), y.toDouble()), Point(x + cell - 1.0, y + cell - 1.0), colour, -1)
                }
                x += cell
            }
            y += cell
        }
        return table
    }

    /** A thumb, or the corner of a dark object such as a phone, covering one corner of the photo. */
    fun thumb() {
        val w = img.cols()
        val h = img.rows()
        val corner = rnd.nextInt(3)                         // bottom right, top right, bottom left
        val dark = rnd.nextBoolean()
        val cx = if (corner == 2) 0.03 * w else 0.97 * w
        val cy = if (corner == 1) 0.03 * h else 0.97 * h
        val dirX = w / 2.0 - cx
        val dirY = h / 2.0 - cy
        val angle = Math.toDegrees(Math.atan2(dirY, dirX)) + (rnd.nextDouble() - 0.5) * 30.0
        val long = 0.20 * h
        val short = 0.075 * w
        if (dark) {
            val a = Math.toRadians(angle)
            val ux = cos(a)
            val uy = sin(a)
            val box = MatOfPoint(
                Point(cx + long * ux - short * uy, cy + long * uy + short * ux),
                Point(cx + long * ux + short * uy, cy + long * uy - short * ux),
                Point(cx - long * ux + short * uy, cy - long * uy - short * ux),
                Point(cx - long * ux - short * uy, cy - long * uy + short * ux))
            Imgproc.fillConvexPoly(img, box, Scalar(38.0, 38.0, 42.0), Imgproc.LINE_AA)
            box.release()
        } else {
            val centre = Point(cx, cy)
            Imgproc.ellipse(img, centre, Size(long, short), angle, 0.0, 360.0, Scalar(125.0, 150.0, 205.0), -1, Imgproc.LINE_AA)
            Imgproc.ellipse(img, centre, Size(long, short), angle, 0.0, 360.0, Scalar(70.0, 92.0, 140.0), 4, Imgproc.LINE_AA)
            val a = Math.toRadians(angle)
            val nail = Point(cx + 0.55 * long * cos(a), cy + 0.55 * long * sin(a))
            Imgproc.ellipse(img, nail, Size(0.3 * long, 0.6 * short), angle, 0.0, 360.0, Scalar(200.0, 206.0, 235.0), -1, Imgproc.LINE_AA)
            Imgproc.ellipse(img, nail, Size(0.3 * long, 0.6 * short), angle, 0.0, 360.0, Scalar(120.0, 130.0, 170.0), 3, Imgproc.LINE_AA)
        }
    }

    /** Turn about the centre, positive = counter-clockwise on screen. What is outside the photo is more of the same. */
    fun rotate(deg: Double) {
        val w = img.cols()
        val h = img.rows()
        val rot = Imgproc.getRotationMatrix2D(Point((w - 1) / 2.0, (h - 1) / 2.0), deg, 1.0)
        val a = DoubleArray(6)
        rot.get(0, 0, a)
        then(affine(a))
        val out = Mat()
        Imgproc.warpAffine(img, out, rot, img.size(), Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE)
        rot.release()
        swap(out)
    }

    /**
     * Keystone: the phone is tilted by deg away from straight above the page. The tilt axis is within
     * 25 degrees of the photo's x direction and three times out of four the bottom of the page is nearer.
     * The lens is a phone main camera with the page filling the frame (distance 0.8 of the width).
     */
    fun perspective(deg: Double) {
        val w = img.cols()
        val h = img.rows()
        val th = Math.toRadians(deg) * (if (rnd.nextInt(4) == 0) 1.0 else -1.0)
        val phi = Math.toRadians((rnd.nextDouble() - 0.5) * 50.0)
        val kx = cos(phi)
        val ky = sin(phi)
        val c = cos(th)
        val s = sin(th)
        val d = 0.8 * w
        val p = doubleArrayOf(
            d * (c + (1 - c) * kx * kx), d * (1 - c) * kx * ky, 0.0,
            d * (1 - c) * kx * ky, d * (c + (1 - c) * ky * ky), 0.0,
            -ky * s, kx * s, d)
        val shrink = (d - abs(s) * h / 2.0) / d             // keeps the near edge inside the photo
        val cx = (w - 1) / 2.0
        val cy = (h - 1) / 2.0
        val toCentre = doubleArrayOf(1.0, 0.0, -cx, 0.0, 1.0, -cy, 0.0, 0.0, 1.0)
        val back = doubleArrayOf(shrink, 0.0, cx, 0.0, shrink, cy, 0.0, 0.0, 1.0)
        val m = mul(back, mul(p, toCentre))
        then(m)
        val hm = Mat(3, 3, CvType.CV_64F)
        hm.put(0, 0, *m)
        val out = Mat()
        Imgproc.warpPerspective(img, out, hm, img.size(), Imgproc.INTER_LINEAR, Core.BORDER_REPLICATE)
        hm.release()
        swap(out)
    }

    // ---- light, lens, sensor ----

    /**
     * glare: 0 none, 1 a round spot, 2 the long reflection of a lamp on a glossy board; glareAt is its centre.
     * dim scales all light (0.5 = a dim room). noiseSigma 4 is a good phone in daylight.
     */
    fun expose(
        uneven: Boolean = false, shadowEdge: Boolean = false, glare: Int = 0, glareAt: Pt? = null,
        defocus: Boolean = false, motion: Boolean = false, noiseSigma: Double = 4.0, dim: Double = 1.0) {
        val w = img.cols()
        val h = img.rows()
        val size = Size(w.toDouble(), h.toDouble())
        // lighting: a coarse gain map blown up smoothly, brighter towards one corner
        val base = if (uneven) 0.36 else 0.62
        val range = if (uneven) 0.60 else 0.30
        val flipX = rnd.nextBoolean()
        val flipY = rnd.nextBoolean()
        val g = FloatArray(12) { i ->
            var gx = (i % 4) / 3.0
            var gy = (i / 4) / 2.0
            if (flipX) gx = 1 - gx
            if (flipY) gy = 1 - gy
            (dim * (base + range * (0.75 * gx + 0.25 * gy) + 0.08 * rnd.nextDouble())).toFloat()
        }
        val small = Mat(3, 4, CvType.CV_32F)
        small.put(0, 0, g)
        val gain = Mat()
        Imgproc.resize(small, gain, size, 0.0, 0.0, Imgproc.INTER_CUBIC)
        small.release()

        if (shadowEdge) {
            // a hard-edged shadow: everything on one side of a straight line through the middle of the photo
            val dark = Mat(h, w, CvType.CV_32F, Scalar(1.0))
            val px = w * (0.35 + 0.3 * rnd.nextDouble())
            val py = h * (0.35 + 0.3 * rnd.nextDouble())
            val ang = rnd.nextDouble() * Math.PI
            val dx = cos(ang)
            val dy = sin(ang)
            val side = if (rnd.nextBoolean()) 1.0 else -1.0
            val nx = -dy * side
            val ny = dx * side
            val big = 3.0 * w
            val poly = MatOfPoint(
                Point(px - big * dx, py - big * dy), Point(px + big * dx, py + big * dy),
                Point(px + big * dx + big * nx, py + big * dy + big * ny), Point(px - big * dx + big * nx, py - big * dy + big * ny))
            Imgproc.fillConvexPoly(dark, poly, Scalar(0.55))
            Imgproc.GaussianBlur(dark, dark, Size(7.0, 7.0), 0.0)
            Core.multiply(gain, dark, gain)
            dark.release(); poly.release()
        }

        val gain3 = Mat()
        Core.merge(listOf(gain, gain, gain), gain3)
        var f = Mat()
        img.convertTo(f, CvType.CV_32FC3)
        Core.multiply(f, gain3, f)
        gain.release(); gain3.release()

        if (glare != 0) {
            // added light: where it is strongest the ink is washed out along with the paper
            val gw = w / 8
            val gh = h / 8
            val cx = (glareAt?.x?.toDouble() ?: (w * (0.3 + 0.4 * rnd.nextDouble()))) / 8.0
            val cy = (glareAt?.y?.toDouble() ?: (h * (0.3 + 0.4 * rnd.nextDouble()))) / 8.0
            val sx = (if (glare == 2) 0.16 else 0.05) * w / 8.0
            val sy = (if (glare == 2) 0.04 else 0.05) * w / 8.0
            val a = if (glare == 2) Math.toRadians((rnd.nextDouble() - 0.5) * 50.0) else 0.0
            val amp = if (glare == 2) 210.0 else 150.0
            val ca = cos(a)
            val sa = sin(a)
            val spot = FloatArray(gw * gh) { i ->
                val x = i % gw - cx
                val y = i / gw - cy
                val u = x * ca + y * sa
                val v = -x * sa + y * ca
                (amp * exp(-0.5 * (u * u / (sx * sx) + v * v / (sy * sy)))).toFloat()
            }
            val lowSpot = Mat(gh, gw, CvType.CV_32F)
            lowSpot.put(0, 0, spot)
            val fullSpot = Mat()
            Imgproc.resize(lowSpot, fullSpot, size, 0.0, 0.0, Imgproc.INTER_CUBIC)
            val spot3 = Mat()
            Core.merge(listOf(fullSpot, fullSpot, fullSpot), spot3)
            Core.add(f, spot3, f)
            listOf(lowSpot, fullSpot, spot3).forEach { it.release() }
        }

        if (defocus) {
            // out of focus: every point becomes a disc 11 px across
            val k = Mat.zeros(11, 11, CvType.CV_32F)
            Imgproc.circle(k, Point(5.0, 5.0), 5, Scalar(1.0), -1)
            f = filtered(f, k)
        }
        if (motion) {
            // the hand moved 19 px during the exposure
            val n = 19
            val k = Mat.zeros(n, n, CvType.CV_32F)
            val a = rnd.nextDouble() * Math.PI
            val r = (n - 1) / 2.0
            Imgproc.line(k, Point(r - r * cos(a), r - r * sin(a)), Point(r + r * cos(a), r + r * sin(a)), Scalar(1.0), 1)
            f = filtered(f, k)
        }

        val noise = Mat(h, w, CvType.CV_32FC3)
        Core.setRNGSeed((seed and 0x7fffffffL).toInt())       // OpenCV's own generator, set per photo so runs repeat
        Core.randn(noise, 0.0, noiseSigma)
        Core.add(f, noise, f)
        val lit = Mat()
        f.convertTo(lit, CvType.CV_8UC3)
        Imgproc.GaussianBlur(lit, lit, Size(3.0, 3.0), 0.0)   // a lens is never pixel sharp
        noise.release(); f.release()
        swap(lit)
    }

    private fun filtered(f: Mat, kernel: Mat): Mat {
        Core.divide(kernel, Scalar(Core.sumElems(kernel).`val`[0]), kernel)
        val out = Mat()
        Imgproc.filter2D(f, out, -1, kernel, Point(-1.0, -1.0), 0.0, Core.BORDER_REPLICATE)
        kernel.release(); f.release()
        return out
    }

    // ---- file ----

    /** A cheap camera or a heavily shrunk upload: the photo is only longSide pixels wide. */
    fun resize(longSide: Int) {
        val s = longSide.toDouble() / maxOf(img.cols(), img.rows())
        val out = Mat()
        Imgproc.resize(img, out, Size(Math.rint(img.cols() * s), Math.rint(img.rows() * s)), 0.0, 0.0, Imgproc.INTER_AREA)
        then(doubleArrayOf(s, 0.0, 0.0, 0.0, s, 0.0, 0.0, 0.0, 1.0))
        swap(out)
    }

    /** Saved as JPEG at this quality and read back. */
    fun jpeg(quality: Int) {
        val buf = MatOfByte()
        val opts = MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, quality)
        Imgcodecs.imencode(".jpg", img, buf, opts)
        val out = Imgcodecs.imdecode(buf, Imgcodecs.IMREAD_COLOR)
        buf.release(); opts.release()
        swap(out)
    }
}
