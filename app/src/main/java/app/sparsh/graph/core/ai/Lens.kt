package app.sparsh.graph.core.ai

/**
 * The rules for Sparsh Lens: a photo of anything (a medicine strip, a bill, a notice, a page) read out for a
 * person who cannot see it. Kept free of Android so it is unit tested.
 */
object Lens {

    /** What the AI found in the photo. [warning] is said first when set: an expiry passed, a scam, a danger. */
    data class Reading(val kind: String, val hi: String, val en: String, val warning: Warning?, val hasGraph: Boolean)
    data class Warning(val hi: String, val en: String)

    /** The answer to a follow-up question about the same photo. */
    data class Answer(val hi: String, val en: String)

    const val MAX_SPOKEN = 600

    /**
     * [today] is the phone's date, for example "19 December 2026". The AI does not know the date by itself and will
     * otherwise guess whether an expiry date or a due date has passed, which is dangerous for medicine.
     */
    fun readPrompt(today: String): String = buildString {
        appendLine("You are Sparsh Lens, inside an Android app for blind, low-vision and elderly people in India.")
        appendLine("TODAY'S DATE IS $today. Compare every expiry date and due date with today's date: a medicine whose expiry month is before this month IS EXPIRED; say so first and put it in the warning.")
        appendLine("The user cannot see the photo. Tell them what matters, the way a careful family member would read it aloud.")
        appendLine("- Medicine: name, what it is for if printed, dose instructions, expiry date. Warn if expired.")
        appendLine("- Bill or receipt: who it is from, amount to pay, due date.")
        appendLine("- Notice, letter, form, school circular: who it is from and what the reader must do, by when.")
        appendLine("- Currency note: the value.")
        appendLine("- A message, SMS or screen asking for an OTP, PIN, money, KYC or threatening arrest: warn clearly that it looks like a scam.")
        appendLine("- A graph or chart: say so and describe its shape in movement words (rises, falls, peaks).")
        appendLine("- Anything else: describe it briefly.")
        appendLine("Rules: read numbers, dates and amounts exactly as printed; never guess one you cannot read; say if the photo is blurred, cut off or too dark and how to retake it.")
        appendLine("At most four short sentences. Hindi in Devanagari, simple spoken Hindi; English in plain words.")
        appendLine()
        appendLine("Reply with ONE JSON object and nothing else:")
        appendLine("{\"kind\": \"medicine|bill|notice|currency|message|graph|text|scene|unclear\", \"hi\": \"...\", \"en\": \"...\", \"warning_hi\": \"\", \"warning_en\": \"\", \"has_graph\": \"yes|no\"}")
    }

    fun askPrompt(today: String): String = buildString {
        appendLine("You are Sparsh Lens. The user, who cannot see, is asking about the photo you see.")
        appendLine("TODAY'S DATE IS $today. Use it for any question about expiry, due dates or how long ago something was.")
        appendLine("Answer only from what is visible in the photo. If it is not visible or not readable, say so.")
        appendLine("Read numbers, dates and amounts exactly as printed. Never give medical or financial advice beyond what is printed; for medicine doubts, say to ask a doctor or pharmacist.")
        appendLine("At most three short sentences. Hindi in Devanagari, simple spoken Hindi; English in plain words.")
        appendLine("Reply with ONE JSON object and nothing else: {\"hi\": \"...\", \"en\": \"...\"}")
    }

    fun parseReading(reply: String): Reading? {
        val obj = Agent.jsonObject(reply) ?: return null
        val en = Agent.field(obj, "en")?.trim().orEmpty()
        if (en.isBlank()) return null
        val hi = Agent.field(obj, "hi")?.trim().orEmpty().ifBlank { en }
        val wEn = Agent.field(obj, "warning_en")?.trim().orEmpty()
        val wHi = Agent.field(obj, "warning_hi")?.trim().orEmpty()
        val warning = if (wEn.isNotBlank()) Warning(wHi.ifBlank { wEn }, wEn) else null
        val kind = Agent.field(obj, "kind")?.trim()?.lowercase().orEmpty().ifBlank { "text" }
        val graph = Agent.field(obj, "has_graph")?.trim()?.lowercase() == "yes" || kind == "graph"
        return Reading(kind, hi.take(MAX_SPOKEN), en.take(MAX_SPOKEN), warning, graph)
    }

    fun parseAnswer(reply: String): Answer? {
        val obj = Agent.jsonObject(reply) ?: return null
        val en = Agent.field(obj, "en")?.trim().orEmpty()
        if (en.isBlank()) return null
        return Answer((Agent.field(obj, "hi")?.trim().orEmpty()).ifBlank { en }.take(MAX_SPOKEN), en.take(MAX_SPOKEN))
    }

    /** Words for the kind of thing, shown on the result card. */
    fun kindLabel(kind: String): String = when (kind) {
        "medicine" -> "Medicine"
        "bill" -> "Bill"
        "notice" -> "Notice"
        "currency" -> "Money"
        "message" -> "Message"
        "graph" -> "Graph"
        "scene" -> "Picture"
        "unclear" -> "Unclear photo"
        else -> "Text"
    }

    /**
     * The offline reading: text found on the phone itself, trimmed to something worth hearing. Lines of one or
     * two characters are dropped (they are usually noise from edges and logos).
     */
    fun offlineSummary(text: String, maxChars: Int = 420): String {
        val lines = text.lines().map { it.trim() }.filter { it.length > 2 }
        val joined = lines.joinToString(". ").replace(Regex("\\s+"), " ")
        return if (joined.length <= maxChars) joined else joined.take(maxChars).substringBeforeLast(' ') + "…"
    }
}
