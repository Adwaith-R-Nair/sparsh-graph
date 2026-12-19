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
        override var likelySuppressed = false
        var band = 0
        var landmarks = 0
        var stops = 0
        val roles = ArrayList<PointRole>()
        override fun setBand(band: Int, eventTimeMs: Long) { this.band = band }
        override fun landmark() { landmarks++ }
        override fun landmark(role: PointRole) { roles += role; landmark() }
        override fun stop() { stops++; band = 0 }
    }

    private val tone = FakeTone()
    private val haptic = FakeHaptic()
    /** The clock the engine reads. The finger helpers below set it to the time of each event. */
    private var now = 0L
    private val engine = TraceEngine(tone, haptic, TraceConfig()) { now }.also {
        it.attach(FakeScenes.twoBumps(), 2000, 1000, 400f, 400f, 400, 2.5f)
    }
    private val p get() = engine.prepared!!

    private fun touch(x: Float, y: Float, t: Long, active: Boolean = true) {
        now = t
        engine.onFinger(x, y, t, active)
    }

    /** Height of the curve at xN, in view px. */
    private fun curveY(xN: Float) = p.yPx(p.heightAt(xN))

    /** Slides along the curve from xN a to b at the given speed, one sample every 8 ms. Returns the end time. */
    private fun followLine(a: Float, b: Float, t0: Long, mmPerS: Float): Long {
        val mm = kotlin.math.abs(b - a) * p.plotW / p.pxPerMm
        val steps = maxOf(1, (mm / mmPerS * 1000f / 8f).toInt())
        for (i in 1..steps) {
            val x = a + (b - a) * i / steps
            touch(p.xPx(x), curveY(x), t0 + 8L * i)
        }
        return t0 + 8L * steps
    }

    /** Slides in a straight line in view px at the given speed, one sample every 8 ms. Returns the end time. */
    private fun slide(x0: Float, y0: Float, x1: Float, y1: Float, t0: Long, mmPerS: Float): Long {
        val mm = kotlin.math.hypot(x1 - x0, y1 - y0) / p.pxPerMm
        val steps = maxOf(1, (mm / mmPerS * 1000f / 8f).toInt())
        for (i in 1..steps) touch(x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps, t0 + 8L * i)
        return t0 + 8L * steps
    }

    /** Holds the finger still, with the small jitter a real finger has, one sample every 8 ms. */
    private fun rest(x: Float, y: Float, t0: Long, ms: Long): Long {
        var t = t0
        var i = 0
        while (t < t0 + ms) {
            t += 8L
            touch(x + (if (i % 2 == 0) 2f else -2f), y, t)
            i++
        }
        return t
    }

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
        assertEquals(-0.4f * TraceConfig().panLimit, tone.pan, 1e-4f)   // 30 percent across, pan limited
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

    @Test fun aPhoneWhoseVibrationIsLikelySuppressedGetsTheSameTick() {
        val t = FakeTone()
        val h = FakeHaptic(vibrator = true)
        val e = TraceEngine(t, h)
        e.attach(FakeScenes.lineThroughZero(), 2000, 1000, 400f, 400f, 400, 2.5f)
        val q = e.prepared!!
        val x = q.xPx(0.5f)
        val y = q.yPx(0.5f)
        // Vibration works: reaching the line is felt, so no tick.
        e.onFinger(x, y - 20f * q.pxPerMm, 0L, true)
        e.onFinger(x, y, 10L, true)
        assertTrue(t.blips.isEmpty())
        e.onFinger(x, y, 20L, false)
        // Battery saver came on: the motor is still there but the system drops the vibration.
        h.likelySuppressed = true
        e.onFinger(x, y - 20f * q.pxPerMm, 100L, true)
        assertTrue(t.blips.isEmpty())
        e.onFinger(x, y, 110L, true)
        assertEquals(listOf(true), t.blips)
        assertEquals(4, h.band)   // the band is still sent, in case the guess is wrong
    }

    @Test fun eachKindOfLandmarkAsksForItsOwnCue() {
        val k = peak()
        val dip = p.lmRole.indices.first { p.lmRole[it] == PointRole.TROUGH }
        touch(p.lmX[k], p.lmY[k], 0L)
        touch(p.lmX[dip], p.lmY[dip], 500L)
        assertEquals(listOf(PointRole.PEAK, PointRole.TROUGH), haptic.roles)
        assertEquals(listOf(true, false), tone.blips)      // the blips stay: high for a peak, low for a dip

        val t = FakeTone()
        val h = FakeHaptic()
        val e = TraceEngine(t, h)
        e.attach(FakeScenes.sine(), 2000, 1000, 400f, 400f, 400, 2.5f)
        val q = e.prepared!!
        val cross = q.lmRole.indices.first { q.lmRole[it] == PointRole.X_CROSSING }
        e.onFinger(q.lmX[cross], q.lmY[cross], 0L, true)
        assertEquals(listOf(PointRole.X_CROSSING), h.roles)
        assertTrue("a crossing has no blip, so its vibration cue must be its own", t.blips.isEmpty())
    }

    // ---- The answer position (answerXN, answerYN) ----

    @Test fun noAnswerPositionBeforeTheFingerHasBeenSomewhere() {
        assertTrue(engine.answerXN.isNaN())
        assertTrue(engine.answerYN.isNaN())
        touch(p.xPx(0.5f), p.yPx(0.9f), 1000L)             // just landed, far from the line
        assertTrue(engine.answerXN.isNaN())
        assertEquals(0.5f, engine.lastFingerXN, 1e-4f)      // the live position is there at once
    }

    @Test fun traceToTheMiddleThenSlideOutToTheRightEdgeAnswersForTheMiddle() {
        val k = peak()
        val peakXN = p.xN(p.lmX[k])
        var t = 1000L
        touch(p.xPx(0.10f), curveY(0.10f), t)
        t = followLine(0.10f, peakXN, t, 40f)
        t = rest(p.lmX[k], p.lmY[k], t, 400L)               // the student has found the peak
        assertEquals(peakXN, engine.answerXN, 0.005f)
        // Now towards the buttons without lifting, along the line all the way, as the worst case.
        t = followLine(peakXN, 0.96f, t, 100f)
        t = slide(p.xPx(0.96f), curveY(0.96f), 1999f, curveY(0.96f), t, 100f)
        assertEquals("the live position is the plot edge", 1f, engine.lastFingerXN, 0f)
        assertEquals("the answer is still the peak", peakXN, engine.answerXN, 0.005f)
        assertEquals(p.yN(p.lmY[k]), engine.answerYN, 0.01f)
        touch(2400f, curveY(0.96f), t + 8L, active = false)  // lifted over the buttons
        assertEquals(peakXN, engine.answerXN, 0.005f)
        now = t + 60_000L                                    // and it stays while the student listens
        assertEquals(peakXN, engine.answerXN, 0.005f)
    }

    @Test fun underTalkBackTheHoverExitAtTheSurfaceEdgeDoesNotMoveTheAnswer() {
        val k = peak()
        var t = rest(p.lmX[k], p.lmY[k], 1000L, 400L)
        // Straight right, off the line, and the last hover samples fall in the inset strip.
        t = slide(p.lmX[k], p.lmY[k], 1995f, p.lmY[k], t, 80f)
        touch(1999f, p.lmY[k], t + 8L, active = false)
        assertEquals(p.xN(p.lmX[k]), engine.answerXN, 0.005f)
    }

    @Test fun aFastPassThroughGivesNothingNew() {
        // Nothing yet: a pass straight across, over the line, at 300 mm a second, lifted inside the plot.
        var t = 1000L
        touch(p.xPx(0.10f), p.yPx(0.95f), t)
        t = slide(p.xPx(0.10f), p.yPx(0.95f), p.xPx(0.90f), p.yPx(0.95f), t, 300f)
        touch(p.xPx(0.90f), p.yPx(0.95f), t + 8L, active = false)
        assertTrue(engine.answerXN.isNaN())

        // With an answer in place, neither a pass across nor a pass down through the line changes it.
        val k = peak()
        t = rest(p.lmX[k], p.lmY[k], t + 500L, 400L)
        touch(p.lmX[k], p.lmY[k], t + 8L, active = false)
        val x = engine.answerXN
        val y = engine.answerYN
        assertEquals(p.xN(p.lmX[k]), x, 0.005f)

        t += 500L
        touch(0f, p.yPx(0.95f), t)                           // from the left inset to the right inset
        t = slide(0f, p.yPx(0.95f), 1999f, p.yPx(0.95f), t, 300f)
        touch(1999f, p.yPx(0.95f), t + 8L, active = false)
        assertEquals(x, engine.answerXN, 0f)

        t += 500L
        val xc = p.xPx(0.60f)
        touch(xc, p.yPx(0.98f), t)                           // top to bottom, crossing the line
        t = slide(xc, p.yPx(0.98f), xc, p.yPx(0.02f), t, 300f)
        touch(xc, p.yPx(0.02f), t + 8L, active = false)
        assertEquals(x, engine.answerXN, 0f)
        assertEquals(y, engine.answerYN, 0f)
    }

    @Test fun followingTheLineAndLiftingOnItAnswersForThatPlace() {
        var t = 1000L
        touch(p.xPx(0.10f), curveY(0.10f), t)
        t = followLine(0.10f, 0.50f, t, 60f)                 // steady, never resting
        assertEquals(0.50f, engine.answerXN, 0.01f)          // also right while the finger is still down
        touch(p.xPx(0.50f), curveY(0.50f), t + 8L, active = false)
        assertEquals(0.50f, engine.answerXN, 0.01f)
        assertEquals(p.heightAt(0.50f), engine.answerYN, 0.02f)
    }

    @Test fun followingTheLineOutOfThePlotWithoutEverRestingGivesNoAnswerRatherThanAnOldOne() {
        val k = peak()
        var t = rest(p.lmX[k], p.lmY[k], 1000L, 400L)
        touch(p.lmX[k], p.lmY[k], t + 8L, active = false)
        assertEquals(p.xN(p.lmX[k]), engine.answerXN, 0.005f)
        // A new touch on the second bump: along the line and straight out, with no rest anywhere.
        t += 2000L
        touch(p.xPx(0.60f), curveY(0.60f), t)
        t = followLine(0.60f, 0.96f, t, 60f)
        t = slide(p.xPx(0.96f), curveY(0.96f), 1999f, curveY(0.96f), t, 60f)
        touch(1999f, curveY(0.96f), t + 8L, active = false)
        // Not the right edge, and not the peak from the touch before, which is no longer where the student was.
        assertTrue(engine.answerXN.isNaN())
        assertTrue(engine.answerYN.isNaN())
    }

    @Test fun aRestingFingerCountsEvenWhenItSendsNoEvents() {
        touch(p.xPx(0.5f), p.yPx(0.9f), 1000L)               // down, then perfectly still: no move events
        now = 1100L
        assertTrue(engine.answerXN.isNaN())
        now = 1300L                                           // asked with the other hand while it rests
        assertEquals(0.5f, engine.answerXN, 1e-4f)
        assertEquals(0.9f, engine.answerYN, 1e-4f)
        touch(p.xPx(0.5f), p.yPx(0.9f), 1400L, active = false)
        now = 9000L
        assertEquals(0.5f, engine.answerXN, 1e-4f)
        assertEquals(0.9f, engine.answerYN, 1e-4f)
    }

    @Test fun aFingerOnTheVeryEndOfTheLineCountsButTheInsetStripDoesNot() {
        val right = p.plotLeft + p.plotW
        val y = p.yPx(0.5f)
        var t = rest(right + 1f * p.pxPerMm, y, 1000L, 400L)  // 1 mm past the plot edge
        assertEquals(1f, engine.answerXN, 0f)
        touch(right + 1f * p.pxPerMm, y, t + 8L, active = false)

        engine.attach(FakeScenes.twoBumps(), 2000, 1000, 400f, 400f, 400, 2.5f)
        t = rest(right + 3f * p.pxPerMm, y, t + 500L, 400L)   // 3 mm past it: resting on the way to the buttons
        assertTrue(engine.answerXN.isNaN())
    }

    @Test fun inDrawModeOnlyRestingMovesTheAnswer() {
        engine.beginStroke()
        var t = 1000L
        touch(p.xPx(0.10f), curveY(0.10f), t)
        t = followLine(0.10f, 0.50f, t, 60f)                 // along the hidden target: no line to follow here
        assertTrue(engine.answerXN.isNaN())
        t = rest(p.xPx(0.50f), curveY(0.50f), t, 400L)
        assertEquals(0.50f, engine.answerXN, 0.01f)
    }

    @Test fun aNewGraphResetsTheAnswerPosition() {
        val k = peak()
        val t = rest(p.lmX[k], p.lmY[k], 1000L, 400L)
        touch(p.lmX[k], p.lmY[k], t + 8L, active = false)
        assertFalse(engine.answerXN.isNaN())
        engine.attach(FakeScenes.sine(), 2000, 1000, 400f, 400f, 400, 2.5f)
        assertTrue(engine.answerXN.isNaN())
        assertTrue(engine.answerYN.isNaN())

        val t2 = rest(p.xPx(0.5f), p.yPx(0.5f), t + 1000L, 400L)
        assertFalse(engine.answerXN.isNaN())
        now = t2
        engine.detach()                                      // even with the finger still down
        assertTrue(engine.answerXN.isNaN())
        assertTrue(engine.answerYN.isNaN())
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
