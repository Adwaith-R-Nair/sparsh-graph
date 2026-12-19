package app.sparsh.graph.core.extract

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HintCheckTest {
    private val w = 1600
    private val h = 1200
    private fun ok(ox: Float, oy: Float, xx: Float, xy: Float, yx: Float, yy: Float, frac: Double = 0.1) =
        HintCheck.plausible(ox, oy, xx, xy, yx, yy, w, h, frac)

    @Test
    fun ordinaryTapsPass() {
        assertTrue(ok(200f, 1000f, 1400f, 1000f, 200f, 150f))
        // a slightly turned photo is still fine
        assertTrue(ok(200f, 1000f, 1400f, 1060f, 260f, 150f))
    }

    @Test
    fun threeTapsOnOneSpotFail() {
        assertFalse(ok(800f, 600f, 800f, 600f, 800f, 600f))
        assertFalse(ok(800f, 600f, 810f, 605f, 795f, 590f))
    }

    @Test
    fun tapsInTheWrongOrderFail() {
        assertFalse(ok(1400f, 1000f, 200f, 1000f, 1400f, 150f))      // x end left of the origin
        assertFalse(ok(200f, 150f, 1400f, 150f, 200f, 1000f))        // y end below the origin
        assertFalse(ok(200f, 1000f, 200f, 150f, 1400f, 1000f))       // the two ends swapped
    }

    @Test
    fun leaningAxesAndShortAxesFail() {
        assertFalse(ok(200f, 1000f, 1400f, 700f, 200f, 150f))        // "x axis" climbs a quarter of the height
        assertFalse(ok(200f, 1000f, 1400f, 1000f, 600f, 150f))       // "y axis" leans a quarter of the width
        assertFalse(ok(200f, 1000f, 300f, 1000f, 200f, 150f))        // x axis only 100 px long
        assertFalse(ok(200f, 1000f, 1400f, 1000f, 200f, 950f))       // y axis only 50 px long
        // the limit is a parameter
        assertTrue(ok(200f, 1000f, 300f, 1000f, 200f, 900f, frac = 0.05))
    }

    @Test
    fun notANumberFails() {
        assertFalse(ok(Float.NaN, 1000f, 1400f, 1000f, 200f, 150f))
        assertFalse(ok(200f, 1000f, 1400f, Float.NaN, 200f, 150f))
        assertFalse(ok(200f, 1000f, 1400f, 1000f, 200f, Float.NaN))
    }
}
