package app.sparsh.graph.core.log

/**
 * The AI's decisions, read back from the step log: for every spoken request, which AI answered (on the phone,
 * the cloud, or the app's own rules), how long it took, what it chose, and whether the app refused it.
 * Pure Kotlin, so it is unit tested.
 */
object AiTrace {

    data class Decision(val heard: String, val who: String, val choice: String, val ms: Long?, val refused: Boolean)

    data class Totals(val requests: Int, val onDevice: Int, val cloud: Int, val rules: Int, val refused: Int, val medianMs: Long?)

    fun decisions(steps: List<Step>): List<Decision> {
        val out = ArrayList<Decision>()
        var heard: Step? = null
        for (s in steps) {
            if (s.source == "voice") { heard = s; continue }
            if (!s.source.startsWith("agent")) continue
            val who = when {
                s.source.contains("on-device") -> "on-device"
                s.source.contains("cloud") -> "cloud"
                else -> "rules"
            }
            val h = heard
            out += Decision(
                heard = h?.detail?.ifBlank { h.action } ?: s.detail,
                who = who,
                choice = s.action,
                ms = h?.let { s.tMs - it.tMs }?.takeIf { it in 0..120_000 },
                refused = s.action.contains("refused") || s.action.contains("not understood") || s.action.contains("no reply"))
            heard = null
        }
        return out
    }

    fun totals(d: List<Decision>): Totals {
        val times = d.mapNotNull { it.ms }.sorted()
        return Totals(d.size, d.count { it.who == "on-device" }, d.count { it.who == "cloud" }, d.count { it.who == "rules" },
            d.count { it.refused }, times.getOrNull(times.size / 2))
    }
}
