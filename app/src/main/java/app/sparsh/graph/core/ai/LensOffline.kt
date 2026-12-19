package app.sparsh.graph.core.ai

import java.util.Locale

/**
 * What Lens can work out on the phone alone, from the words in a photo and the phone's date: what kind of thing
 * it is, whether a medicine has expired, the amount on a bill, and whether a message looks like a scam. No AI and
 * no network; every rule here is plain and testable, so the safety-critical part (expiry) never depends on a model.
 */
object LensOffline {

    data class Facts(val kind: String, val title: String, val expiry: Expiry?, val amount: String?, val scam: ScamRules.Verdict)

    /** A printed expiry date, as month and year. */
    data class Expiry(val month: Int, val year: Int, val printed: String) {
        fun expired(todayMonth: Int, todayYear: Int) = year < todayYear || (year == todayYear && month < todayMonth)
        fun spokenEn() = "${MONTHS_EN[month - 1]} $year"
        fun spokenHi() = "${MONTHS_HI[month - 1]} $year"
    }

    private val MONTHS_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val MONTHS_HI = listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")
    private val MONTH_ABBR = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    /** "EXP 03/2026", "Exp. Date: 03-26", "EXPIRY MAR 2026", "Use before 11/2027". */
    fun expiry(text: String): Expiry? {
        val t = text.lowercase(Locale.ROOT)
        val key = Regex("(exp(iry)?(\\.|\\s)*(date)?|use\\s*before|best\\s*before)\\s*[:.]?\\s*")
        for (m in key.findAll(t)) {
            val rest = t.substring(m.range.last + 1).take(20)
            Regex("^(\\d{1,2})\\s*[/.\\-]\\s*(\\d{2,4})").find(rest)?.let { d ->
                val mo = d.groupValues[1].toInt(); var y = d.groupValues[2].toInt()
                if (y < 100) y += 2000
                if (mo in 1..12 && y in 2000..2100) return Expiry(mo, y, d.value.trim())
            }
            Regex("^([a-z]{3})[a-z]*\\.?\\s*[/.\\-]?\\s*(\\d{2,4})").find(rest)?.let { d ->
                val mo = MONTH_ABBR.indexOf(d.groupValues[1]) + 1; var y = d.groupValues[2].toInt()
                if (y < 100) y += 2000
                if (mo in 1..12 && y in 2000..2100) return Expiry(mo, y, d.value.trim())
            }
        }
        return null
    }

    fun facts(text: String): Facts {
        val t = text.lowercase(Locale.ROOT)
        val scam = ScamRules.check(text)
        val exp = expiry(text)
        val medicine = listOf("tablet", "capsule", "syrup", "mg", "dosage", "batch", "mfg", "i.p.", " ip ", "rx").count { t.contains(it) } >= 2
        val bill = listOf("amount", "due date", "bill", "total", "payable", "invoice", "consumer no").count { t.contains(it) } >= 2
        val kind = when {
            scam.suspicious -> "message"
            medicine -> "medicine"
            bill -> "bill"
            else -> "text"
        }
        val title = text.lines().map { it.trim() }.firstOrNull { it.length in 3..40 && it.count(Char::isLetter) >= 3 }.orEmpty()
        return Facts(kind, title, exp, ScamRules.amount(text), scam)
    }

    /** The spoken reading built from the facts: warning first, then what it is. Hindi and English. */
    fun reading(f: Facts, words: String, todayMonth: Int, todayYear: Int, seen: List<String>): Lens.Reading {
        var warning: Lens.Warning? = null
        if (f.expiry != null && f.expiry.expired(todayMonth, todayYear) && f.kind == "medicine")
            warning = Lens.Warning("यह दवा ${f.expiry.spokenHi()} में एक्सपायर हो चुकी है। इसे मत लीजिए।", "This medicine expired in ${f.expiry.spokenEn()}. Do not take it.")
        else if (f.scam.suspicious) ScamRules.warning(f.scam).let { (hi, en) -> warning = Lens.Warning(hi, en) }
        val en = buildString {
            when (f.kind) {
                "medicine" -> append("This looks like a medicine${if (f.title.isNotBlank()) ": ${f.title}" else ""}. ")
                "bill" -> append("This looks like a bill. ${f.amount?.let { "Amount: $it. " } ?: ""}")
                "message" -> append("This is a message. ")
                else -> if (seen.isNotEmpty()) append("I can see: ${seen.take(3).joinToString(", ")}. ")
            }
            if (f.expiry != null) append("Expiry: ${f.expiry.spokenEn()}. ")
            if (words.isNotBlank()) append("It says: ${Lens.offlineSummary(words, 300)}")
            else if (isEmpty()) append("I could not find any words. Hold the phone closer, in good light.")
        }.trim()
        val hi = buildString {
            when (f.kind) {
                "medicine" -> append("यह एक दवा लगती है${if (f.title.isNotBlank()) ": ${f.title}" else ""}। ")
                "bill" -> append("यह एक बिल लगता है। ${f.amount?.let { "रकम: $it। " } ?: ""}")
                "message" -> append("यह एक संदेश है। ")
                else -> if (seen.isNotEmpty()) append("मुझे दिख रहा है: ${seen.take(3).joinToString(", ")}। ")
            }
            if (f.expiry != null) append("एक्सपायरी: ${f.expiry.spokenHi()}। ")
            if (words.isNotBlank()) append("इसमें लिखा है: ${Lens.offlineSummary(words, 300)}")
            else if (isEmpty()) append("कोई शब्द नहीं मिले। फ़ोन पास लाइए, अच्छी रोशनी में।")
        }.trim()
        return Lens.Reading(f.kind, hi, en, warning, hasGraph = false)
    }
}
