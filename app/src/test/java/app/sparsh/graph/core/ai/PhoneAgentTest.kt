package app.sparsh.graph.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAgentTest {
    private val screen = listOf(
        PhoneAgent.Item(1, "Search", "button", clickable = true, editable = false),
        PhoneAgent.Item(2, "Search YouTube", "field", clickable = true, editable = true),
        PhoneAgent.Item(3, "Pay ₹500", "button", clickable = true, editable = false),
        PhoneAgent.Item(4, "Enter UPI PIN", "button", clickable = true, editable = false),
        PhoneAgent.Item(5, "Delete chat", "button", clickable = true, editable = false),
        PhoneAgent.Item(6, "Shopping", "text", clickable = false, editable = false),
    )
    private fun step(a: String, t: Int? = null, text: String = "") = PhoneAgent.Step(a, t, text, "", "")

    @Test fun parsesAStep() {
        val s = PhoneAgent.parse("""{"action":"click","target":"1","text":"","say_hi":"खोज रहा हूँ","say_en":"Searching"}""")!!
        assertEquals("CLICK", s.action); assertEquals(1, s.target); assertEquals("Searching", s.sayEn)
    }

    @Test fun parsesANumericTarget() {
        assertEquals(2, PhoneAgent.parse("""{"action":"TYPE","target":2,"text":"bhajan","say_hi":"","say_en":""}""")!!.target)
    }

    @Test fun allowsOrdinaryPresses() {
        assertTrue(PhoneAgent.check(step("CLICK", 1), screen) is PhoneAgent.Checked.Ok)
        assertTrue(PhoneAgent.check(step("TYPE", 2, "bhajan"), screen) is PhoneAgent.Checked.Ok)
        assertTrue(PhoneAgent.check(step("CLICK", 6), screen) is PhoneAgent.Checked.Ok)   // "Shopping" contains no forbidden word
    }

    @Test fun neverPressesPayPinOrDelete() {
        assertTrue(PhoneAgent.check(step("CLICK", 3), screen) is PhoneAgent.Checked.Refused)
        assertTrue(PhoneAgent.check(step("CLICK", 4), screen) is PhoneAgent.Checked.Refused)
        assertTrue(PhoneAgent.check(step("CLICK", 5), screen) is PhoneAgent.Checked.Refused)
    }

    @Test fun refusesItemsNotOnScreenAndUnknownActions() {
        assertTrue(PhoneAgent.check(step("CLICK", 99), screen) is PhoneAgent.Checked.Refused)
        assertTrue(PhoneAgent.check(step("INSTALL_APP"), screen) is PhoneAgent.Checked.Refused)
        assertTrue(PhoneAgent.check(step("TYPE", 1, "x"), screen) is PhoneAgent.Checked.Refused)   // not editable
    }

    @Test fun describesTheScreenCompactly() {
        val d = PhoneAgent.describe(screen)
        assertTrue(d.contains("[2] field (tap,type): Search YouTube"))
        assertTrue(PhoneAgent.userPrompt("play bhajan", "YouTube", screen, emptyList()).contains("THE USER ASKED: play bhajan"))
    }

    @Test fun offlineRequests() {
        assertEquals("BACK", PhoneAgent.offlineAction("go back"))
        assertEquals("READ", PhoneAgent.offlineAction("मेरी स्क्रीन पर क्या है"))
        assertEquals("SCAM_CHECK", PhoneAgent.offlineAction("is this a scam"))
        assertEquals(null, PhoneAgent.offlineAction("play a bhajan on youtube"))
    }
}

class ScamRulesTest {
    @Test fun flagsClassicScams() {
        assertTrue(ScamRules.check("Dear customer your KYC expired, account will be blocked today. Update immediately http://bit.ly/x").suspicious)
        assertTrue(ScamRules.check("This is CBI. You are under digital arrest. Do not disconnect.").suspicious)
        assertTrue(ScamRules.check("Share the OTP to receive your refund of Rs 5000").suspicious)
        assertTrue(ScamRules.check("आपका बिजली कनेक्शन आज रात काट दिया जाएगा। तुरंत इस नंबर पर कॉल करें").suspicious)
    }

    @Test fun leavesOrdinaryMessagesAlone() {
        assertFalse(ScamRules.check("Beta, dinner at 8? Bring milk.").suspicious)
        assertFalse(ScamRules.check("Your order has been delivered. Rate your experience.").suspicious)
    }

    @Test fun readsAnAmount() {
        assertEquals("₹1,250.00", ScamRules.amount("Paying Ramesh ₹ 1,250.00 from SBI"))
        assertEquals(null, ScamRules.amount("No amount here"))
    }
}
