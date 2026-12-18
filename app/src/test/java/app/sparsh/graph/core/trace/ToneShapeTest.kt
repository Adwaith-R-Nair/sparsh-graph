package app.sparsh.graph.core.trace

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToneShapeTest {
    private val n = 4096

    /** How much of harmonic k is in one cycle of the shape. */
    private fun share(level: Float, k: Int): Double {
        var dot = 0.0
        var norm = 0.0
        for (i in 0 until n) {
            val ph = 2.0 * PI * i / n
            dot += ToneShape.sample(ph, level) * sin(k * ph)
            norm += sin(k * ph) * sin(k * ph)
        }
        return dot / norm
    }

    @Test fun lowNotesGetHarmonicsAndHighNotesStayPure() {
        assertEquals(1f, ToneShape.harmonicWeight(220f), 0f)
        assertEquals(1f, ToneShape.harmonicWeight(330f), 0f)
        assertEquals(0f, ToneShape.harmonicWeight(660f), 0f)
        assertEquals(0f, ToneShape.harmonicWeight(880f), 0f)
        val mid = ToneShape.harmonicWeight(440f)
        assertTrue(mid > 0.5f && mid < 0.8f)
        // The weight never steps: a rising pitch changes its colour smoothly.
        var f = 200f
        while (f < 900f) {
            assertTrue(abs(ToneShape.harmonicWeight(f + 1f) - ToneShape.harmonicWeight(f)) < 0.01f)
            f += 1f
        }
    }

    @Test fun theShapeIsTheSinePlusAQuietSecondAndThirdHarmonic() {
        assertEquals(1.0, share(0.3f, 1), 1e-3)
        assertEquals(0.3, share(0.3f, 2), 1e-3)
        assertEquals(0.15, share(0.3f, 3), 1e-3)
        assertEquals(0.0, share(0.3f, 4), 1e-3)
        // Level 0 is exactly the old pure sine.
        for (i in 0 until 64) {
            val ph = 2.0 * PI * i / 64
            assertEquals(sin(ph).toFloat(), ToneShape.sample(ph, 0f), 0f)
        }
    }

    @Test fun thePeakLeavesRoomForABlip() {
        var peak = 0f
        for (i in 0 until n) peak = maxOf(peak, abs(ToneShape.sample(2.0 * PI * i / n, ToneShape.MAX_LEVEL)))
        // Loudest tone 0.75 * 0.6 * peak, plus a 0.4 blip, must stay inside full scale.
        assertTrue("peak $peak", peak < 1.3f)
        assertTrue(0.75f * 0.6f * peak + 0.4f < 1f)
        assertTrue(TraceConfig().lowNoteHarmonics <= ToneShape.MAX_LEVEL)
    }
}
