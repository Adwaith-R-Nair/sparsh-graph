package app.sparsh.graph.core.qa

import java.util.Locale

/** A small whole number said aloud, in digits, English or Hindi ("3", "three", "तीन", "teen"), or null. */
object SpokenNumber {
    private val words = mapOf(
        "zero" to 0, "none" to 0, "no" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "शून्य" to 0, "कोई नहीं" to 0, "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पाँच" to 5, "पांच" to 5,
        "छह" to 6, "छः" to 6, "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10,
        "ek" to 1, "do" to 2, "teen" to 3, "char" to 4, "chaar" to 4, "paanch" to 5, "panch" to 5)

    fun parse(heard: String): Int? {
        val t = heard.lowercase(Locale.ROOT)
        Regex("\\d+").find(t)?.let { return it.value.toIntOrNull() }
        val devanagariDigits = t.map { if (it in '०'..'९') '0' + (it - '०') else it }.joinToString("")
        Regex("\\d+").find(devanagariDigits)?.let { return it.value.toIntOrNull() }
        val tokens = t.split(Regex("[\\s,.?!।]+")).filter { it.isNotBlank() }
        if (t.contains("कोई नहीं")) return 0
        for (tok in tokens) words[tok]?.let { return it }
        return null
    }
}
