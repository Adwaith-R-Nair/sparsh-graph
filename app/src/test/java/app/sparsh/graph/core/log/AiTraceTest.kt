package app.sparsh.graph.core.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTraceTest {
    private val steps = listOf(
        Step(1, 1000, "voice", "heard", "where is the peak"),
        Step(2, 2600, "agent:cloud openai/gpt-6-luna", "chose WHERE_PEAK", "where is the peak"),
        Step(3, 3000, "app", "spoke: Highest point", ""),
        Step(4, 5000, "voice", "heard", "capital of france"),
        Step(5, 5300, "agent:rules", "no match", "capital of france"),
        Step(6, 9000, "voice", "heard", "why"),
        Step(7, 9900, "agent:on-device gemini-nano", "refused by the app", "number not in the facts: 40"),
    )

    @Test fun pairsEachRequestWithItsDecision() {
        val d = AiTrace.decisions(steps)
        assertEquals(3, d.size)
        assertEquals("cloud", d[0].who); assertEquals(1600L, d[0].ms); assertEquals("chose WHERE_PEAK", d[0].choice)
        assertEquals("rules", d[1].who)
        assertTrue(d[2].refused); assertEquals("on-device", d[2].who)
    }

    @Test fun countsWhoAnswered() {
        val t = AiTrace.totals(AiTrace.decisions(steps))
        assertEquals(3, t.requests); assertEquals(1, t.cloud); assertEquals(1, t.rules); assertEquals(1, t.onDevice); assertEquals(1, t.refused)
        assertEquals(900L, t.medianMs)
    }
}
