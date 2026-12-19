package app.sparsh.graph.core.ai

import app.sparsh.graph.core.qa.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentTest {
    private val facts = """
        Numbers: NOT confirmed by a teacher. Never say a number.
        Describe graph: The line goes up, then down, then up higher. About two peaks.
        Highest point: The highest point is near the right.
    """.trimIndent()

    private fun ok(c: Agent.Checked) = (c as Agent.Checked.Ok).command

    @Test fun parsesPlainJson() {
        val d = Agent.parse("""{"action": "where_peak", "hi": "", "en": ""}""")!!
        assertEquals("WHERE_PEAK", d.action)
    }

    @Test fun parsesJsonInsideCodeFenceAndText() {
        val d = Agent.parse("Sure!\n```json\n{\"action\":\"EXPLAIN\",\"hi\":\"रेखा ऊपर जाती है\",\"en\":\"The line \\\"rises\\\".\"}\n```")!!
        assertEquals("EXPLAIN", d.action)
        assertEquals("रेखा ऊपर जाती है", d.hi)
        assertEquals("The line \"rises\".", d.en)
    }

    @Test fun noJsonIsNull() { assertNull(Agent.parse("I think the peak is on the right.")) }

    @Test fun anAppActionBecomesThatCommand() {
        assertEquals(Command.Ask(Intent.WHERE_TROUGH), ok(Agent.check(Agent.Decision("WHERE_TROUGH", "", ""), facts)))
        assertEquals(Command.GuideMe, ok(Agent.check(Agent.Decision("GUIDE_ME", "", ""), facts)))
    }

    @Test fun anInventedActionIsRefused() {
        assertTrue(Agent.check(Agent.Decision("DELETE_GRAPH", "", ""), facts) is Agent.Checked.Refused)
    }

    @Test fun anExplanationFromTheFactsIsKept() {
        val c = ok(Agent.check(Agent.Decision("EXPLAIN", "रेखा दो बार ऊपर जाती है।", "The line rises twice, and the right peak is higher."), facts))
        assertTrue(c is Command.Explain)
    }

    @Test fun aNumberNotInTheFactsIsRefused() {
        val c = Agent.check(Agent.Decision("EXPLAIN", "", "The highest point is at y equals 40."), facts)
        assertTrue(c is Agent.Checked.Refused)
    }

    @Test fun aDevanagariNumberNotInTheFactsIsRefused() {
        val c = Agent.check(Agent.Decision("EXPLAIN", "सबसे ऊँचा बिंदु ४० पर है।", "The highest point is high."), facts)
        assertTrue(c is Agent.Checked.Refused)
    }

    @Test fun aNumberThatIsInTheFactsMayBeSpoken() {
        val confirmed = "Numbers: confirmed by a teacher.\nHighest point: x equals 6.4, y equals 40."
        val c = Agent.check(Agent.Decision("EXPLAIN", "", "It is highest at y equals 40, when x is 6.4."), confirmed)
        assertTrue(c is Agent.Checked.Ok)
    }

    @Test fun aTooLongExplanationIsRefused() {
        val c = Agent.check(Agent.Decision("EXPLAIN", "", "word ".repeat(200)), facts)
        assertTrue(c is Agent.Checked.Refused)
    }

    @Test fun unknownWithWordsIsSpoken() {
        val c = ok(Agent.check(Agent.Decision("UNKNOWN", "मैं केवल इस ग्राफ़ के बारे में बता सकता हूँ।", "I can only talk about this graph."), facts))
        assertTrue(c is Command.Explain)
    }

    @Test fun promptsCarryFactsQuestionAndHistory() {
        val p = Agent.userPrompt(facts, "and the lowest?", listOf(Agent.Turn("where is the peak", "near the right")))
        assertTrue(p.contains("About two peaks"))
        assertTrue(p.contains("and the lowest?"))
        assertTrue(p.contains("near the right"))
        assertTrue(Agent.systemPrompt().contains("WHERE_PEAK"))
    }

    @Test fun lensPromptsCarryTodaysDate() {
        assertTrue(Lens.readPrompt("19 December 2026").contains("19 December 2026"))
        assertTrue(Lens.askPrompt("19 December 2026").contains("19 December 2026"))
    }

    @Test fun lensReadingWithAWarningIsParsed() {
        val r = Lens.parseReading("""{"kind":"medicine","hi":"यह दवा","en":"This medicine","warning_hi":"एक्सपायर","warning_en":"It expired in March 2026.","has_graph":"no"}""")!!
        assertEquals("medicine", r.kind)
        assertEquals("It expired in March 2026.", r.warning?.en)
    }
}
