package app.sparsh.graph.core.qa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpokenNumberTest {
    @Test fun readsDigitsWordsAndHindi() {
        assertEquals(2, SpokenNumber.parse("2"))
        assertEquals(2, SpokenNumber.parse("there are two peaks"))
        assertEquals(3, SpokenNumber.parse("तीन"))
        assertEquals(2, SpokenNumber.parse("दो शिखर हैं"))
        assertEquals(4, SpokenNumber.parse("४"))
        assertEquals(0, SpokenNumber.parse("कोई नहीं"))
        assertEquals(1, SpokenNumber.parse("ek"))
        assertNull(SpokenNumber.parse("I don't know"))
    }
}
