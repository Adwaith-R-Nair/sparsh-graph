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
