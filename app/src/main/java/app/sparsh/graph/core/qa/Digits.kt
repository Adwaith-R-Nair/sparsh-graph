package app.sparsh.graph.core.qa

/**
 * Turns Devanagari digits (U+0966 to U+096F) into 0 to 9 and the minus sign (U+2212) into '-', and leaves
 * every other character as it is. A Hindi keyboard types these, and a number field must take them as the
 * same number. The result is still only text: the caller decides whether it is a number.
 */
fun normaliseDigits(text: String): String {
    if (text.none { it in '\u0966'..'\u096F' || it == '\u2212' }) return text
    val sb = StringBuilder(text.length)
    for (ch in text) {
        sb.append(
            when (ch) {
                in '\u0966'..'\u096F' -> '0' + (ch - '\u0966')
                '\u2212' -> '-'
                else -> ch
            })
    }
    return sb.toString()
}
