package app.sparsh.graph.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagramRulesTest {
    private val parts = listOf(
        DiagramRules.Part("Nucleus", "केंद्रक", 0.5f, 0.5f, 0.85f, 0.25f, "Control centre", "नियंत्रण केंद्र"),
        DiagramRules.Part("Atrium", "आलिंद", 0.2f, 0.2f, 0.1f, 0.1f, "", ""),
        DiagramRules.Part("Left atrium", "बायाँ आलिंद", 0.7f, 0.7f, 0.9f, 0.9f, "", ""),
    )
    private val toPx = { x: Float, y: Float -> (x * 1000f) to (y * 1000f) }

    @Test fun findsThePartOrItsLabelUnderTheFinger() {
        assertEquals(0, DiagramRules.partAt(parts, 505f, 498f, 40f, toPx))
        assertEquals(0, DiagramRules.partAt(parts, 850f, 255f, 40f, toPx))    // on the label
        assertNull(DiagramRules.partAt(parts, 350f, 350f, 40f, toPx))
    }

    @Test fun bandsFromTheDistanceToALine() {
        assertEquals(4, DiagramRules.lineBand(0.5f))
        assertEquals(3, DiagramRules.lineBand(2f))
        assertEquals(1, DiagramRules.lineBand(8f))
        assertEquals(0, DiagramRules.lineBand(20f))
    }

    @Test fun findsTheNamedPart_longestNameFirst_inEitherLanguage() {
        assertEquals(0, DiagramRules.partNamed(parts, "where is the nucleus?"))
        assertEquals(2, DiagramRules.partNamed(parts, "take me to the left atrium"))
        assertEquals(0, DiagramRules.partNamed(parts, "केंद्रक कहाँ है"))
        assertNull(DiagramRules.partNamed(parts, "what is photosynthesis"))
    }

    @Test fun knowsAWhereQuestion() {
        assertTrue(DiagramRules.asksWhere("where is the nucleus"))
        assertTrue(DiagramRules.asksWhere("केंद्रक कहाँ है"))
        assertFalse(DiagramRules.asksWhere("what does the nucleus do"))
    }
}
