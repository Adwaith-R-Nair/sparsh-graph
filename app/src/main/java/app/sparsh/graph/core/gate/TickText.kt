package app.sparsh.graph.core.gate

import app.sparsh.graph.core.qa.normaliseDigits

/** Turns one piece of recognised text into a tick value, or null when it is not a plain number. */
object TickText {
    private val number = Regex("^-?\\d+(\\.\\d+)?$")

    fun parse(raw: String): Float? {
        val s = normaliseDigits(raw.trim())       // Devanagari digits and the minus sign character
        return if (number.matches(s)) s.toFloatOrNull() else null
    }
}
