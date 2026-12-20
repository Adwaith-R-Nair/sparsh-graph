package app.sparsh.graph.core.speech

/**
 * The natural voice is an AI model asked to read our sentence aloud. A model can drift: answer a question instead
 * of reading it, or add words. Before any sound is played, and while it plays, what the voice says (its transcript)
 * is compared with what we asked it to say. Pure Kotlin, unit tested.
 */
object ScriptGuard {
    private fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}\\p{M}]+"), " ").trim().replace(Regex("\\s+"), " ")

    /** Enough has been heard to judge: about three words, or the whole sentence if it is shorter. */
    fun canJudge(script: String, heard: String): Boolean {
        val h = norm(heard); val s = norm(script)
        return h.length >= minOf(14, s.length) || h.split(' ').size >= 3
    }

    /** True while what was heard so far is the start of the script (small differences allowed). */
    fun onScript(script: String, heard: String): Boolean {
        val s = norm(script); val h = norm(heard)
        if (h.isEmpty()) return true
        if (h.length > s.length + 6) return false
        val hw = h.split(' '); val sw = s.split(' ')
        var same = 0
        for (i in hw.indices) if (i < sw.size && (hw[i] == sw[i] || close(hw[i], sw[i]))) same++
        // The last word may still be arriving.
        val judged = if (hw.size > 1) hw.size - 1 else hw.size
        return same >= (judged * 0.8).toInt().coerceAtLeast(1) || s.startsWith(h)
    }

    /** "500" spoken as "five hundred" and the like: short words that differ a little count as the same. */
    private fun close(a: String, b: String) = a.isNotEmpty() && b.isNotEmpty() && (a.startsWith(b) || b.startsWith(a) || (a.any { it.isDigit() } != b.any { it.isDigit() }))
}
