package app.sparsh.graph.core.trace

import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.trace.HapticCaps
import app.sparsh.graph.trace.HapticOut
import app.sparsh.graph.trace.ToneOut
import app.sparsh.graph.trace.TraceEngine
import app.sparsh.graph.trace.TraceMode
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TraceEngineTest {

    private class FakeTone : ToneOut {
        override var freq = 0f
        override var gain = 0f
        override var pan = 0f
        override var duck = 1f
        override var muted = false
        val blips = ArrayList<Boolean>()
        override fun start() {}
        override fun stop() {}
        override fun blip(high: Boolean) { blips += high }
    }

    private class FakeHaptic(vibrator: Boolean = true) : HapticOut {
        override val caps = HapticCaps(vibrator, vibrator, vibrator)
        var band = 0
        var landmarks = 0
        var stops = 0
        override fun setBand(band: Int, eventTimeMs: Long) { this.band = band }
        override fun landmark() { landmarks++ }
        override fun stop() { stops++; band = 0 }
    }

    private val tone = FakeTone()
    private val haptic = FakeHaptic()
    private val engine = TraceEngine(tone, haptic).also {
        it.attach(FakeScenes.twoBumps(), 2000, 1000, 400f, 400f, 400, 2.5f)
    }
    private val p get() = engine.prepared!!

    private fun peak(): Int {
        var best = -1
        for (i in p.lmRole.indices) {
            if (p.lmRole[i] == PointRole.PEAK && (best < 0 || p.lmY[i] < p.lmY[best])) best = i
        }
        return best
    }

    @Test fun nothingBeforeTheFirstTouch() {
        val e = TraceEngine(FakeTone(), FakeHaptic())
        assertNull(e.prepared)
        assertTrue(e.lastFingerXN.isNaN())
        assertTrue(e.lastFingerYN.isNaN())
        assertEquals(0, e.lastBand)
        e.onFinger(10f, 10f, 0L, true)   // not attached: ignored
        assertTrue(e.lastFingerXN.isNaN())
    }

    @Test fun fingerOnTheLineGivesBandFourAndLiftSilencesEverything() {
        val k = peak()
        engine.onFinger(p.lmX[k], p.lmY[k] + 0.5f * p.pxPerMm, 100L, true)
        assertEquals(4, engine.lastBand)
        assertEquals(4, haptic.band)
        assertEquals(0.75f, tone.gain, 1e-5f)
        assertTrue(tone.freq > 600f)
        assertEquals(0.30f, engine.lastFingerXN, 0.02f)
        assertTrue(engine.presenter.value.active)
        assertEquals(TraceMode.TRACE, engine.presenter.value.mode)

        engine.onFinger(p.lmX[k], p.lmY[k], 120L, false)
        assertEquals(0, engine.lastBand)
        assertEquals(0f, tone.gain, 0f)
        assertEquals(0, haptic.band)
        assertTrue(haptic.stops > 0)
        assertFalse(engine.presenter.value.active)
        assertEquals(0.30f, engine.lastFingerXN, 0.02f)   // kept for "where am I"
    }

    @Test fun landmarkFiresOnceWhileTheFingerStaysOnIt() {
        val k = peak()
        val mm = p.pxPerMm
        engine.onFinger(p.lmX[k] - 20f * mm, p.lmY[k], 0L, true)
        assertEquals(0, haptic.landmarks)
        engine.onFinger(p.lmX[k], p.lmY[k], 10L, true)
        assertEquals(1, haptic.landmarks)
        assertEquals(listOf(true), tone.blips)   // high blip for a peak
        assertEquals(PointRole.PEAK, engine.presenter.value.landmark)
        // Jitter around the rim (4 mm in, 4.8 mm hold) must not fire it again.
        for (i in 0 until 20) {
            val d = if (i % 2 == 0) 4.4f else 3.6f
            engine.onFinger(p.lmX[k], p.lmY[k] - d * mm, 20L + i, true)
        }
        assertEquals(1, haptic.landmarks)
        // Leave clearly, come back: fires again.
        engine.onFinger(p.lmX[k], p.lmY[k] - 8f * mm, 60L, true)
        assertNull(engine.presenter.value.landmark)
        engine.onFinger(p.lmX[k], p.lmY[k], 70L, true)
        assertEquals(2, haptic.landmarks)
    }

    @Test fun suppressedForcesBandZeroAndSilence() {
        val k = peak()
        engine.onFinger(p.lmX[k], p.lmY[k] + 1f, 0L, true)
        assertEquals(4, engine.lastBand)
        engine.suppressed = true
        assertEquals(0, engine.lastBand)
        assertEquals(0f, tone.gain, 0f)
        assertEquals(0, haptic.band)
        assertEquals(TraceMode.SUPPRESSED, engine.presenter.value.mode)
        engine.onFinger(p.lmX[k], p.lmY[k] + 2f, 10L, true)
        assertEquals(0, engine.lastBand)
        assertEquals(0f, tone.gain, 0f)
        assertEquals(0, haptic.band)
        // Feedback returns for a resting finger as soon as listening ends.
        engine.suppressed = false
        assertEquals(4, engine.lastBand)
        assertEquals(0.75f, tone.gain, 1e-5f)
        assertEquals(4, haptic.band)
    }

    @Test fun leavingTheScreenInDrawModeDoesNotBreakTheNextGraph() {
        engine.beginStroke()
        engine.onFinger(p.xPx(0.3f), p.yPx(0.5f), 10L, true)
        engine.detach()                                    // the student pressed Close while drawing
        assertTrue(engine.lastFingerXN.isNaN())
        engine.attach(FakeScenes.twoBumps(), 2000, 1000, 400f, 400f, 400, 2.5f)
        assertTrue("no finger position carried over", engine.lastFingerXN.isNaN())
        val k = peak()
        engine.onFinger(p.lmX[k], p.lmY[k] + 0.5f * p.pxPerMm, 100L, true)
        assertEquals("bands work again", 4, engine.lastBand)
        assertEquals(4, haptic.band)
        assertEquals(TraceMode.TRACE, engine.presenter.value.mode)
        assertTrue("no stroke left over", engine.endStroke().isEmpty())
    }

    @Test fun drawModeFollowsTheFingerAndReturnsTheStroke() {
        engine.beginStroke()
        val landmarksBefore = haptic.landmarks
        val n = 50
        for (i in 0 until n) {
            val xN = 0.1f + 0.8f * i / (n - 1)
            engine.onFinger(p.xPx(xN), p.yPx(0.5f), i.toLong(), true)
        }
        assertEquals(TraceMode.DRAW, engine.presenter.value.mode)
        assertEquals(220f * 4f.pow(0.5f), tone.freq, 0.5f)   // the finger's own height, not the curve's
        assertEquals(0, haptic.band)
        assertEquals(landmarksBefore, haptic.landmarks)
        assertEquals(0, engine.lastBand)
        engine.onFinger(p.xPx(0.9f), p.yPx(0.5f), 60L, false)
        assertEquals(0f, tone.gain, 0f)

        val stroke = engine.endStroke()
        assertEquals(n, stroke.size)
        assertEquals(0.1f, stroke.first().x, 1e-4f)
        assertEquals(0.9f, stroke.last().x, 1e-4f)
        assertEquals(0.5f, stroke[10].y, 1e-4f)
        assertEquals(TraceMode.TRACE, engine.presenter.value.mode)
        assertTrue(engine.endStroke().isEmpty())
    }

    @Test fun sweepPlaysTheCurveWithoutHaptics() {
        engine.sweepTo(0.30f)
        assertEquals(TraceMode.SWEEP, engine.presenter.value.mode)
        assertTrue(tone.gain > 0f)
        assertEquals(-0.4f, tone.pan, 1e-4f)
        val atPeak = tone.freq
        engine.sweepTo(0.50f)
        assertTrue(tone.freq < atPeak)
        assertEquals(0, haptic.band)
        engine.sweepTo(0.01f)            // left of the curve: silent
        assertEquals(0f, tone.gain, 0f)
        engine.sweepTo(0.6f)
        engine.endSweep()
        assertEquals(0f, tone.gain, 0f)
        assertEquals(TraceMode.TRACE, engine.presenter.value.mode)
    }

    @Test fun aFingerTakesOverFromASweep() {
        val k = peak()
        engine.sweepTo(0.2f)
        engine.onFinger(p.lmX[k], p.lmY[k], 5L, true)
        assertEquals(TraceMode.TRACE, engine.presenter.value.mode)
        val gain = tone.gain
        engine.sweepTo(0.9f)             // a late sweep step is ignored
        engine.endSweep()                // and the late endSweep must not silence the finger
        assertEquals(gain, tone.gain, 0f)
        assertEquals(4, engine.lastBand)
    }

    @Test fun presenterIsThrottledToAboutThirtyASecond() {
        val k = peak()
        var changes = 0
        var last = engine.presenter.value
        // 1 second of 240 Hz samples wandering near the line, away from the landmark.
        for (i in 0 until 240) {
            val t = (i * 1000L) / 240L
            engine.onFinger(p.lmX[k] + 200f + i, p.lmY[k] + 300f, t, true)
            val now = engine.presenter.value
            if (now !== last) { changes++; last = now }
        }
        assertTrue("presenter changed $changes times", changes in 20..36)
    }

    @Test fun audioOnlyPhoneGetsATickOnReachingTheLine() {
        val t = FakeTone()
        val e = TraceEngine(t, FakeHaptic(vibrator = false))
        e.attach(FakeScenes.lineThroughZero(), 2000, 1000, 400f, 400f, 400, 2.5f)
        val q = e.prepared
        assertNotNull(q)
        val x = q!!.xPx(0.5f)
        val y = q.yPx(0.5f)
        e.onFinger(x, y - 20f * q.pxPerMm, 0L, true)
        assertTrue(t.blips.isEmpty())
        e.onFinger(x, y, 10L, true)
        assertEquals(listOf(true), t.blips)
        e.onFinger(x + 1f, y, 20L, true)
        assertEquals(1, t.blips.size)
    }

    @Test fun detachSilences() {
        val k = peak()
        engine.onFinger(p.lmX[k], p.lmY[k], 0L, true)
        engine.detach()
        assertNull(engine.prepared)
        assertEquals(0f, tone.gain, 0f)
        assertEquals(0, engine.lastBand)
    }
}
