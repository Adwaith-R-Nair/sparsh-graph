package app.sparsh.graph.core.trace

import org.junit.Assert.assertEquals
import org.junit.Test

class HapticSequencerTest {

    /** A motor that writes down what it was told and when, with timers driven by hand. */
    private class FakeMotor : HapticSequencer.Port {
        var now = 0L
        val log = ArrayList<String>()
        private val due = LongArray(HapticSequencer.TIMER_COUNT) { -1L }
        lateinit var seq: HapticSequencer

        override fun playBand(band: Int) { log += "$now band $band" }
        override fun playCue(cue: Int, leadIn: Boolean) { log += "$now cue $cue" + (if (leadIn) " after silence" else "") }
        override fun cancel() { log += "$now off" }
        override fun post(timer: Int, delayMs: Long) { due[timer] = now + delayMs }
        override fun unpost(timer: Int) { due[timer] = -1L }

        fun advanceTo(t: Long) {
            while (true) {
                var next = -1
                for (i in due.indices) if (due[i] in 0..t && (next < 0 || due[i] < due[next])) next = i
                if (next < 0) break
                now = due[next]
                due[next] = -1L
                seq.onTimer(next)
            }
            now = t
        }
    }

    private val cfg = TraceConfig()
    private val motor = FakeMotor()
    private val seq = HapticSequencer(cfg, motor).also { motor.seq = it }

    private fun band(t: Long, b: Int) {
        motor.advanceTo(t)
        seq.setBand(b)
    }

    @Test fun aFastCrossingAlwaysGivesOnePulseOfTheStrongestBand() {
        // Across the line and out again in 35 ms: far faster than the old 40 ms wait, which played nothing.
        val bands = intArrayOf(1, 2, 3, 4, 3, 2, 1, 0)
        for (i in bands.indices) band(i * 5L, bands[i])
        motor.advanceTo(2000L)
        // Band 4 is held for one full pulse (50 ms) before the motor follows the finger to "off".
        assertEquals(listOf("0 band 1", "50 band 4", "100 off"), motor.log)
    }

    @Test fun aCrossingDeliveredAsOneBatchOfSamplesIsFeltToo() {
        for (b in intArrayOf(1, 2, 3, 4, 3, 2, 1, 0)) band(0L, b)
        motor.advanceTo(2000L)
        assertEquals(listOf("0 band 1", "50 band 4", "100 off"), motor.log)
    }

    @Test fun aQuickDipIntoAStrongerBandIsPlayedThenTheBandTheFingerIsIn() {
        band(0L, 3)
        band(10L, 4)
        band(20L, 2)
        motor.advanceTo(2000L)
        assertEquals(listOf("0 band 3", "50 band 4", "100 band 2"), motor.log)
    }

    @Test fun aSlowApproachPlaysEveryBandAtOnce() {
        band(0L, 1)
        band(200L, 2)
        band(400L, 3)
        band(600L, 4)
        motor.advanceTo(1000L)
        assertEquals(listOf("0 band 1", "200 band 2", "400 band 3", "600 band 4"), motor.log)
    }

    @Test fun leavingTheLineNeverReplaysTheStrongerBand() {
        band(0L, 4)
        band(1000L, 3)
        band(1005L, 2)
        band(1010L, 1)
        band(1015L, 0)
        motor.advanceTo(3000L)
        assertEquals(listOf("0 band 4", "1000 band 3", "1050 off"), motor.log)
    }

    @Test fun aBandThatJustStartedKeepsItsFirstPulse() {
        band(0L, 4)
        band(10L, 0)
        motor.advanceTo(1000L)
        assertEquals(listOf("0 band 4", "50 off"), motor.log)
    }

    @Test fun aCueReplacesTheBandAndTheBandComesBackWhenTheCueIsOver() {
        band(0L, 4)
        motor.advanceTo(500L)
        seq.cue(HapticPatterns.CUE_DIP)
        band(600L, 2)                       // the finger moves on while the cue plays: nothing may cut the cue
        val cueMs = HapticPatterns.cueMs(HapticPatterns.CUE_DIP, true, cfg)
        motor.advanceTo(500L + cueMs - 1L)
        assertEquals(listOf("0 band 4", "500 cue 2 after silence"), motor.log)
        motor.advanceTo(500L + cueMs)
        assertEquals("${500L + cueMs} band 2", motor.log.last())
        assertEquals(3, motor.log.size)
    }

    @Test fun aCueWithNothingPlayingStartsAtOnce() {
        seq.cue(HapticPatterns.CUE_EDGE)
        motor.advanceTo(1000L)
        assertEquals(listOf("0 cue 0"), motor.log)     // no silence first, and no band afterwards
        band(1000L, 1)
        assertEquals("1000 band 1", motor.log.last())
    }

    @Test fun aSecondCueReplacesTheFirst() {
        band(0L, 4)
        motor.advanceTo(300L)
        seq.cue(HapticPatterns.CUE_LANDMARK)
        motor.advanceTo(350L)
        seq.cue(HapticPatterns.CUE_DIP)
        val dipMs = HapticPatterns.cueMs(HapticPatterns.CUE_DIP, true, cfg)
        motor.advanceTo(5000L)
        assertEquals(
            listOf("0 band 4", "300 cue 1 after silence", "350 cue 2 after silence", "${350L + dipMs} band 4"),
            motor.log)
    }

    @Test fun theEdgeCueStartsAtOnceEvenOverABand() {
        // Leaving the plot near the end of the line: band 4 is playing, and the finger may be gone in 50 ms.
        band(0L, 4)
        motor.advanceTo(300L)
        seq.cue(HapticPatterns.CUE_EDGE)
        val edgeMs = HapticPatterns.cueMs(HapticPatterns.CUE_EDGE, false, cfg)
        motor.advanceTo(5000L)
        assertEquals(listOf("0 band 4", "300 cue 0", "${300L + edgeMs} band 4"), motor.log)
    }

    @Test fun aBandHeldForItsWholeTrainIsStartedAgainBeforeItRunsOut() {
        band(0L, 4)
        val train = HapticPatterns.trainMs(4, cfg)
        motor.advanceTo(train)
        assertEquals(listOf("0 band 4", "${train - 120L} band 4"), motor.log)
    }

    @Test fun stopSilencesAndCancelsEveryTimer() {
        band(0L, 4)
        band(5L, 2)
        motor.advanceTo(10L)
        seq.stop()
        motor.advanceTo(30000L)
        assertEquals(listOf("0 band 4", "10 off"), motor.log)
        band(30000L, 3)                     // and it starts cleanly again
        assertEquals("30000 band 3", motor.log.last())
    }

    @Test fun bandsOutsideTheRangeAreClamped() {
        band(0L, 9)
        band(100L, -3)
        assertEquals(listOf("0 band 4", "100 off"), motor.log)
    }
}
