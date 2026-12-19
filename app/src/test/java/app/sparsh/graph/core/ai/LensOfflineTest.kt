package app.sparsh.graph.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LensOfflineTest {
    private val strip = """
        PARACIP-500
        Paracetamol Tablets IP 500 mg
        Dosage: 1 tablet every 6 hours
        Batch No: PC2311
        MFG: 04/2024
        EXP: 03/2026
    """.trimIndent()

    @Test fun readsExpiryFormats() {
        assertEquals(LensOffline.Expiry(3, 2026, "03/2026"), LensOffline.expiry("EXP: 03/2026"))
        assertEquals(3, LensOffline.expiry("Exp. Date 03-26")?.month)
        assertEquals(2026, LensOffline.expiry("Exp. Date 03-26")?.year)
        assertEquals(LensOffline.Expiry(11, 2027, "nov 2027"), LensOffline.expiry("EXPIRY NOV 2027"))
        assertEquals(1, LensOffline.expiry("Use before 01/2028")?.month)
        assertNull(LensOffline.expiry("MFG: 04/2024"))     // a manufacturing date is not an expiry date
    }

    @Test fun anExpiredMedicineIsWarnedAbout() {
        val f = LensOffline.facts(strip)
        assertEquals("medicine", f.kind)
        val r = LensOffline.reading(f, strip, todayMonth = 12, todayYear = 2026, seen = emptyList())
        assertNotNull(r.warning)
        assertTrue(r.warning!!.en.contains("March 2026"))
    }

    @Test fun anUnexpiredMedicineIsNot() {
        val r = LensOffline.reading(LensOffline.facts(strip), strip, todayMonth = 2, todayYear = 2026, seen = emptyList())
        assertNull(r.warning)
        assertTrue(r.en.contains("Expiry: March 2026"))
    }

    @Test fun aScamMessageIsWarnedAbout() {
        val sms = "Dear customer your KYC expired, account will be blocked today. Share the OTP immediately."
        val r = LensOffline.reading(LensOffline.facts(sms), sms, 12, 2026, emptyList())
        assertEquals("message", r.kind)
        assertNotNull(r.warning)
    }

    @Test fun aBillGivesTheAmount() {
        val f = LensOffline.facts("Electricity bill\nConsumer No 1234\nAmount payable ₹ 1,250.00\nDue date 05/01/2027")
        assertEquals("bill", f.kind)
        assertEquals("₹1,250.00", f.amount)
        assertFalse(f.scam.suspicious)
    }
}
