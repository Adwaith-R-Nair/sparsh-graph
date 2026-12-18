package app.sparsh.graph.core.gate

/** Turns one piece of recognised text into a tick value, or null when it is not a plain number. */
object TickText {
    private val number = Regex("^-?\\d+(\\.\\d+)?$")

    fun parse(raw: String): Float? {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            when {
                ch in '\u0966'..'\u096F' -> sb.append('0' + (ch - '\u0966'))     // Devanagari digits
                ch == '\u2212' -> sb.append('-')                                  // the minus sign character
                else -> sb.append(ch)
            }
        }
        val s = sb.toString()
        return if (number.matches(s)) s.toFloatOrNull() else null
    }
}
