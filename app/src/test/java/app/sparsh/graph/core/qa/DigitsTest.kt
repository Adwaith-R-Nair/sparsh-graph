package app.sparsh.graph.core.qa

import app.sparsh.graph.core.gate.TickText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class DigitsTest {
    @Test
    fun devanagariDigitsBecomePlainDigits() {
        assertEquals("0123456789", normaliseDigits("\u0966\u0967\u0968\u0969\u096A\u096B\u096C\u096D\u096E\u096F"))
        assertEquals("12.5", normaliseDigits("\u0967\u0968.\u096B"))
        assertEquals("25", normaliseDigits("2\u096B"))                          // mixed in one number
    }

    @Test
    fun theMinusSignBecomesAHyphen() {
        assertEquals("-3", normaliseDigits("\u2212\u0969"))
        assertEquals("-3.5", normaliseDigits("\u22123.5"))
        assertEquals("-4", normaliseDigits("-4"))
    }

    @Test
    fun everythingElseIsLeftAlone() {
        val plain = " 12.5 "
        assertSame(plain, normaliseDigits(plain))                               // not even trimmed
        assertEquals("", normaliseDigits(""))
        assertEquals("3,5", normaliseDigits("\u0969,\u096B"))                   // a comma stays a comma
        assertEquals("x = 2, y = -4", normaliseDigits("x = \u0968, y = \u2212\u096A"))
        assertEquals("\u0905\u0915\u094D\u0937 7", normaliseDigits("\u0905\u0915\u094D\u0937 \u096D"))   // Devanagari letters stay
        assertEquals("\u0661\u0662", normaliseDigits("\u0661\u0662"))           // digits of other scripts are not touched
        assertEquals("1e3", normaliseDigits("1e3"))
    }

    @Test
    fun phrasesOffersTheSameFunction() {
        assertEquals("-12.5", Phrases.normaliseDigits("\u2212\u0967\u0968.\u096B"))
    }

    @Test
    fun agreesWithTheTickReader() {
        // the tick reader accepts the same characters when it parses a number read from the photo
        for (raw in listOf("\u0968\u096B", "\u22124", "-3.5", "12")) {
            assertEquals(raw, TickText.parse(raw)!!, normaliseDigits(raw).toFloat(), 0f)
        }
    }
}
