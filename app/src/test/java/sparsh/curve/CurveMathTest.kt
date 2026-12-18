package sparsh.curve

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import org.junit.Assert.assertTrue
import org.junit.Test

/** The self checks that shipped with CurveMath.kt, run as one JUnit test. */
class CurveMathTest {
    private fun check(name: String, ok: Boolean, detail: String = "") {
        assertTrue("$name $detail", ok)
    }

    @Test
    fun selfChecks() {
        val n = 512
        // two full periods of a sine, x in 0..1, y in 0..1
        val sine = List(n) { i -> val x = i / (n - 1f); Pt(x, 0.5f + 0.4f * sin(4 * PI.toFloat() * x)) }
    
        val peaks = CurveMath.findPeaks(sine, 0.05f)
        val troughs = CurveMath.findPeaks(sine, 0.05f, invert = true)
        check("sine has 2 peaks", peaks.size == 2, peaks.joinToString { "%.3f".format(it.x) })
        check("sine has 2 troughs", troughs.size == 2, troughs.joinToString { "%.3f".format(it.x) })
        check("first peak near x=0.125", peaks.isNotEmpty() && abs(peaks[0].x - 0.125f) < 0.005f)
        check("trough keeps original y", troughs.isNotEmpty() && abs(troughs[0].y - 0.1f) < 0.005f)
    
        val cross = CurveMath.findCrossings(sine, 0.5f, 0.01f)
        check("sine crosses mid line 3 times inside", cross.size == 3, cross.joinToString { "%.3f".format(it.x) })
        check("first crossing near x=0.25", cross.isNotEmpty() && abs(cross[0].x - 0.25f) < 0.005f)
    
        // jitter must not create false peaks once smoothed and thresholded
        val rnd = java.util.Random(7)
        val noisy = sine.map { Pt(it.x, it.y + (rnd.nextFloat() - 0.5f) * 0.03f) }
        val rawPeaks = CurveMath.findPeaks(noisy, 0f)
        val ys = FloatArray(n) { noisy[it].y }
        val sg = CurveMath.savitzkyGolay(ys, 21)
        val smooth = List(n) { Pt(noisy[it].x, sg[it]) }
        val smPeaks = CurveMath.findPeaks(smooth, 0.05f)
        check("noise makes many raw peaks", rawPeaks.size > 20, "raw=${rawPeaks.size}")
        check("smoothed + prominence gives 2 peaks", smPeaks.size == 2, "got=${smPeaks.size}")
        check("SG keeps peak height within 0.02", smPeaks.isNotEmpty() && abs(smPeaks[0].y - 0.9f) < 0.02f,
              "y=${smPeaks.firstOrNull()?.y}")
    
        // SG window 5 must reproduce the textbook weights: a quadratic passes through unchanged
        val quad = FloatArray(50) { i -> val x = i / 49f; 3f * x * x - 2f * x + 1f }
        val quadS = CurveMath.savitzkyGolay(quad, 5)
        var maxErr = 0f
        for (i in 2 until 48) maxErr = max(maxErr, abs(quad[i] - quadS[i]))
        check("SG preserves a quadratic", maxErr < 1e-4f, "maxErr=$maxErr")
        val ma = CurveMath.movingAverage(FloatArray(10) { 2f }, 5)
        check("moving average of constant is constant", ma.all { abs(it - 2f) < 1e-6f })
    
        // resampling
        val rs = CurveMath.resampleByX(sine, 64)
        check("resampleByX count and ends", rs.size == 64 && rs.first().x == 0f && abs(rs.last().x - 1f) < 1e-6f)
        val line = listOf(Pt(0f, 0f), Pt(1f, 0f), Pt(1f, 1f))
        val ra = CurveMath.resampleByArcLength(line, 5)
        check("arc length resample hits the corner", abs(ra[2].x - 1f) < 1e-5f && abs(ra[2].y) < 1e-5f, ra.toString())
    
        // Frechet
        val shifted = sine.map { Pt(it.x, it.y + 0.1f) }
        check("frechet(self) = 0", CurveMath.discreteFrechet(sine, sine) == 0f)
        val fs = CurveMath.discreteFrechet(sine, shifted)
        check("frechet(shift 0.1) = 0.1", abs(fs - 0.1f) < 1e-4f, "got=$fs")
        val a = listOf(Pt(0f, 0f), Pt(1f, 0f), Pt(2f, 0f))
        val b = listOf(Pt(0f, 1f), Pt(1f, 1f), Pt(2f, 1f), Pt(3f, 1f))
        val fab = CurveMath.discreteFrechet(a, b)
        check("frechet unequal lengths", abs(fab - hypot(1f, 1f)) < 1e-5f, "got=$fab")
    
        // DTW and score
        check("dtw(self) = 0", CurveMath.dtwMeanDistance(sine, sine) == 0f)
        val ds = CurveMath.dtwMeanDistance(sine, shifted)
        check("dtw mean(shift 0.1) <= 0.1 and > 0.03", ds <= 0.1001f && ds > 0.03f, "got=$ds")
        val sSelf = CurveMath.matchScore(sine, sine)
        val sNoisy = CurveMath.matchScore(sine, noisy)
        val flat = List(64) { Pt(it / 63f, 0.5f) }
        val sFlat = CurveMath.matchScore(sine, flat)
        val sRev = CurveMath.matchScore(sine, sine.reversed())
        val parabola = List(128) { i -> val x = i / 127f; Pt(x, 4f * x * (1f - x)) }
        val sPar = CurveMath.matchScore(sine, parabola)
        check("score(self) = 100", sSelf == 100, "got=$sSelf")
        check("score(jittery trace) >= 80", sNoisy >= 80, "got=$sNoisy")
        check("score(flat line) < score(jittery)", sFlat < sNoisy, "flat=$sFlat")
        check("score(parabola vs sine) <= 40", sPar <= 40, "got=$sPar")
        check("right-to-left stroke accepted (float rounding allowed)", sRev >= 98, "got=$sRev")
    
        // axis scale fit: ticks 0,2,4,6 at pixel 100,300,500,700
        val (ka, kb, res) = CurveMath.fitLine(floatArrayOf(100f, 300f, 500f, 700f), floatArrayOf(0f, 2f, 4f, 6f))
        check("tick fit slope 0.01, intercept -1", abs(ka - 0.01) < 1e-6 && abs(kb + 1.0) < 1e-4 && res < 1e-4, "a=$ka b=$kb res=$res")
        val (_, _, resBad) = CurveMath.fitLine(floatArrayOf(100f, 300f, 500f, 700f), floatArrayOf(0f, 2f, 9f, 6f))
        check("misread tick shows as large residual", resBad > 1.0, "res=$resBad")
    
        // thinning: a thick diagonal band, 200 x 120
        val w = 200; val h = 120
        val img = ByteArray(w * h)
        for (x in 10 until 190) {
            val yc = 20 + (x - 10) * 80 / 180
            for (dy in -4..4) img[(yc + dy) * w + x] = 1
        }
        val t0 = System.nanoTime()
        Thinning.zhangSuen(img, w, h)
        val ms = (System.nanoTime() - t0) / 1e6
        var maxPerCol = 0; var emptyCols = 0
        for (x in 20 until 180) {
            var c = 0
            for (y in 0 until h) c += img[y * w + x]
            maxPerCol = max(maxPerCol, c)
            if (c == 0) emptyCols++
        }
        check("thinned band is 1 to 2 px per column", maxPerCol in 1..2 && emptyCols == 0, "max=$maxPerCol empty=$emptyCols ms=%.1f".format(ms))
        val med = Thinning.columnMedians(img, w, h)
        check("column medians follow the band centre", abs(med[100] - (20 + 90 * 80 / 180)) <= 2, "med[100]=${med[100]}")
    
        // thinning speed on a plot sized image, 1200 x 800 with a 9 px sine stroke
        val W = 1200; val H = 800
        val big = ByteArray(W * H)
        for (x in 20 until W - 20) {
            val yc = (H / 2 + 300 * sin(x / 120.0)).toInt()
            for (dy in -4..4) big[(yc + dy) * W + x] = 1
        }
        val t1 = System.nanoTime()
        Thinning.zhangSuen(big, W, H)
        val msBig = (System.nanoTime() - t1) / 1e6
        val medBig = Thinning.columnMedians(big, W, H)
        val gaps = (30 until W - 30).count { medBig[it] < 0 }
        check("1200x800 thinning leaves no column gaps", gaps == 0, "gaps=$gaps, laptop JVM ms=%.0f".format(msBig))
    
    }
}
