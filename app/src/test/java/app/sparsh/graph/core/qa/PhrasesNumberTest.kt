package app.sparsh.graph.core.qa

import org.junit.Assert.assertEquals
import org.junit.Test

/** A spoken value must keep enough decimals to tell places on a small axis apart. */
class PhrasesNumberTest {
    @Test
    fun rangesOfTwoAndAboveAreSpokenAsBefore() {
        assertEquals("3", Phrases.number(3.04, 50.0))
        assertEquals("3", Phrases.number(3.04, 20.0))
        assertEquals("2.5", Phrases.number(2.49, 10.0))
        assertEquals("12.3", Phrases.number(12.345, 2.0))
        assertEquals("523417", Phrases.number(523417.2, 1000000.0))
        assertEquals(0, Phrases.decimalsFor(20.0))
        assertEquals(1, Phrases.decimalsFor(19.9))
        assertEquals(1, Phrases.decimalsFor(2.0))
    }

    @Test
    fun rangesFromOneFifthToTwoKeepTwoDecimals() {
        assertEquals("0.25", Phrases.number(0.251, 1.0))
        assertEquals("0.12", Phrases.number(0.123, 0.2))
        assertEquals(2, Phrases.decimalsFor(1.99))
        assertEquals(2, Phrases.decimalsFor(0.2))
    }

    @Test
    fun smallRangesGetTheDecimalsTheyNeed() {
        assertEquals("0.0048", Phrases.number(0.0048, 0.005))
        assertEquals("0.005", Phrases.number(0.0050, 0.005))
        assertEquals("0.023", Phrases.number(0.0234, 0.05))
        assertEquals("0.123", Phrases.number(0.1234, 0.19))
        assertEquals("0.000002", Phrases.number(0.000002, 0.00001))
        assertEquals("1000.0048", Phrases.number(1000.0048, 0.005))
        assertEquals(3, Phrases.decimalsFor(0.05))
        assertEquals(3, Phrases.decimalsFor(0.02))
        assertEquals(4, Phrases.decimalsFor(0.019))
        assertEquals(4, Phrases.decimalsFor(0.005))
    }

    @Test
    fun everyThousandthOfASmallAxisIsSpokenDifferently() {
        // y from 0 to 0.05: before the fix only 0, 0.01 .. 0.05 could be spoken
        val spoken = (0..50).map { Phrases.number(it * 0.001, 0.05) }
        assertEquals(51, spoken.toSet().size)
        assertEquals("0", spoken.first())
        assertEquals("0.05", spoken.last())
    }

    @Test
    fun signsAndOddRanges() {
        assertEquals("-0.0012", Phrases.number(-0.0012, 0.005))
        assertEquals("-0.0012", Phrases.number(-0.0012, -0.005))        // only the size of the range matters
        assertEquals("0", Phrases.number(-0.00001, 0.005))              // never "-0"
        assertEquals("0", Phrases.number(-0.001, 10.0))
        assertEquals("1.23", Phrases.number(1.234, 0.0))                // no range known: two decimals
        assertEquals("1.23", Phrases.number(1.234, Double.NaN))
        assertEquals("100", Phrases.number(100.0, 0.005))
    }
}
