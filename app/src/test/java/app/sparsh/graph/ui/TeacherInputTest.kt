package app.sparsh.graph.ui

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TeacherInputTest {
    @Test fun plainNumbersParse() {
        assertEquals(12.0, parseAxisValue("12")!!, 0.0)
        assertEquals(-3.5, parseAxisValue(" -3.5 ")!!, 0.0)
        assertEquals(-2.0, parseAxisValue("\u22122")!!, 0.0)      // a typographic minus sign
        assertEquals(12.5, parseAxisValue("\u0967\u0968.\u096B")!!, 0.0)      // Devanagari digits from a Hindi keyboard
        assertEquals(0.125, parseAxisValue("0.125")!!, 0.0)
    }

    @Test fun aSingleCommaIsADecimalPoint() {
        assertEquals(2.5, parseAxisValue("2,5")!!, 0.0)
        assertEquals(0.25, parseAxisValue("0,25")!!, 0.0)
        assertEquals("nothing can be thousands of zero", 0.125, parseAxisValue("0,125")!!, 0.0)
        assertEquals(-0.125, parseAxisValue("-0,125")!!, 0.0)
    }

    @Test fun thousandsSeparatorsAreRefusedNotMisread() {
        assertNull("1,000 must not become 1", parseAxisValue("1,000"))
        assertNull(parseAxisValue("1,00,000"))
        assertNull(parseAxisValue("1,234.5"))
    }

    @Test fun wordsAndEmptyTextAreRefused() {
        assertNull(parseAxisValue(""))
        assertNull(parseAxisValue("-"))
        assertNull(parseAxisValue("ten"))
        assertNull(parseAxisValue("NaN"))
        assertNull(parseAxisValue("Infinity"))
    }

    private val w = 1600
    private val h = 1200
    private fun taps(vararg p: Pair<Float, Float>) = p.map { Offset(it.first, it.second) }

    @Test fun sensibleAxisTapsPass() {
        assertNull(axisTapsProblem(taps(200f to 1000f, 1400f to 1010f, 190f to 150f), w, h))
        assertNull("fewer than three taps is not yet an error", axisTapsProblem(taps(200f to 1000f), w, h))
    }

    @Test fun threeTapsOnOneSpotAreRefused() {
        assertNotNull(axisTapsProblem(taps(200f to 1000f, 202f to 1001f, 199f to 998f), w, h))
    }

    @Test fun tapsInTheWrongOrderAreRefused() {
        // y end tapped second, x end tapped third
        assertNotNull(axisTapsProblem(taps(200f to 1000f, 190f to 150f, 1400f to 1010f), w, h))
    }

    @Test fun aSlantedSecondTapIsRefused() {
        assertNotNull(axisTapsProblem(taps(200f to 1000f, 1400f to 600f, 190f to 150f), w, h))
    }
}
