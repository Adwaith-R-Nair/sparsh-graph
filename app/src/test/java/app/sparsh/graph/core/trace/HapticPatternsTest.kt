package app.sparsh.graph.core.trace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticPatternsTest {
    private val cfg = TraceConfig()
    private val bands = 1..cfg.radiiMm.size

    @Test fun nearerTheLineIsBothStrongerAndFaster() {
        for (b in bands.drop(1)) {
            assertTrue("band $b is stronger than band ${b - 1}",
                HapticPatterns.amplitude(b, cfg) > HapticPatterns.amplitude(b - 1, cfg))
            assertTrue("band $b is faster than band ${b - 1}",
                HapticPatterns.gapMs(b, cfg) < HapticPatterns.gapMs(b - 1, cfg))
        }
        assertEquals(255, HapticPatterns.amplitude(cfg.radiiMm.size, cfg))
        assertTrue("the weakest band is still strong enough to feel", HapticPatterns.amplitude(1, cfg) >= 100)
        // The rates stay clearly apart: each band's period is at most three quarters of the one before.
        for (b in bands.drop(1)) {
            val period = HapticPatterns.pulseMs(cfg) + HapticPatterns.gapMs(b, cfg)
            val before = HapticPatterns.pulseMs(cfg) + HapticPatterns.gapMs(b - 1, cfg)
            assertTrue("band $b: $period ms against $before ms", period * 4 <= before * 3)
        }
    }

    @Test fun everyPulseIsLongEnoughForACheapMotor() {
        assertTrue(HapticPatterns.pulseMs(cfg) >= 40L)
        assertTrue(cfg.cuePulseMs >= 40L)
        for (b in bands) {
            val t = HapticPatterns.bandTimings(b, cfg)
            val a = HapticPatterns.bandAmplitudes(b, cfg)
            assertEquals(t.size, a.size)
            for (i in t.indices) {
                if (a[i] > 0) assertTrue("band $b pulse of ${t[i]} ms", t[i] >= 40L)
                assertTrue(t[i] > 0L)
            }
        }
    }

    @Test fun aBandTrainStartsWithAPulseAndIsFinite() {
        for (b in bands) {
            val t = HapticPatterns.bandTimings(b, cfg)
            val a = HapticPatterns.bandAmplitudes(b, cfg)
            assertEquals(HapticPatterns.amplitude(b, cfg), a[0])
            assertEquals(0, a[1])
            assertEquals(t.sum(), HapticPatterns.trainMs(b, cfg))
            assertTrue(HapticPatterns.trainMs(b, cfg) in 7000L..8000L)
        }
    }

    private fun pulseCount(cue: Int, leadIn: Boolean) =
        HapticPatterns.cueAmplitudes(cue, leadIn).count { it > 0 }

    @Test fun theCuesAreToldApartByCountingAndByLength() {
        for (leadIn in listOf(false, true)) {
            assertEquals(1, pulseCount(HapticPatterns.CUE_EDGE, leadIn))
            assertEquals(2, pulseCount(HapticPatterns.CUE_LANDMARK, leadIn))
            assertEquals(3, pulseCount(HapticPatterns.CUE_DIP, leadIn))
            assertEquals(1, pulseCount(HapticPatterns.CUE_AXIS, leadIn))
        }
        // The x axis buzz is one pulse like the edge cue, so it must be much longer.
        val edge = HapticPatterns.cueTimings(HapticPatterns.CUE_EDGE, false, cfg)[0]
        val axis = HapticPatterns.cueTimings(HapticPatterns.CUE_AXIS, false, cfg)[0]
        assertTrue("buzz $axis ms against pulse $edge ms", axis >= 3 * edge)
    }

    @Test fun aCueIsFramedBySilence() {
        for (cue in 0 until HapticPatterns.CUE_COUNT) {
            val plain = HapticPatterns.cueAmplitudes(cue, false)
            val led = HapticPatterns.cueAmplitudes(cue, true)
            assertEquals(HapticPatterns.FULL, plain.first())
            assertEquals(0, led.first())                 // the silence that sets it apart from a band
            assertEquals(HapticPatterns.FULL, led[1])
            assertEquals(0, plain.last())                // the band does not come back onto the last pulse
            assertEquals(0, led.last())
            assertEquals(plain.size + 1, led.size)
            for (leadIn in listOf(false, true)) {
                val t = HapticPatterns.cueTimings(cue, leadIn, cfg)
                assertEquals(HapticPatterns.cueAmplitudes(cue, leadIn).size, t.size)
                assertEquals(t.sum(), HapticPatterns.cueMs(cue, leadIn, cfg))
                assertTrue(t.all { it > 0L })
            }
            assertEquals(HapticPatterns.cueMs(cue, false, cfg) + cfg.cueGapMs, HapticPatterns.cueMs(cue, true, cfg))
        }
    }

    @Test fun aDifferentBandCountSpreadsTheTables() {
        val three = TraceConfig(radiiMm = floatArrayOf(3f, 7f, 12f))
        assertEquals(100, HapticPatterns.amplitude(1, three))
        assertEquals(255, HapticPatterns.amplitude(3, three))
        assertEquals(300L, HapticPatterns.gapMs(1, three))
        assertEquals(50L, HapticPatterns.gapMs(3, three))
        assertTrue(HapticPatterns.gapMs(2, three) in 51L..299L)
        assertTrue(HapticPatterns.amplitude(2, three) in 101..254)
    }
}
