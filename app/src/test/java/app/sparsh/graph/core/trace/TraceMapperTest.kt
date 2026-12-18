package app.sparsh.graph.core.trace

import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.scene.Scene
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sparsh.curve.CurveMath

class TraceMapperTest {
    private val cfg = TraceConfig()

    // 2000 x 1000 px view at 400 dpi: 60 px inset, 15.75 px per mm.
    private fun prep(scene: Scene) = PreparedScene.build(scene, 2000, 1000, 400f, 400f, 400, 2.5f, cfg)

    private fun map(p: PreparedScene, x: Float, y: Float, prevBand: Int = 0): TraceFrame {
        val out = TraceFrame()
        TraceMapper.map(p, x, y, prevBand, cfg, out)
        return out
    }

    /** Index of the highest PEAK landmark; the curve is flat there, so moving straight up moves straight away. */
    private fun mainPeak(p: PreparedScene): Int {
        var best = -1
        for (i in p.lmRole.indices) {
            if (p.lmRole[i] == PointRole.PEAK && (best < 0 || p.lmY[i] < p.lmY[best])) best = i
        }
        return best
    }

    @Test fun layoutUsesInsetAndStretchesThePlot() {
        val p = prep(FakeScenes.twoBumps())
        assertEquals(60f, p.plotLeft, 1e-3f)
        assertEquals(60f, p.plotTop, 1e-3f)
        assertEquals(1880f, p.plotW, 1e-3f)
        assertEquals(880f, p.plotH, 1e-3f)
        assertEquals(400f / 25.4f, p.pxPerMm, 1e-4f)
        assertTrue(p.sortedX)
        assertTrue(p.startsPath[0])
        assertEquals(1, p.startsPath.count { it })
    }

    @Test fun badXdpiFallsBackToDensityDpi() {
        val p = PreparedScene.build(FakeScenes.sine(), 2000, 1000, 160f, 160f, 400, 2.5f, cfg)
        assertEquals(400f / 25.4f, p.pxPerMm, 1e-4f)
        val q = PreparedScene.build(FakeScenes.sine(), 2000, 1000, 380f, 380f, 400, 2.5f, cfg)
        assertEquals(380f / 25.4f, q.pxPerMm, 1e-4f)
    }

    @Test fun bandByDistance() {
        val p = prep(FakeScenes.twoBumps())
        val k = mainPeak(p)
        val x = p.lmX[k]
        val y = p.lmY[k]
        val mm = p.pxPerMm
        assertEquals(4, map(p, x, y).band)
        assertEquals(4, map(p, x, y - 2.0f * mm).band)
        assertEquals(3, map(p, x, y - 4.0f * mm).band)
        assertEquals(2, map(p, x, y - 7.0f * mm).band)
        assertEquals(1, map(p, x, y - 10.0f * mm).band)
        assertEquals(0, map(p, x, y - 15.0f * mm).band)
    }

    @Test fun hysteresisHoldsABandUntilOnePointTwoTimesItsRadius() {
        val p = prep(FakeScenes.twoBumps())
        val k = mainPeak(p)
        val x = p.lmX[k]
        val y = p.lmY[k]
        val mm = p.pxPerMm
        // 2.8 mm away: outside band 4's 2.5 mm, inside its 3.0 mm exit radius.
        assertEquals(3, map(p, x, y - 2.8f * mm, prevBand = 0).band)
        assertEquals(3, map(p, x, y - 2.8f * mm, prevBand = 3).band)
        assertEquals(4, map(p, x, y - 2.8f * mm, prevBand = 4).band)
        // 3.2 mm away: past the exit radius, so band 4 is left.
        assertEquals(3, map(p, x, y - 3.2f * mm, prevBand = 4).band)
        // Band 1 is held to 14.4 mm, then drops to 0.
        assertEquals(1, map(p, x, y - 14.0f * mm, prevBand = 1).band)
        assertEquals(0, map(p, x, y - 14.0f * mm, prevBand = 0).band)
        assertEquals(0, map(p, x, y - 15.0f * mm, prevBand = 1).band)
        // Moving nearer is never delayed.
        assertEquals(4, map(p, x, y - 1.0f * mm, prevBand = 1).band)
    }

    @Test fun gapBetweenPathsAndOutsideTheCurve() {
        val p = prep(FakeScenes.withGap())
        assertEquals(2, p.startsPath.count { it })
        val y = p.yPx(0.5f)
        val inGap = map(p, p.xPx(0.50f), y)
        assertTrue(inGap.inGap)
        assertEquals(0f, inGap.gain, 0f)
        assertTrue(map(p, p.xPx(0.01f), y).inGap)    // left of where the curve starts
        assertTrue(map(p, p.xPx(0.99f), y).inGap)    // right of where it ends
        val onLeft = map(p, p.xPx(0.20f), y)
        assertFalse(onLeft.inGap)
        assertTrue(onLeft.gain > 0f)
        assertFalse(map(p, p.xPx(0.80f), y).inGap)
    }

    @Test fun gainStepsWithTheBand() {
        val p = prep(FakeScenes.twoBumps())
        val k = mainPeak(p)
        val on = map(p, p.lmX[k], p.lmY[k])
        assertEquals(0.75f, on.gain, 1e-5f)
        val far = map(p, p.lmX[k], p.lmY[k] - 15f * p.pxPerMm)
        assertEquals(0.25f, far.gain, 1e-5f)
    }

    @Test fun pitchFollowsTheCurveHeightNotTheFinger() {
        val scene = FakeScenes.twoBumps()
        val p = prep(scene)
        for (xN in floatArrayOf(0.1f, 0.3f, 0.5f, 0.72f, 0.9f)) {
            val expected = 220f * 4f.pow(CurveMath.yAt(scene.curvePoints, xN))
            val low = map(p, p.xPx(xN), p.yPx(0.05f))
            val high = map(p, p.xPx(xN), p.yPx(0.95f))
            assertEquals(expected, low.freqHz, expected * 1e-3f)
            assertEquals(low.freqHz, high.freqHz, 0f)
            assertTrue(low.freqHz in 220f..880f)
        }
        // Higher on the curve sounds higher.
        val peak = map(p, p.xPx(0.30f), p.yPx(0f)).freqHz
        val dip = map(p, p.xPx(0.50f), p.yPx(1f)).freqHz
        assertTrue(peak > dip)
    }

    @Test fun panRunsFromLeftToRightButNeverAllTheWay() {
        val p = prep(FakeScenes.sine())
        val y = p.yPx(0.5f)
        val limit = cfg.panLimit
        assertEquals(-limit, map(p, p.xPx(0f), y).pan, 1e-5f)
        assertEquals(0f, map(p, p.xPx(0.5f), y).pan, 1e-5f)
        assertEquals(limit, map(p, p.xPx(1f), y).pan, 1e-5f)
        assertTrue(map(p, p.xPx(0.25f), y).pan < map(p, p.xPx(0.75f), y).pan)
        // A finger in the inset is clamped to the plot edge.
        val edge = map(p, 0f, y)
        assertEquals(-limit, edge.pan, 1e-5f)
        assertEquals(0f, edge.xN, 0f)
    }

    @Test fun theQuieterChannelKeepsAboutAThirdOfTheLevelAtThePlotEdges() {
        val p = prep(FakeScenes.sine())
        for (xN in floatArrayOf(0f, 1f)) {
            val pan = map(p, p.xPx(xN), p.yPx(0.5f)).pan
            // The equal-power law ToneEngine uses: left = cos, right = sin of (pan + 1) * 45 degrees.
            val ang = (pan + 1f) * (PI.toFloat() / 4f)
            val left = cos(ang)
            val right = sin(ang)
            val ratio = min(left, right) / max(left, right)
            assertTrue("quieter channel at $ratio of the louder", ratio >= 0.30f && ratio <= 0.40f)
        }
        // With one earbud the tone at the far edge is still within 10 dB of the near edge.
        assertTrue(TraceMapper.pan(1f, cfg) <= 0.6f + 1e-6f)
    }

    @Test fun panLimitZeroIsMono() {
        val mono = TraceConfig(panLimit = 0f)
        assertEquals(0f, TraceMapper.pan(0f, mono), 0f)
        assertEquals(0f, TraceMapper.pan(1f, mono), 0f)
        // A limit outside 0..1 is clamped, so a channel can never be pushed past silent.
        assertEquals(1f, TraceMapper.pan(1f, TraceConfig(panLimit = 3f)), 0f)
    }

    @Test fun normalisedFingerPositionHasYUp() {
        val p = prep(FakeScenes.sine())
        val f = map(p, p.xPx(0.25f), p.yPx(0.8f))
        assertEquals(0.25f, f.xN, 1e-5f)
        assertEquals(0.8f, f.yN, 1e-5f)
    }

    @Test fun landmarkInsideItsRadiusOnly() {
        val p = prep(FakeScenes.twoBumps())
        assertTrue(p.lmX.isNotEmpty())
        val k = mainPeak(p)
        val mm = p.pxPerMm
        assertEquals(k, map(p, p.lmX[k], p.lmY[k]).landmarkIndex)
        assertEquals(k, map(p, p.lmX[k], p.lmY[k] - 3.5f * mm).landmarkIndex)
        assertEquals(-1, map(p, p.lmX[k], p.lmY[k] - 5.0f * mm).landmarkIndex)
        assertEquals(PointRole.PEAK, p.lmRole[k])
        // Every landmark is found at its own position.
        for (i in p.lmX.indices) assertEquals(i, map(p, p.lmX[i], p.lmY[i]).landmarkIndex)
    }

    @Test fun noSegmentJoinsAcrossPaths() {
        val p = prep(FakeScenes.withGap())
        val second = (1 until p.startsPath.size).first { p.startsPath[it] }
        // Midpoint of the chord that would join the end of path 1 to the start of path 2.
        val mx = (p.vx[second - 1] + p.vx[second]) / 2f
        val my = (p.vy[second - 1] + p.vy[second]) / 2f
        val halfGapMm = abs(p.vx[second] - p.vx[second - 1]) / 2f / p.pxPerMm
        assertTrue("the gap must be wide enough for the test to mean something", halfGapMm > 8f && halfGapMm < 12f)
        val f = map(p, mx, my)
        assertEquals(1, f.band)          // about 9.5 mm from either loose end; a joined line would give 4
        assertTrue(f.inGap)
        // Right at a loose end the line is felt again.
        assertEquals(4, map(p, p.vx[second], p.vy[second]).band)
    }

    @Test fun regionIndexIsMinusOneForGraphs() {
        val p = prep(FakeScenes.sine())
        assertEquals(0, p.regionIds.size)
        assertEquals(-1, map(p, 500f, 500f).regionIndex)
    }

    @Test fun farFromEverythingIsBandZero() {
        val p = prep(FakeScenes.lineThroughZero())
        // Top left corner of the plot; the line starts at the bottom left.
        assertEquals(0, map(p, p.xPx(0.05f), p.yPx(1f)).band)
        // On the line.
        val on = map(p, p.xPx(0.5f), p.yPx(0.1f + 0.8f * (0.5f - 0.05f) / 0.9f))
        assertEquals(4, on.band)
    }
}
