package app.sparsh.graph.core.ai

/**
 * Cuts a streamed AI reply into whole sentences as the words arrive, so the first sentence can be spoken while the
 * rest is still coming. A full stop inside a number ("3.5", "500 mg.") or an abbreviation does not end a sentence
 * unless a space and a new sentence follow. Pure Kotlin, unit tested.
 */
class Sentences {
    private val buf = StringBuilder()

    /** Adds streamed text; returns the sentences it completed, in order. */
    fun add(chunk: String): List<String> {
        buf.append(chunk)
        val out = ArrayList<String>()
        var start = 0
        var i = 0
        while (i < buf.length) {
            val c = buf[i]
            if (c == '.' || c == '!' || c == '?' || c == '।' || c == ';') {
                val next = buf.getOrNull(i + 1)
                val after = buf.getOrNull(i + 2)
                // End of a sentence: punctuation, a space, then a capital, a digit, a quote or Devanagari.
                val ends = next != null && next.isWhitespace() && after != null &&
                    (after.isUpperCase() || after.isDigit() || after == '"' || after == '“' || after in 'ऀ'..'ॿ')
                val abbrev = c == '.' && Regex("(?i)(dr|mr|mrs|ms|no|vs|approx|etc)$").containsMatchIn(buf.substring(start, i))
                if (ends && !abbrev) {
                    val s = buf.substring(start, i + 1).trim()
                    if (s.isNotEmpty()) out += s
                    start = i + 1
                }
            }
            i++
        }
        if (start > 0) buf.delete(0, start)
        return out
    }

    /** Whatever is left when the reply has ended. */
    fun finish(): String? = buf.toString().trim().ifEmpty { null }.also { buf.clear() }
}
