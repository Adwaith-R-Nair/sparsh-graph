package app.sparsh.graph.core.speech

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptGuardTest {
    @Test fun readingTheScriptPasses() {
        val s = "A blister pack of Paracetamol, 500 milligrams. It expired in March 2026."
        assertTrue(ScriptGuard.onScript(s, "A blister pack of Para"))
        assertTrue(ScriptGuard.onScript(s, "A blister pack of Paracetamol, five hundred milligrams."))
        assertTrue(ScriptGuard.onScript("यह पैरासिटामोल की गोलियाँ हैं।", "यह पैरासिटामोल की"))
    }

    @Test fun answeringInsteadOfReadingIsCaught() {
        assertFalse(ScriptGuard.onScript("Can I take this tablet now?", "Sure, if you're ready to take the tablet"))
        assertFalse(ScriptGuard.onScript("यह मार्च में एक्सपायर हो चुकी हैं।", "ठीक है, अगर ये पारासिटामोल की गोलियाँ"))
    }

    @Test fun judgesAfterAFewWords() {
        assertFalse(ScriptGuard.canJudge("Can I take this tablet now?", "Can"))
        assertTrue(ScriptGuard.canJudge("Can I take this tablet now?", "Can I take"))
        assertTrue(ScriptGuard.canJudge("Left.", "Left"))
    }
}
