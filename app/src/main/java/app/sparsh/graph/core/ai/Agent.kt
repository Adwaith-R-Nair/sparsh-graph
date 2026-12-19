package app.sparsh.graph.core.ai

/**
 * The rules around the cloud AI, kept free of Android so they are unit tested.
 *
 * The AI is given facts that the app's own rules worked out (and that already obey the number gate). It answers
 * with one JSON object: either the name of one of the app's actions, or a short explanation built from those
 * facts. [check] refuses anything else, so the AI can choose and explain but can never invent a number.
 */
object Agent {

    /** One earlier question and what was said back, so a follow-up such as "and the lowest?" makes sense. */
    data class Turn(val question: String, val reply: String)

    /** What the AI sent back, before checking. */
    data class Decision(val action: String, val hi: String, val en: String)

    /** Longest explanation read out, in characters. A long speech is hard to follow without sight. */
    const val MAX_SPOKEN = 420

    fun systemPrompt(): String = buildString {
        appendLine("You are Sparsh, a patient voice assistant inside an Android app for blind and low-vision people.")
        appendLine("The user is feeling a graph on the phone screen with one finger: vibration marks the line, pitch gives height.")
        appendLine("The user cannot see the screen. Speak simply, warmly and briefly, like a good teacher. Two short sentences at most.")
        appendLine()
        appendLine("You may do exactly one of these:")
        appendLine("1. Choose one app action, when the question matches it. The app then answers with its own exact wording.")
        Actions.help.forEach { (name, what) -> appendLine("   $name: $what") }
        appendLine("2. EXPLAIN: answer in your own words, using ONLY the facts given. Use this for 'why', 'what does it mean', concepts and follow-ups.")
        appendLine("3. UNKNOWN: the question is not about this graph or cannot be answered from the facts.")
        appendLine()
        appendLine("Hard rules:")
        appendLine("- Never state a number, value or coordinate that is not written in the facts. If numbers are not confirmed, say positions in words (left, middle, right, high, low).")
        appendLine("- Never describe colours or anything visual; describe movement and position.")
        appendLine("- Write the Hindi in Devanagari, simple spoken Hindi. Write the English in plain words.")
        appendLine()
        appendLine("Reply with ONE JSON object and nothing else:")
        appendLine("{\"action\": \"<ACTION NAME or EXPLAIN or UNKNOWN>\", \"hi\": \"<Hindi sentence, empty unless EXPLAIN or UNKNOWN>\", \"en\": \"<English sentence, empty unless EXPLAIN or UNKNOWN>\"}")
    }

    fun userPrompt(facts: String, question: String, history: List<Turn>): String = buildString {
        appendLine("FACTS ABOUT THE GRAPH (worked out by the app):")
        appendLine(facts.trim())
        if (history.isNotEmpty()) {
            appendLine()
            appendLine("EARLIER IN THIS CONVERSATION:")
            history.takeLast(4).forEach { appendLine("User: ${it.question}"); appendLine("Sparsh: ${it.reply}") }
        }
        appendLine()
        appendLine("THE USER JUST SAID: ${question.trim()}")
    }

    /** Reads the AI's reply. Tolerates text or code fences around the JSON. Null when there is no usable object. */
    /** The first JSON object in a reply, tolerating text or code fences around it. */
    fun jsonObject(reply: String): String? {
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return reply.substring(start, end + 1)
    }

    fun parse(reply: String): Decision? {
        val obj = jsonObject(reply) ?: return null
        val action = field(obj, "action")?.trim()?.uppercase() ?: return null
        return Decision(action, field(obj, "hi")?.trim().orEmpty(), field(obj, "en")?.trim().orEmpty())
    }

    /** Why a decision was refused, for the step log. */
    sealed interface Checked {
        data class Ok(val command: Command) : Checked
        data class Refused(val why: String) : Checked
    }

    /**
     * Turns a decision into a command, or refuses it. An explanation is refused when it is empty or too long,
     * or when it holds any number that is not written in [facts]: the only numbers the app may speak are the
     * ones its own rules (and the teacher's confirmation) produced.
     */
    fun check(d: Decision, facts: String): Checked {
        if (d.action == "UNKNOWN") {
            return if (d.en.isBlank()) Checked.Refused("unknown, with nothing to say")
            else checkWords(d, facts)
        }
        if (d.action == "EXPLAIN") return checkWords(d, facts)
        val c = Actions.byName[d.action] ?: return Checked.Refused("not an app action: ${d.action}")
        return Checked.Ok(c)
    }

    private fun checkWords(d: Decision, facts: String): Checked {
        if (d.en.isBlank()) return Checked.Refused("empty explanation")
        if (d.en.length > MAX_SPOKEN || d.hi.length > MAX_SPOKEN) return Checked.Refused("explanation too long")
        val allowed = numbers(facts)
        val spoken = numbers(d.en) + numbers(d.hi)
        val invented = spoken.filter { it !in allowed }
        if (invented.isNotEmpty()) return Checked.Refused("number not in the facts: ${invented.first()}")
        return Checked.Ok(Command.Explain(d.hi.ifBlank { d.en }, d.en))
    }

    /** Every number in a text, Devanagari digits read as Latin, so "१०" and "10" are the same. */
    fun numbers(text: String): Set<String> {
        val latin = buildString { text.forEach { ch -> append(if (ch in '०'..'९') '0' + (ch - '०') else ch) } }
        return Regex("\\d+(?:[.,]\\d+)?").findAll(latin).map { it.value.replace(',', '.').trimEnd('0').trimEnd('.').ifEmpty { "0" } }.toSet()
    }

    /** The string value of one field in a flat JSON object, with the common escapes undone. */
    fun field(obj: String, name: String): String? {
        val m = Regex("\"" + name + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(obj) ?: return null
        val raw = m.groupValues[1]
        val out = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (val n = raw[i + 1]) {
                    'n' -> out.append(' '); 't' -> out.append(' '); '"' -> out.append('"'); '\\' -> out.append('\\'); '/' -> out.append('/')
                    'u' -> if (i + 5 < raw.length) { raw.substring(i + 2, i + 6).toIntOrNull(16)?.let { out.append(it.toChar()) }; i += 4 }
                    else -> out.append(n)
                }
                i += 2
            } else { out.append(c); i++ }
        }
        return out.toString()
    }
}
