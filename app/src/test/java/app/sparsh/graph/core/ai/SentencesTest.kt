package app.sparsh.graph.core.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class SentencesTest {
    private fun feed(vararg chunks: String): List<String> {
        val s = Sentences(); val out = ArrayList<String>()
        chunks.forEach { out += s.add(it) }
        s.finish()?.let { out += it }
        return out
    }

    @Test fun firstSentenceComesOutAsSoonAsTheNextStarts() {
        val s = Sentences()
        assertEquals(emptyList<String>(), s.add("A blister pack of Paracetamol 500 mg"))
        assertEquals(listOf("A blister pack of Paracetamol 500 mg."), s.add(". It expired"))
        assertEquals("It expired", s.finish())
    }

    @Test fun numbersAndAbbreviationsDoNotSplit() =
        assertEquals(listOf("Dr. Rao prescribed 2.5 mg twice.", "Ask a pharmacist."), feed("Dr. Rao prescribed 2.", "5 mg twice. Ask a pharmacist."))

    @Test fun hindiSentencesSplitOnDanda() =
        assertEquals(listOf("यह पैरासिटामोल है।", "यह एक्सपायर हो चुकी है।"), feed("यह पैरासिटामोल है। यह एक्सपायर", " हो चुकी है।"))
}
