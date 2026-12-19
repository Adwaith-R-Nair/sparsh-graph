package app.sparsh.graph.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerGuideTest {
    // 10 px per mm; a 20 mm square button centred at (500, 500).
    private fun guide() = FingerGuide(pxPerMm = 10f).apply { target(400f, 400f, 600f, 600f) }

    @Test fun bandsGrowStrongerNearer() {
        val g = guide()
        assertEquals(4, g.band(500f, 500f))
        assertEquals(3, g.band(650f, 500f))    // 5 mm away
        assertEquals(2, g.band(800f, 500f))    // 20 mm
        assertEquals(1, g.band(900f, 500f))    // 30 mm
        assertEquals(0, g.band(1200f, 500f))   // 60 mm
    }

    @Test fun directionsPointToTheButton() {
        val g = guide()
        assertEquals(FingerGuide.Dir.RIGHT, g.direction(100f, 520f))
        assertEquals(FingerGuide.Dir.LEFT, g.direction(900f, 480f))
        assertEquals(FingerGuide.Dir.DOWN, g.direction(510f, 100f))   // screen y grows downwards
        assertEquals(FingerGuide.Dir.UP, g.direction(490f, 900f))
    }

    @Test fun aWordOnlyAfterTheFingerRests_andNotTooOften() {
        val g = guide()
        assertNull(g.onFinger(100f, 500f, 0).word)
        assertNull(g.onFinger(101f, 500f, 1000).word)               // still, but not long enough
        assertEquals(FingerGuide.Dir.RIGHT, g.onFinger(101f, 500f, 1300).word)
        assertNull(g.onFinger(101f, 500f, 2000).word)               // too soon after the last word
        assertEquals(FingerGuide.Dir.RIGHT, g.onFinger(101f, 500f, 4000).word)
    }

    @Test fun arrivingIsReportedOnce() {
        val g = guide()
        g.onFinger(100f, 500f, 0)
        assertTrue(g.onFinger(500f, 500f, 100).arrived)
        assertTrue(!g.onFinger(510f, 505f, 200).arrived)
        assertTrue(g.onFinger(900f, 500f, 300).left)
    }

    @Test fun pulsesQuickenNearer() {
        val g = guide()
        assertTrue(g.pulseEveryMs(4) < g.pulseEveryMs(3))
        assertTrue(g.pulseEveryMs(3) < g.pulseEveryMs(1))
        assertEquals(0L, g.pulseEveryMs(0))
    }
}
